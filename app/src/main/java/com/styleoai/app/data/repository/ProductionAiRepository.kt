package com.styleoai.app.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.styleoai.app.data.remote.FirebaseBootstrap
import com.styleoai.app.data.remote.GenerationRequestDto
import com.styleoai.app.data.remote.StyleoApiClient
import com.styleoai.app.model.GenerationType
import com.styleoai.app.util.ImageUploadValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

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

    override suspend fun generate(request: AiGenerationRequest): Result<AiGenerationResponse> =
        withContext(Dispatchers.IO) {
            if (!FirebaseBootstrap.isConfigured(context)) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Firebase is not connected yet. Add app/google-services.json from your Firebase project to enable live AI generation."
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
            if (request.generationType == GenerationType.IMAGE_TO_IMAGE) {
                val sourceUri = request.inputImageUri?.takeIf { it.isNotBlank() }
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Please upload your source photo for Image-to-Image generation.")
                    )
                val parsedUri = Uri.parse(sourceUri)
                ImageUploadValidator.validateUri(context, parsedUri)
                    .onFailure { return@withContext Result.failure(it) }

                val uid = FirebaseBootstrap.authOrNull(context)?.currentUser?.uid
                val uploaded = if (!uid.isNullOrBlank()) {
                    FirebaseBootstrap.uploadUserImageToStorage(context, uid, parsedUri)
                        .getOrNull()
                } else {
                    null
                }
                if (uploaded != null) {
                    inputStoragePath = uploaded
                } else {
                    encodedInput = readValidatedImageBase64(parsedUri)
                        .getOrElse { return@withContext Result.failure(it) }
                }
            }

            return@withContext try {
                val response = api.createGeneration(
                    GenerationRequestDto(
                        idempotencyKey = request.jobId,
                        generationType = request.generationType.name,
                        templateId = request.templateId,
                        templateCategory = request.templateCategory,
                        userPrompt = if (request.templateId.isNullOrBlank()) request.prompt else "",
                        userInstruction = request.userInstruction,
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
                    val rawError = response.errorBody()?.string().orEmpty()
                    val parsedMsg = runCatching {
                        JSONObject(rawError).optString("error").takeIf { it.isNotBlank() }
                    }.getOrNull()
                    val serverError = body?.error
                        ?: parsedMsg
                        ?: rawError.take(240).takeIf { it.isNotBlank() }
                        ?: "HTTP ${response.code()}"
                    Result.failure(IllegalStateException("Generation failed: $serverError"))
                }
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.message ?: "Unable to reach AI generation backend."))
            }
        }

    private fun readValidatedImageBase64(uri: Uri): Result<Pair<String, String>> {
        return try {
            val mimeType = context.contentResolver.getType(uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalArgumentException("Could not read selected photo."))
            val normalizedMime = ImageUploadValidator.validateMetadata(mimeType, bytes.size.toLong())
                .getOrElse { return Result.failure(it) }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Result.success(b64 to normalizedMime)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.message ?: "Failed to read input photo."))
        }
    }
}
