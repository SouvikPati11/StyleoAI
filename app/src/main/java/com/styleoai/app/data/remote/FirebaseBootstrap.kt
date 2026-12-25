package com.styleoai.app.data.remote

import android.content.Context
import android.net.Uri
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Server-authoritative outcome of calling `provisionInitialAdmin` in `asia-south1`.
 * The Android client NEVER decides or grants admin privileges.
 */
sealed interface AdminProvisionResult {
    data object Granted : AdminProvisionResult
    data object NotAuthorized : AdminProvisionResult
    data object AlreadyClaimedByOther : AdminProvisionResult
    data class Unavailable(val code: String) : AdminProvisionResult
    data class Error(val code: String, val message: String) : AdminProvisionResult
}

/**
 * Safe Firebase runtime accessor for BoM 35.1.0 (no .ktx subpackages).
 * Supports Auth, Firestore, Storage, App Check, and FCM bound strictly to app/google-services.json.
 */
object FirebaseBootstrap {
    const val ADMIN_FUNCTIONS_REGION = "asia-south1"
    const val PROVISION_INITIAL_ADMIN_FUNCTION = "provisionInitialAdmin"

    fun isConfigured(context: Context): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Throwable) {
            false
        }
    }

    fun projectId(context: Context): String? {
        return if (isConfigured(context)) {
            runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull()
        } else {
            null
        }
    }

    fun initializeAppCheck(context: Context) {
        if (!isConfigured(context)) return
        AppCheckInitializer.install(context)
    }

    fun authOrNull(context: Context): FirebaseAuth? {
        return if (isConfigured(context)) runCatching { Firebase.auth }.getOrNull() else null
    }

    fun firestoreOrNull(context: Context): FirebaseFirestore? {
        return if (isConfigured(context)) runCatching { Firebase.firestore }.getOrNull() else null
    }

    fun storageOrNull(context: Context): FirebaseStorage? {
        return if (isConfigured(context)) runCatching { Firebase.storage }.getOrNull() else null
    }

    suspend fun currentIdToken(context: Context, forceRefresh: Boolean = false): String? {
        val user = authOrNull(context)?.currentUser ?: return null
        return runCatching { user.getIdToken(forceRefresh).await().token }.getOrNull()
    }

    suspend fun currentAppCheckToken(context: Context): String? {
        if (!isConfigured(context)) return null
        return runCatching {
            Firebase.appCheck.getAppCheckToken(false).await().token
        }.getOrNull()
    }

    suspend fun isCurrentUserAdmin(context: Context, forceRefresh: Boolean = false): Boolean {
        val user = authOrNull(context)?.currentUser ?: return false
        return runCatching {
            val token = user.getIdToken(forceRefresh).await()
            token.claims["admin"] == true
        }.getOrDefault(false)
    }

    internal fun mapProvisionException(code: FirebaseFunctionsException.Code): AdminProvisionResult {
        return when (code) {
            FirebaseFunctionsException.Code.PERMISSION_DENIED -> AdminProvisionResult.NotAuthorized
            FirebaseFunctionsException.Code.FAILED_PRECONDITION -> AdminProvisionResult.AlreadyClaimedByOther
            FirebaseFunctionsException.Code.NOT_FOUND,
            FirebaseFunctionsException.Code.UNAVAILABLE,
            FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                AdminProvisionResult.Unavailable(code.name)
            FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                AdminProvisionResult.Error(code.name, "Please sign in again with Google and retry.")
            else ->
                AdminProvisionResult.Error(code.name, "Admin verification failed (${code.name}).")
        }
    }

    /**
     * Invokes the server-side `provisionInitialAdmin` Callable Cloud Function (region `asia-south1`)
     * with an EMPTY payload — never sends email, UID, or role from the client.
     * On success, force-refreshes the Firebase ID token and verifies `claims["admin"] == true`.
     */
    suspend fun requestInitialAdminProvisionDetailed(context: Context): AdminProvisionResult {
        if (!isConfigured(context)) {
            return AdminProvisionResult.Unavailable("FIREBASE_UNCONFIGURED")
        }
        val user = authOrNull(context)?.currentUser
            ?: return AdminProvisionResult.Error("UNAUTHENTICATED", "Sign in with Google first.")
        return try {
            val result = Firebase.functions(ADMIN_FUNCTIONS_REGION)
                .getHttpsCallable(PROVISION_INITIAL_ADMIN_FUNCTION)
                .call()
                .await()
            val payload = result.data as? Map<*, *>
            val approved = payload?.get("admin") == true
            // Always verify against a freshly signed server ID token — never trust callable JSON alone.
            val refreshed = user.getIdToken(true).await()
            when {
                refreshed.claims["admin"] == true -> AdminProvisionResult.Granted
                !approved -> AdminProvisionResult.NotAuthorized
                else -> AdminProvisionResult.Error(
                    "CLAIM_NOT_PRESENT",
                    "Server did not issue the admin claim yet. Please sign out and back in."
                )
            }
        } catch (e: FirebaseFunctionsException) {
            mapProvisionException(e.code)
        } catch (e: Exception) {
            AdminProvisionResult.Error(
                e::class.java.simpleName,
                "Could not reach admin provisioning service. Check your connection and try again."
            )
        }
    }

    /**
     * Convenience wrapper for automatic sign-in/bootstrap checks.
     * Returns `true` strictly when the freshly signed Firebase ID token carries `admin: true`.
     */
    suspend fun requestInitialAdminProvisionAndRefresh(context: Context): Boolean {
        return requestInitialAdminProvisionDetailed(context) is AdminProvisionResult.Granted
    }

    suspend fun fetchAndSyncFcmToken(context: Context): String? {
        if (!isConfigured(context)) return null
        val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull() ?: return null
        saveFcmToken(context, token)
        return token
    }

    suspend fun saveFcmToken(context: Context, token: String) {
        val uid = authOrNull(context)?.currentUser?.uid ?: return
        val db = firestoreOrNull(context) ?: return
        runCatching {
            db.document("users/$uid").update(
                mapOf(
                    "fcmToken" to token,
                    "fcmUpdatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    /**
     * Uploads a user source photo directly to Firebase Storage under `user_uploads/{uid}/...`
     * complying with storage.rules MIME and 10 MB limits.
     */
    suspend fun uploadUserImageToStorage(
        context: Context,
        userId: String,
        localUri: Uri
    ): Result<String> {
        val storage = storageOrNull(context)
            ?: return Result.failure(IllegalStateException("Firebase Storage is not initialized."))
        val mimeType = context.contentResolver.getType(localUri)?.lowercase() ?: "image/jpeg"
        val allowed = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
        if (mimeType !in allowed) {
            return Result.failure(IllegalArgumentException("Unsupported image format. Use JPEG, PNG, or WebP."))
        }
        val ext = when {
            mimeType.contains("png") -> "png"
            mimeType.contains("webp") -> "webp"
            else -> "jpg"
        }
        val path = "user_uploads/$userId/${UUID.randomUUID()}.$ext"
        return try {
            val ref = storage.reference.child(path)
            val meta = storageMetadata { contentType = mimeType }
            ref.putFile(localUri, meta).await()
            Result.success(path)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Failed to upload source image to Storage."))
        }
    }

    suspend fun readUserProfileDoc(context: Context, uid: String): Map<String, Any?>? {
        val db = firestoreOrNull(context) ?: return null
        return runCatching {
            val snap = db.document("users/$uid").get().await()
            if (snap.exists()) snap.data else null
        }.getOrNull()
    }

    suspend fun updateOwnProfileInFirestore(
        context: Context,
        uid: String,
        displayName: String,
        notificationsEnabled: Boolean
    ) {
        val db = firestoreOrNull(context) ?: return
        val safeName = displayName.trim().take(80)
        if (safeName.length < 2) return
        runCatching {
            db.document("users/$uid").update(
                mapOf(
                    "displayName" to safeName,
                    "notificationsEnabled" to notificationsEnabled,
                    "lastActiveAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun touchLastActiveInFirestore(context: Context, uid: String) {
        val db = firestoreOrNull(context) ?: return
        runCatching {
            db.document("users/$uid").update(
                mapOf("lastActiveAt" to FieldValue.serverTimestamp())
            ).await()
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            GoogleAuthManager.clearCredentialState(context)
            runCatching { authOrNull(context)?.signOut() }
        }
    }
}
