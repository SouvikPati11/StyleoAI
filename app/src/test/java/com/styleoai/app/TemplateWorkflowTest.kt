package com.styleoai.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.styleoai.app.data.local.*
import com.styleoai.app.data.repository.AiGenerationRequest
import com.styleoai.app.data.repository.AiGenerationResponse
import com.styleoai.app.data.repository.AiRepository
import com.styleoai.app.data.repository.StyleoRepository
import com.styleoai.app.model.*
import com.styleoai.app.util.ImageUploadValidator
import com.styleoai.app.viewmodel.StyleoViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeCaptureAiRepository : AiRepository {
    override val requiresFirebaseSetup: Boolean = false
    var lastRequest: AiGenerationRequest? = null

    override suspend fun generate(request: AiGenerationRequest): Result<AiGenerationResponse> {
        lastRequest = request
        return Result.success(
            AiGenerationResponse(
                outputImageUri = "https://example.com/generated/${request.jobId}.png",
                isPreviewPlaceholder = false,
                providerNote = "fake-test-provider"
            )
        )
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TemplateWorkflowTest {

    private lateinit var context: Context
    private lateinit var db: StyleoDatabase
    private lateinit var fakeAi: FakeCaptureAiRepository
    private lateinit var repo: StyleoRepository

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, StyleoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeAi = FakeCaptureAiRepository()
        repo = StyleoRepository(
            context = context,
            db = db,
            sessionStore = SessionStore(context),
            aiRepository = fakeAi
        )
        repo.initialize()
        val now = System.currentTimeMillis()
        db.dao().upsertUser(
            UserEntity(
                uid = "user_std_1",
                email = "souvikpati22@gmail.com",
                photoUrl = null,
                displayName = "Souvik",
                role = UserRole.USER.name,
                notificationsEnabled = true,
                trialEligible = true,
                active = true,
                createdAt = now,
                lastActiveAt = now
            )
        )
        db.dao().upsertWallet(
            WalletEntity(
                userId = "user_std_1",
                paidCredits = 20,
                bonusCredits = 0,
                trialCredits = 0,
                reservedCredits = 0,
                updatedAt = now
            )
        )
        db.dao().upsertUser(
            UserEntity(
                uid = "admin_1",
                email = "verified-admin@example.com",
                photoUrl = null,
                displayName = "Admin",
                role = UserRole.ADMIN.name,
                notificationsEnabled = true,
                trialEligible = false,
                active = true,
                createdAt = now,
                lastActiveAt = now
            )
        )
        db.dao().upsertWallet(
            WalletEntity(
                userId = "admin_1",
                paidCredits = 50,
                bonusCredits = 0,
                trialCredits = 0,
                reservedCredits = 0,
                updatedAt = now
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `image upload validator accepts jpeg png webp under 10MB and rejects invalid files`() {
        assertTrue(ImageUploadValidator.validateMetadata("image/jpeg", 512_000L).isSuccess)
        assertEquals("image/jpeg", ImageUploadValidator.validateMetadata("image/jpg", 512_000L).getOrNull())
        assertTrue(ImageUploadValidator.validateMetadata("image/png", 2_000_000L).isSuccess)
        assertTrue(ImageUploadValidator.validateMetadata("image/webp", 9_999_999L).isSuccess)

        assertTrue(ImageUploadValidator.validateMetadata("image/gif", 50_000L).isFailure)
        assertTrue(ImageUploadValidator.validateMetadata("application/pdf", 50_000L).isFailure)
        assertTrue(ImageUploadValidator.validateMetadata(null, 50_000L).isFailure)
        assertTrue(ImageUploadValidator.validateMetadata("image/jpeg", 0L).isFailure)
        assertTrue(ImageUploadValidator.validateMetadata("image/png", 10L * 1024L * 1024L + 1L).isFailure)
    }

    @Test
    fun `template generation rejects missing user photo even when referenceImageUri exists`() = runBlocking {
        val saved = repo.adminSaveTemplate(
            adminUid = "admin_1",
            existingId = null,
            name = "Editorial Portrait",
            description = "Magazine lighting portrait",
            category = "Portrait",
            previewImageUri = "res://img_tpl_editorial",
            referenceImageUri = "res://img_tpl_editorial_ref",
            generationType = GenerationType.IMAGE_TO_IMAGE,
            prompt = "Luxury editorial portrait with dramatic rim light",
            negativePrompt = "blurry, watermark",
            modelId = "model_studio_fast",
            creditCost = 4,
            aspectRatio = "3:4",
            resolution = "1K",
            trending = true,
            status = TemplateStatus.PUBLISHED,
            sortOrder = 1
        ).getOrThrow()

        val result = repo.submitGenerationJob(
            uid = "user_std_1",
            generationType = GenerationType.IMAGE_TO_IMAGE,
            templateId = saved.id,
            userPrompt = "",
            userInstruction = "keep glasses",
            inputImageUri = null,
            requestedModelId = null,
            aspectRatio = "3:4",
            resolution = "1K"
        )
        assertTrue("I2I must fail when user photo is missing even with reference image", result.isFailure)
    }

    @Test
    fun `template i2i forwards uploaded photo templateId stored prompt and records history`() = runBlocking {
        val saved = repo.adminSaveTemplate(
            adminUid = "admin_1",
            existingId = null,
            name = "Neon Rain Studio",
            description = "Tokyo neon look",
            category = "Cinematic",
            previewImageUri = "res://img_tpl_neon",
            referenceImageUri = "res://img_tpl_neon_ref",
            generationType = GenerationType.BOTH,
            prompt = "Rain-lit neon rooftop cinematic grading",
            negativePrompt = "low quality",
            modelId = "model_studio_fast",
            creditCost = 5,
            aspectRatio = "9:16",
            resolution = "2K",
            trending = true,
            status = TemplateStatus.PUBLISHED,
            sortOrder = 2
        ).getOrThrow()

        val jobId = repo.submitGenerationJob(
            uid = "user_std_1",
            generationType = GenerationType.IMAGE_TO_IMAGE,
            templateId = saved.id,
            userPrompt = "IGNORED_CLIENT_OVERRIDE",
            userInstruction = "softer blue glow",
            inputImageUri = "content://media/picker/user_selfie.jpg",
            requestedModelId = "different_model",
            aspectRatio = "1:1",
            resolution = "1K"
        ).getOrThrow()

        repo.processQueuedJob(jobId)

        val req = fakeAi.lastRequest
        assertNotNull(req)
        assertEquals(saved.id, req!!.templateId)
        assertEquals(GenerationType.IMAGE_TO_IMAGE, req.generationType)
        assertEquals("content://media/picker/user_selfie.jpg", req.inputImageUri)
        assertEquals("softer blue glow", req.userInstruction)
        assertTrue(req.prompt.contains("Rain-lit neon rooftop cinematic grading"))
        assertTrue(req.prompt.contains("softer blue glow"))
        assertFalse(req.prompt.contains("IGNORED_CLIENT_OVERRIDE"))
        assertEquals("model_studio_fast", req.modelId)
        assertEquals("9:16", req.aspectRatio)
        assertEquals("2K", req.resolution)

        val savedJob = repo.observeUserJobs("user_std_1").first().firstOrNull { it.id == jobId }
        assertNotNull(savedJob)
        assertEquals(JobStatus.COMPLETED, savedJob!!.status)
        assertEquals(5, savedJob.creditCost)

        val updatedWallet = repo.observeWallet("user_std_1").first()!!
        assertEquals(15, updatedWallet.availableCredits)
        assertEquals(0, updatedWallet.reservedCredits)

        val updatedTemplate = repo.observeAllTemplates().first().first { it.id == saved.id }
        assertEquals(1, updatedTemplate.usageCount)
    }

    @Test
    fun `unpublished templates are hidden from users and blocked from generation`() = runBlocking {
        val tpl = repo.adminSaveTemplate(
            adminUid = "admin_1",
            existingId = null,
            name = "Draft Style",
            description = "Not yet live",
            category = "Editorial",
            previewImageUri = "res://img_tpl_editorial",
            referenceImageUri = null,
            generationType = GenerationType.IMAGE_TO_IMAGE,
            prompt = "Studio fashion lighting",
            negativePrompt = "",
            modelId = "model_studio_fast",
            creditCost = 3,
            aspectRatio = "3:4",
            resolution = "1K",
            trending = false,
            status = TemplateStatus.PUBLISHED,
            sortOrder = 5
        ).getOrThrow()

        assertTrue(repo.observePublishedTemplates().first().any { it.id == tpl.id })

        repo.adminSetTemplateStatus("admin_1", tpl.id, TemplateStatus.UNPUBLISHED)

        assertFalse(repo.observePublishedTemplates().first().any { it.id == tpl.id })
        assertTrue(repo.observeAllTemplates().first().any { it.id == tpl.id && it.status == TemplateStatus.UNPUBLISHED })

        val userAttempt = repo.submitGenerationJob(
            uid = "user_std_1",
            generationType = GenerationType.IMAGE_TO_IMAGE,
            templateId = tpl.id,
            userPrompt = "",
            userInstruction = "",
            inputImageUri = "content://media/picker/user.jpg",
            requestedModelId = null,
            aspectRatio = "3:4",
            resolution = "1K"
        )
        assertTrue("Unpublished template must be rejected for standard user", userAttempt.isFailure)

        val adminTestAttempt = repo.submitGenerationJob(
            uid = "admin_1",
            generationType = GenerationType.IMAGE_TO_IMAGE,
            templateId = tpl.id,
            userPrompt = "",
            userInstruction = "",
            inputImageUri = "content://media/picker/admin_test.jpg",
            requestedModelId = null,
            aspectRatio = "3:4",
            resolution = "1K"
        )
        assertTrue("Admin should be allowed to test unpublished template", adminTestAttempt.isSuccess)
    }

    @Test
    fun `viewmodel always opens templates in image to image photo upload mode`() {
        val vm = StyleoViewModel(ApplicationProvider.getApplicationContext())
        val baseTpl = StyleTemplate(
            id = "tpl_test_1",
            name = "Test",
            description = "Desc",
            category = "Cyberpunk",
            previewImageUri = "res://img_tpl_cyberpunk",
            referenceImageUri = null,
            generationType = GenerationType.BOTH,
            prompt = "Prompt",
            negativePrompt = "",
            modelId = "model_studio_fast",
            creditCost = 3,
            aspectRatio = "3:4",
            resolution = "2K",
            trending = true,
            status = TemplateStatus.PUBLISHED,
            sortOrder = 1,
            version = 1,
            usageCount = 0,
            createdAt = 1L,
            updatedAt = 1L
        )
        vm.openGeneratorWithTemplate(baseTpl)
        assertEquals(GenerationType.IMAGE_TO_IMAGE, vm.generatorDraft.value.mode)
        assertEquals("tpl_test_1", vm.generatorDraft.value.selectedTemplateId)
        assertEquals("2K", vm.generatorDraft.value.resolution)
        assertEquals("", vm.generatorDraft.value.userInstruction)

        vm.openGeneratorWithTemplate(baseTpl.copy(generationType = GenerationType.TEXT_TO_IMAGE))
        assertEquals(GenerationType.IMAGE_TO_IMAGE, vm.generatorDraft.value.mode)
    }

    @Test
    fun `seeded catalog removes Styleo Pro Editorial and applies Cyberpunk Both 3_4 2K defaults`() = runBlocking {
        val models = repo.observeModels().first()
        assertFalse("model_studio_pro must be removed", models.any { it.id == "model_studio_pro" })
        assertFalse("Styleo Pro Editorial must be removed", models.any { it.displayName.contains("Pro Editorial", ignoreCase = true) })

        val templates = repo.observeAllTemplates().first()
        assertTrue(templates.isNotEmpty())
        assertTrue(templates.none { it.modelId == "model_studio_pro" })

        val cyberpunkTpl = templates.firstOrNull { it.id == "tpl_cyberpunk_neon" }
        assertNotNull(cyberpunkTpl)
        assertEquals("Cyberpunk", cyberpunkTpl!!.category)
        assertEquals(GenerationType.BOTH, cyberpunkTpl.generationType)
        assertEquals("3:4", cyberpunkTpl.aspectRatio)
        assertEquals("2K", cyberpunkTpl.resolution)
    }

    @Test
    fun `template i2i forwards templateCategory to ai repository`() = runBlocking {
        val saved = repo.adminSaveTemplate(
            adminUid = "admin_1",
            existingId = null,
            name = "Cyberpunk Alley",
            description = "Neon rain look",
            category = "Cyberpunk",
            previewImageUri = "res://img_tpl_cyberpunk",
            referenceImageUri = null,
            generationType = GenerationType.BOTH,
            prompt = "Cyberpunk neon alley portrait",
            negativePrompt = "blurry",
            modelId = "model_studio_fast",
            creditCost = 3,
            aspectRatio = "3:4",
            resolution = "2K",
            trending = true,
            status = TemplateStatus.PUBLISHED,
            sortOrder = 1
        ).getOrThrow()

        val jobId = repo.submitGenerationJob(
            uid = "user_std_1",
            generationType = GenerationType.IMAGE_TO_IMAGE,
            templateId = saved.id,
            userPrompt = "",
            userInstruction = "",
            inputImageUri = "content://media/picker/photo.jpg",
            requestedModelId = null,
            aspectRatio = "3:4",
            resolution = "2K"
        ).getOrThrow()

        repo.processQueuedJob(jobId)
        assertEquals("Cyberpunk", fakeAi.lastRequest?.templateCategory)
        assertEquals("3:4", fakeAi.lastRequest?.aspectRatio)
        assertEquals("2K", fakeAi.lastRequest?.resolution)
    }

    @Test
    fun `admin category crud rename duplicate check move and safe delete with reassignment`() = runBlocking {
        val created = repo.adminCreateCategory(
            adminUid = "admin_1",
            name = "Neon Future",
            description = "Futuristic styles",
            sortOrder = 5,
            active = true
        ).getOrThrow()

        val duplicate = repo.adminCreateCategory(
            adminUid = "admin_1",
            name = "neon future",
            description = "Duplicate",
            sortOrder = 6,
            active = true
        )
        assertTrue("Duplicate category slug must be rejected", duplicate.isFailure)

        val tpl = repo.adminSaveTemplate(
            adminUid = "admin_1",
            existingId = null,
            name = "Chrome Portrait",
            description = "Metallic glow",
            category = created.name,
            previewImageUri = "res://img_tpl_cyberpunk",
            referenceImageUri = null,
            generationType = GenerationType.BOTH,
            prompt = "Metallic chrome futuristic portrait",
            negativePrompt = "",
            modelId = "model_studio_fast",
            creditCost = 3,
            aspectRatio = "3:4",
            resolution = "2K",
            trending = false,
            status = TemplateStatus.PUBLISHED,
            sortOrder = 5
        ).getOrThrow()

        val renamed = repo.adminUpdateCategory(
            adminUid = "admin_1",
            categoryId = created.id,
            name = "Chrome SciFi",
            description = "Updated description",
            sortOrder = 5,
            active = true
        ).getOrThrow()
        assertEquals("Chrome SciFi", repo.observeAllTemplates().first().first { it.id == tpl.id }.category)

        val unsafeDelete = repo.adminDeleteCategory("admin_1", renamed.id, reassignToCategoryId = null)
        assertTrue("Deleting non-empty category without reassignment must fail", unsafeDelete.isFailure)

        val cyberpunkCat = repo.observeAllCategories().first().first { it.slug == "cyberpunk" }
        val safeDelete = repo.adminDeleteCategory("admin_1", renamed.id, reassignToCategoryId = cyberpunkCat.id)
        assertTrue("Deleting category with reassignment should succeed", safeDelete.isSuccess)
        assertEquals("Cyberpunk", repo.observeAllTemplates().first().first { it.id == tpl.id }.category)
    }

    @Test
    fun `razorpay test mode checkout handles success idempotency failure and cancel safely`() = runBlocking {
        val pkgId = "pkg_test_pack"
        db.dao().upsertPackage(
            CreditPackageEntity(
                id = pkgId,
                name = "Starter Test Pack",
                credits = 50,
                bonusCredits = 10,
                priceInr = 99.0,
                popular = false,
                available = true
            )
        )
        val initialCredits = repo.observeWallet("user_std_1").first()!!.availableCredits

        // Default repository must refuse unverified local crediting when backend is unconfigured and sandbox mode is off
        assertTrue(
            "Default repo must reject local test order when ENABLE_SANDBOX_MODE is false and backend is unconfigured",
            repo.createTestCreditOrder("user_std_1", pkgId).isFailure
        )

        val testModeRepo = StyleoRepository(
            context = context,
            db = db,
            sessionStore = SessionStore(context),
            aiRepository = fakeAi,
            allowLocalTestPayments = true
        )

        val orderFail = testModeRepo.createTestCreditOrder("user_std_1", pkgId).getOrThrow()
        val resFail = testModeRepo.completeTestCreditOrder("user_std_1", orderFail, TestPaymentOutcome.FAILURE).getOrThrow()
        assertEquals(0, resFail.creditsAdded)
        assertEquals(initialCredits, testModeRepo.observeWallet("user_std_1").first()!!.availableCredits)

        val orderCancel = testModeRepo.createTestCreditOrder("user_std_1", pkgId).getOrThrow()
        val resCancel = testModeRepo.completeTestCreditOrder("user_std_1", orderCancel, TestPaymentOutcome.CANCELLED).getOrThrow()
        assertEquals(0, resCancel.creditsAdded)
        assertEquals(initialCredits, testModeRepo.observeWallet("user_std_1").first()!!.availableCredits)

        val orderSuccess = testModeRepo.createTestCreditOrder("user_std_1", pkgId).getOrThrow()
        val resSuccess = testModeRepo.completeTestCreditOrder("user_std_1", orderSuccess, TestPaymentOutcome.SUCCESS).getOrThrow()
        assertEquals(60, resSuccess.creditsAdded)
        assertEquals(initialCredits + 60, testModeRepo.observeWallet("user_std_1").first()!!.availableCredits)

        // Idempotency: replaying the same order must not double-credit
        val replay = testModeRepo.completeTestCreditOrder("user_std_1", orderSuccess, TestPaymentOutcome.SUCCESS).getOrThrow()
        assertEquals(0, replay.creditsAdded)
        assertEquals(initialCredits + 60, testModeRepo.observeWallet("user_std_1").first()!!.availableCredits)
    }

    @Test
    fun `email address alone never grants admin role`() = runBlocking {
        val user = repo.observeUser("user_std_1").first()!!
        assertEquals("souvikpati22@gmail.com", user.email)
        assertEquals(UserRole.USER, user.role)
    }
}
