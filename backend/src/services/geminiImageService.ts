import { GoogleGenAI } from '@google/genai';
import crypto from 'crypto';
import { CONFIG, storageAdmin } from '../config';

export interface ImageGenerationInput {
  jobId: string;
  userId: string;
  generationType: 'TEXT_TO_IMAGE' | 'IMAGE_TO_IMAGE';
  prompt: string;
  negativePrompt?: string;
  adapterKey: string;
  providerModelId?: string;
  aspectRatio: string;
  resolution: string;
  inputImageBase64?: string;
  inputImageMimeType?: string;
  inputImageStoragePath?: string;
  isTemplateGeneration?: boolean;
  templateCategory?: string;
}

export interface ImageGenerationOutput {
  outputStoragePath: string;
  outputDownloadUrl: string;
  resolvedModelId: string;
  mimeType: string;
}

export interface ImageProviderAdapter {
  generateAndStore(input: ImageGenerationInput): Promise<ImageGenerationOutput>;
}

/**
 * Production Gemini Image Generation & Editing Adapter using the official `@google/genai` SDK.
 * Verified Nano Banana model IDs:
 * - Standard: gemini-nano-banana-2.1
 * - Pro: gemini-3-pro-image
 * - Lite: gemini-3.1-flash-lite-image
 * Never returns placeholder/sample images on failure.
 */
export class GeminiImageProviderAdapter implements ImageProviderAdapter {
  private getClient(): GoogleGenAI {
    if (!CONFIG.geminiApiKey) {
      throw new Error('GEMINI_API_KEY is not configured in backend Secret Manager.');
    }
    return new GoogleGenAI({ apiKey: CONFIG.geminiApiKey });
  }

  private resolveModelId(input: ImageGenerationInput): string {
    if (input.providerModelId && input.providerModelId.startsWith('gemini-')) {
      return input.providerModelId;
    }
    return CONFIG.defaultModels[input.adapterKey] || CONFIG.defaultModels.gemini_image_standard;
  }

  private async loadInputImage(input: ImageGenerationInput): Promise<{ data: string; mimeType: string } | null> {
    if (input.inputImageBase64 && input.inputImageMimeType) {
      if (!CONFIG.allowedImageMimeTypes.has(input.inputImageMimeType.toLowerCase())) {
        throw new Error('Unsupported input image MIME type. Use JPEG, PNG, or WebP.');
      }
      const rawBytes = Buffer.from(input.inputImageBase64, 'base64');
      if (rawBytes.length === 0 || rawBytes.length > CONFIG.maxUploadBytes) {
        throw new Error('Input image exceeds maximum allowed size (10 MB).');
      }
      return { data: input.inputImageBase64, mimeType: input.inputImageMimeType };
    }

    if (input.inputImageStoragePath) {
      if (!input.inputImageStoragePath.startsWith(`user_uploads/${input.userId}/`)) {
        throw new Error('Access denied: input image path does not belong to authenticated user.');
      }
      const bucket = storageAdmin.bucket();
      const file = bucket.file(input.inputImageStoragePath);
      const [exists] = await file.exists();
      if (!exists) {
        throw new Error('Uploaded input image could not be found in Storage.');
      }
      const [metadata] = await file.getMetadata();
      const mimeType = String(metadata.contentType || 'image/jpeg').toLowerCase();
      if (!CONFIG.allowedImageMimeTypes.has(mimeType)) {
        throw new Error('Stored input image has an unsupported MIME type.');
      }
      const [buf] = await file.download();
      if (buf.length > CONFIG.maxUploadBytes) {
        throw new Error('Stored input image exceeds maximum allowed size (10 MB).');
      }
      return { data: buf.toString('base64'), mimeType };
    }

    return null;
  }

  async generateAndStore(input: ImageGenerationInput): Promise<ImageGenerationOutput> {
    const ai = this.getClient();
    const resolvedModelId = this.resolveModelId(input);

    const promptParts = [
      input.generationType === 'IMAGE_TO_IMAGE' && input.isTemplateGeneration
        ? 'Transform the provided user photograph according to the following style direction while preserving the main subject identity, facial features, pose, and natural likeness:'
        : '',
      input.templateCategory?.trim() ? `Visual style category: ${input.templateCategory.trim()}.` : '',
      input.prompt.trim(),
      `Target aspect ratio: ${input.aspectRatio}.`,
      `Target resolution tier: ${input.resolution}.`,
      input.negativePrompt?.trim() ? `Avoid: ${input.negativePrompt.trim()}.` : '',
    ].filter(Boolean);

    const parts: Array<{ text: string } | { inlineData: { mimeType: string; data: string } }> = [];

    if (input.generationType === 'IMAGE_TO_IMAGE') {
      const sourceImage = await this.loadInputImage(input);
      if (!sourceImage) {
        throw new Error('Source image is required for Image-to-Image editing.');
      }
      parts.push({ inlineData: sourceImage });
    }

    parts.push({ text: promptParts.join(' ') });

    const response = await ai.models.generateContent({
      model: resolvedModelId,
      contents: [{ role: 'user', parts }],
      config: {
        responseModalities: ['TEXT', 'IMAGE'],
      },
    });

    let imageBytes: Buffer | null = null;
    let outputMime = 'image/png';
    for (const candidate of response.candidates || []) {
      for (const part of candidate.content?.parts || []) {
        if (part.inlineData?.data) {
          imageBytes = Buffer.from(part.inlineData.data, 'base64');
          outputMime = part.inlineData.mimeType || 'image/png';
          break;
        }
      }
      if (imageBytes) break;
    }

    if (!imageBytes || imageBytes.length === 0) {
      throw new Error(`Model ${resolvedModelId} did not return image bytes. Check prompt safety and billing quota.`);
    }

    const extension = outputMime.includes('jpeg') || outputMime.includes('jpg') ? 'jpg' : outputMime.includes('webp') ? 'webp' : 'png';
    const outputStoragePath = `generations/${input.userId}/${input.jobId}.${extension}`;
    const downloadToken = crypto.randomUUID();
    const bucket = storageAdmin.bucket();
    const file = bucket.file(outputStoragePath);

    await file.save(imageBytes, {
      contentType: outputMime,
      resumable: false,
      metadata: {
        metadata: {
          firebaseStorageDownloadTokens: downloadToken,
          jobId: input.jobId,
          modelId: resolvedModelId,
        },
      },
    });

    const encodedPath = encodeURIComponent(outputStoragePath);
    const outputDownloadUrl = `https://firebasestorage.googleapis.com/v0/b/${bucket.name}/o/${encodedPath}?alt=media&token=${downloadToken}`;

    return {
      outputStoragePath,
      outputDownloadUrl,
      resolvedModelId,
      mimeType: outputMime,
    };
  }
}

export const imageProvider: ImageProviderAdapter = new GeminiImageProviderAdapter();
