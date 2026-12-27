package com.styleoai.app.data.repository

import com.styleoai.app.model.GenerationType
import kotlinx.coroutines.delay

data class AiGenerationRequest(
    val jobId: String,
    val generationType: GenerationType,
    val templateId: String? = null,
    val templateCategory: String? = null,
    val userInstruction: String = "",
    val prompt: String,
    val negativePrompt: String,
    val modelId: String,
    val aspectRatio: String,
    val resolution: String,
    val inputImageUri: String?,
    val templatePreviewUri: String?
)

data class AiGenerationResponse(
    val outputImageUri: String,
    val isPreviewPlaceholder: Boolean,
    val providerNote: String
)

/**
 * Provider-independent AI generation contract.
 * Swap this implementation with Firebase AI Logic (Gemini Image Generation) once Firebase is enabled,
 * or with a Cloud Run backend adapter. No API keys are embedded in the Android client.
 */
interface AiRepository {
    val requiresFirebaseSetup: Boolean
    suspend fun generate(request: AiGenerationRequest): Result<AiGenerationResponse>
}

/**
 * Clearly labeled placeholder implementation used when Firebase setup was declined.
 * Never calls Gemini directly and never embeds API keys.
 */
class PreviewPlaceholderAiRepository : AiRepository {
    override val requiresFirebaseSetup: Boolean = true

    override suspend fun generate(request: AiGenerationRequest): Result<AiGenerationResponse> {
        // Brief delay to showcase async queue processing states
        delay(1800L)

        val previewUri = when {
            !request.templatePreviewUri.isNullOrBlank() -> request.templatePreviewUri
            request.prompt.contains("cyber", ignoreCase = true) ||
                request.prompt.contains("neon", ignoreCase = true) -> "res://img_tpl_cyberpunk"
            request.prompt.contains("fantasy", ignoreCase = true) ||
                request.prompt.contains("golden", ignoreCase = true) ||
                request.prompt.contains("dream", ignoreCase = true) -> "res://img_tpl_fantasy"
            request.generationType == GenerationType.IMAGE_TO_IMAGE &&
                !request.inputImageUri.isNullOrBlank() -> request.inputImageUri
            request.prompt.contains("studio", ignoreCase = true) ||
                request.prompt.contains("holo", ignoreCase = true) -> "res://img_hero_studio"
            else -> "res://img_tpl_editorial"
        }

        return Result.success(
            AiGenerationResponse(
                outputImageUri = previewUri,
                isPreviewPlaceholder = true,
                providerNote = "Sample preview output — live Gemini image generation requires Firebase AI Logic."
            )
        )
    }
}
