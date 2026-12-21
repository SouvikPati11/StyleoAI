package com.styleoai.app.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.styleoai.app.data.remote.FirebaseBootstrap
import com.styleoai.app.data.remote.GenerationRequestDto
import com.styleoai.app.data.remote.StyleoApiClient
import com.styleoai.app.model.GenerationType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Production AI repository calling the secure Cloud Run backend:
 *   Android App -> Secure Backend (Firebase Auth + Credit Reserve) -> Gemini API -> Firebase Storage -> App
 *
 * Zero API keys are embedded in the APK.
 * Never returns placeholder/sample images when unconfigured or failing.
 */
class ProductionAiRepository(
    private val context: Context
) : AiRepository {
    override val requiresFirebaseSetup: Boolean
        get() = !FirebaseBootstrap.isConfigured(context) || !StyleoApiClient.isConfigured()

    private val allowedMimeTypes = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    private val maxImageBytes = 10 * 1024 * 1024

    override suspend fun generate(request: AiGenerationRequest): Result<AiGenerationResponse> =
        withContext(Dispatchers.IO) {
            if (!FirebaseBootstrap.isConfigured(context)) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Firebase is not connected yet. Add app/google-services.json from your new Firebase project to enable live AI generation."
                    )
                )
            }
            val api = StyleoApiClient.create(context)
                ?: return@withContext Result.failure(
                    IllegalStateException(
                        "Production backend URL (STYLEO_API_BASE_URL) is not configured. Deploy the Cloud Run backend and set the HTTPS endpoint."
                    )
                )

            var inputStoragePath: String? = null
            var encodedInput: Pair<String, String>? = null
            if (request.generationType == GenerationType.IMAGE_TO_IMAGE && !request.inputImageUri.isNullOrBlank()) {
                val uid = FirebaseBootstrap.authOrNull(context)?.currentUser?.uid
                val uploaded = if (!uid.isNullOrBlank()) {
                    FirebaseBootstrap.uploadUserImageToStorage(context, uid, Uri.parse(request.inputImageUri))
                        .getOrNull()
                } else {
                    null
                }
                if (uploaded != null) {
                    inputStoragePath = uploaded
                } else {
                    encodedInput = readValidatedImageBase64(request.inputImageUri)
                        .getOrElse { return@withContext Result.failure(it) }
                }
            }

            return@withContext try {
                val response = api.createGeneration(
                    GenerationRequestDto(
                        idempotencyKey = request.jobId,
                        generationType = request.generationType.name,
                        templateId = null,
                        userPrompt = request.prompt,
                        userInstruction = "",
                        requestedModelId = request.modelId,
                        aspectRatio = request.aspectRatio,
                        resolution = request.resolution,
                        inputImageBase64 = encodedInput?.first,
                        inputImageMimeType = encodedInput?.second,
                        inputImageStoragePath = inputStoragePath
                    )
                )
                val body = response.body()
                if (response.isSuccessful && body?.outputImageUrl != null) {
                    Result.success(
                        AiGenerationResponse(
                            outputImageUri = body.outputImageUrl,
                            isPreviewPlaceholder = false,
                            providerNote = "Generated via ${body.resolvedModelId ?: "Gemini"} and stored in Firebase Storage."
                        )
                    )
                } else {
                    val serverError = body?.error
                        ?: response.errorBody()?.string()?.take(240)
                        ?: "HTTP ${response.code()}"
                    Result.failure(IllegalStateException("Generation failed: $serverError"))
                }
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.message ?: "Unable to reach AI generation backend."))
            }
        }

    private fun readValidatedImageBase64(rawUri: String): Result<Pair<String, String>> {
        return try {
            val uri = Uri.parse(rawUri)
            val mimeType = context.contentResolver.getType(uri)?.lowercase() ?: "image/jpeg"
            if (mimeType !in allowedMimeTypes) {
                return Result.failure(IllegalArgumentException("Unsupported image format. Please select a JPEG, PNG, or WebP photo."))
            }
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalArgumentException("Could not read selected photo."))
            if (bytes.isEmpty() || bytes.size > maxImageBytes) {
                return Result.failure(IllegalArgumentException("Selected photo exceeds the 10 MB upload limit."))
            }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Result.success(b64 to mimeType)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.message ?: "Failed to read input photo."))
        }
    }
}
