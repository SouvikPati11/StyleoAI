package com.styleoai.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.styleoai.app.data.repository.AiGenerationRequest
import com.styleoai.app.data.repository.BillingMode
import com.styleoai.app.data.repository.BillingPolicyGuard
import com.styleoai.app.data.repository.ProductionAiRepository
import com.styleoai.app.model.GenerationType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `package and applicationId migrated to com_styleoai_app`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("com.styleoai.app", BuildConfig.APPLICATION_ID)
        assertEquals("com.styleoai.app", context.packageName)
    }

    @Test
    fun `production ai repository fails closed without firebase config`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ProductionAiRepository(context)
        assertTrue(repo.requiresFirebaseSetup)
        val result = repo.generate(
            AiGenerationRequest(
                jobId = "test_job_1",
                generationType = GenerationType.TEXT_TO_IMAGE,
                prompt = "studio editorial portrait",
                negativePrompt = "",
                modelId = "model_studio_fast",
                aspectRatio = "3:4",
                resolution = "1K",
                inputImageUri = null,
                templatePreviewUri = null
            )
        )
        assertTrue("Expected failure when Firebase is unconfigured", result.isFailure)
    }

    @Test
    fun `billing policy guard disables unconfigured live checkout in release mode`() {
        val releaseNoBackend = BillingPolicyGuard.resolve(enableSandbox = false, backendConfigured = false)
        assertEquals(BillingMode.GOOGLE_PLAY_BILLING, releaseNoBackend.mode)
        assertFalse(releaseNoBackend.isLiveCheckoutEnabled)

        val releaseWithBackend = BillingPolicyGuard.resolve(enableSandbox = false, backendConfigured = true)
        assertEquals(BillingMode.INDIA_USER_CHOICE_RAZORPAY, releaseWithBackend.mode)
        assertFalse(releaseWithBackend.isLiveCheckoutEnabled)
    }

    @Test
    fun `google sign in web oauth client id is generated from google services json`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webClientId = context.getString(R.string.default_web_client_id)
        assertTrue("Expected default_web_client_id to be non-blank", webClientId.isNotBlank())
        assertTrue(
            "Expected valid Google OAuth client ID suffix",
            webClientId.endsWith(".apps.googleusercontent.com")
        )
        assertEquals("Continue with Google", context.getString(R.string.btn_continue_with_google))
    }

    @Test
    fun `user profile account label prefers email and falls back to display name`() {
        val withEmail = com.styleoai.app.model.UserProfile(
            uid = "u1",
            email = "creator@example.com",
            photoUrl = null,
            displayName = "Alex",
            role = com.styleoai.app.model.UserRole.USER,
            notificationsEnabled = true,
            trialEligible = true,
            active = true,
            createdAt = 1L,
            lastActiveAt = 1L
        )
        assertEquals("creator@example.com", withEmail.accountLabel)

        val withoutEmail = withEmail.copy(email = "")
        assertEquals("Alex", withoutEmail.accountLabel)
    }

    @Test
    fun `google auth manager distinguishes config and provider errors from user cancellation`() {
        val devConsoleErr = com.styleoai.app.data.remote.GoogleAuthManager.classifyCancellationException(
            "[28444] Developer console is not set up correctly."
        )
        assertTrue(devConsoleErr is com.styleoai.app.data.remote.GoogleSignInResult.Error)
        assertEquals("28444", (devConsoleErr as com.styleoai.app.data.remote.GoogleSignInResult.Error).diagnosticCode)

        val rateLimitErr = com.styleoai.app.data.remote.GoogleAuthManager.classifyCancellationException(
            "[28436] Caller has been temporarily blocked."
        )
        assertTrue(rateLimitErr is com.styleoai.app.data.remote.GoogleSignInResult.Error)
        assertEquals("28436", (rateLimitErr as com.styleoai.app.data.remote.GoogleSignInResult.Error).diagnosticCode)

        val reauthErr = com.styleoai.app.data.remote.GoogleAuthManager.classifyCancellationException(
            "[16] Account reauth failed."
        )
        assertTrue(reauthErr is com.styleoai.app.data.remote.GoogleSignInResult.Error)

        val networkErr = com.styleoai.app.data.remote.GoogleAuthManager.classifyCancellationException(
            "7: Network error occurred"
        )
        assertTrue(networkErr is com.styleoai.app.data.remote.GoogleSignInResult.Error)

        val genuineCancel = com.styleoai.app.data.remote.GoogleAuthManager.classifyCancellationException(
            "activity is cancelled by the user."
        )
        assertEquals(com.styleoai.app.data.remote.GoogleSignInResult.Cancelled, genuineCancel)

        val unknownError = com.styleoai.app.data.remote.GoogleAuthManager.classifyCancellationException(
            "[99999] Unexpected provider state"
        )
        assertTrue(unknownError is com.styleoai.app.data.remote.GoogleSignInResult.Error)
        assertEquals("99999", (unknownError as com.styleoai.app.data.remote.GoogleSignInResult.Error).diagnosticCode)
    }

    @Test
    fun `initial admin provisioning uses asia_south1 callable and fails closed`() = runBlocking {
        assertEquals("asia-south1", com.styleoai.app.data.remote.FirebaseBootstrap.ADMIN_FUNCTIONS_REGION)
        assertEquals("provisionInitialAdmin", com.styleoai.app.data.remote.FirebaseBootstrap.PROVISION_INITIAL_ADMIN_FUNCTION)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = com.styleoai.app.data.remote.FirebaseBootstrap.requestInitialAdminProvisionDetailed(context)
        assertTrue(
            "Expected fail-closed non-Granted result without signed-in Firebase user",
            result !is com.styleoai.app.data.remote.AdminProvisionResult.Granted
        )

        assertEquals(
            com.styleoai.app.data.remote.AdminProvisionResult.NotAuthorized,
            com.styleoai.app.data.remote.FirebaseBootstrap.mapProvisionException(
                com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED
            )
        )
        assertEquals(
            com.styleoai.app.data.remote.AdminProvisionResult.AlreadyClaimedByOther,
            com.styleoai.app.data.remote.FirebaseBootstrap.mapProvisionException(
                com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION
            )
        )
        assertTrue(
            com.styleoai.app.data.remote.FirebaseBootstrap.mapProvisionException(
                com.google.firebase.functions.FirebaseFunctionsException.Code.NOT_FOUND
            ) is com.styleoai.app.data.remote.AdminProvisionResult.Unavailable
        )
        assertTrue(
            com.styleoai.app.data.remote.FirebaseBootstrap.mapProvisionException(
                com.google.firebase.functions.FirebaseFunctionsException.Code.UNAUTHENTICATED
            ) is com.styleoai.app.data.remote.AdminProvisionResult.Error
        )
    }
}
