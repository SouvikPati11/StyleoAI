package com.styleoai.app.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

data class ValidatedImageMeta(
    val mimeType: String,
    val sizeBytes: Long,
    val displayName: String?
)

object ImageUploadValidator {
    val ALLOWED_MIME_TYPES: Set<String> = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )
    const val MAX_UPLOAD_BYTES: Long = 10L * 1024L * 1024L

    fun validateMetadata(mimeType: String?, sizeBytes: Long): Result<String> {
        val normalized = mimeType?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalArgumentException("Unable to determine image type. Please select a JPEG, PNG, or WebP photo."))
        if (normalized !in ALLOWED_MIME_TYPES) {
            return Result.failure(IllegalArgumentException("Unsupported image format ($normalized). Please select a JPEG, PNG, or WebP photo."))
        }
        if (sizeBytes <= 0L) {
            return Result.failure(IllegalArgumentException("Selected photo appears to be empty or unreadable."))
        }
        if (sizeBytes > MAX_UPLOAD_BYTES) {
            val mb = sizeBytes.toDouble() / (1024.0 * 1024.0)
            return Result.failure(
                IllegalArgumentException("Selected photo is ${"%.1f".format(mb)} MB. Maximum allowed size is 10 MB.")
            )
        }
        return Result.success(if (normalized == "image/jpg") "image/jpeg" else normalized)
    }

    fun validateUri(context: Context, uri: Uri): Result<ValidatedImageMeta> {
        return try {
            val cr = context.contentResolver
            val mimeType = cr.getType(uri)
            var sizeBytes = -1L
            var displayName: String? = null
            cr.query(uri, arrayOf(OpenableColumns.SIZE, OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                }
            }
            if (sizeBytes <= 0L) {
                sizeBytes = cr.openInputStream(uri)?.use { stream ->
                    var total = 0L
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_UPLOAD_BYTES) break
                    }
                    total
                } ?: -1L
            }
            validateMetadata(mimeType, sizeBytes).map { validMime ->
                ValidatedImageMeta(
                    mimeType = validMime,
                    sizeBytes = sizeBytes,
                    displayName = displayName
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.message ?: "Could not read selected photo. Please try another image."))
        }
    }

    fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L -> "${"%.1f".format(bytes / (1024.0 * 1024.0))} MB"
            bytes >= 1024L -> "${bytes / 1024L} KB"
            else -> "$bytes B"
        }
    }
}
