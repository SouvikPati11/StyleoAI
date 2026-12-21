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
}
