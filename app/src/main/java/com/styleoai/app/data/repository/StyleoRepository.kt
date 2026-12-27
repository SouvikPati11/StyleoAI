package com.styleoai.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.styleoai.app.BuildConfig
import com.styleoai.app.data.local.*
import com.styleoai.app.data.remote.AdminCategorySaveDto
import com.styleoai.app.data.remote.AdminTemplateSaveDto
import com.styleoai.app.data.remote.CategoryDto
import com.styleoai.app.data.remote.CreateOrderRequestDto
import com.styleoai.app.data.remote.FirebaseBootstrap
import com.styleoai.app.data.remote.StyleoApiClient
import com.styleoai.app.data.remote.TemplateDto
import com.styleoai.app.data.remote.TestPaymentVerifyRequestDto
import com.styleoai.app.model.*
import org.json.JSONObject
import kotlinx.coroutines.flow.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class StyleoRepository(
    private val context: Context,
    private val db: StyleoDatabase,
    private val sessionStore: SessionStore,
    val aiRepository: AiRepository,
    private val allowLocalTestPayments: Boolean = BuildConfig.ENABLE_SANDBOX_MODE
) {
    private val dao = db.dao()

    val activeUid: Flow<String?> = sessionStore.activeUid
    val themeMode: Flow<AppThemeMode> = sessionStore.themeMode

    suspend fun setThemeMode(mode: AppThemeMode) {
        sessionStore.setThemeMode(mode)
    }

    suspend fun initialize() {
        seedInitialCatalogIfNeeded(dao)
    }

    // ---- Auth / Google Sign-In (Role strictly from server-issued Firebase Custom Claims) ----

    suspend fun syncAuthenticatedFirebaseSession(): Result<UserProfile> {
        val fbUser = FirebaseBootstrap.authOrNull(context)?.currentUser
            ?: return Result.failure(IllegalStateException("Google Sign-In session missing."))
        val api = StyleoApiClient.create(context)
        val cachedAdmin = FirebaseBootstrap.isCurrentUserAdmin(context, forceRefresh = false)
        // Server-side callable decides eligibility strictly from verified Firebase Auth identity.
        // Never checks email or grants admin on the client.
        val serverAdmin = if (cachedAdmin) {
            true
        } else {
            FirebaseBootstrap.requestInitialAdminProvisionAndRefresh(context)
        }

        val remoteUser = if (api != null) {
            runCatching { api.bootstrapSession() }.getOrNull()?.body()?.user
        } else {
            null
        }
        val firestoreDoc = if (remoteUser == null) {
            FirebaseBootstrap.readUserProfileDoc(context, fbUser.uid)
        } else {
            null
        }

        // Security invariant: NEVER grant ADMIN privileges based on email address or domain.
        val role = when {
            remoteUser?.role == "ADMIN" || serverAdmin -> "ADMIN"
            else -> "USER"
        }
        val active = remoteUser?.active ?: (firestoreDoc?.get("active") as? Boolean ?: true)
        if (!active) {
            FirebaseBootstrap.signOut(context)
            return Result.failure(IllegalStateException("This account is blocked. Please contact support."))
        }

        val googleEmail = fbUser.email?.trim().orEmpty()
        val email = remoteUser?.email?.takeIf { it.isNotBlank() }
            ?: (firestoreDoc?.get("email") as? String)?.takeIf { it.isNotBlank() }
            ?: googleEmail
        val photoUrl = remoteUser?.photoUrl?.takeIf { it.isNotBlank() }
            ?: (firestoreDoc?.get("photoUrl") as? String)?.takeIf { it.isNotBlank() }
            ?: fbUser.photoUrl?.toString()
        val existingLocal = dao.getUser(fbUser.uid)
        val displayName = remoteUser?.displayName?.takeIf { it.isNotBlank() }
            ?: (firestoreDoc?.get("displayName") as? String)?.takeIf { it.isNotBlank() }
            ?: fbUser.displayName?.takeIf { it.isNotBlank() }
            ?: existingLocal?.displayName?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "Creator"
        val notificationsEnabled = remoteUser?.notificationsEnabled
            ?: (firestoreDoc?.get("notificationsEnabled") as? Boolean)
            ?: existingLocal?.notificationsEnabled
            ?: true
        val trialEligible = remoteUser?.trialEligible
            ?: (firestoreDoc?.get("trialEligible") as? Boolean)
            ?: (role != "ADMIN")

        // Best-effort owner-scoped update on existing Firestore user doc (rule allows lastActiveAt)
        if (firestoreDoc != null) {
            FirebaseBootstrap.touchLastActiveInFirestore(context, fbUser.uid)
        }

        val now = System.currentTimeMillis()
        val profile = UserEntity(
            uid = fbUser.uid,
            email = email,
            photoUrl = photoUrl,
            displayName = displayName,
            role = role,
            notificationsEnabled = notificationsEnabled,
            trialEligible = trialEligible,
            active = true,
            createdAt = existingLocal?.createdAt ?: now,
            lastActiveAt = now
        )
        dao.upsertUser(profile)
        if (dao.getWallet(fbUser.uid) == null) {
            dao.upsertWallet(WalletEntity(fbUser.uid, 0, 0, 0, 0, now))
        }
        sessionStore.setActiveUid(profile.uid)
        return Result.success(profile.toDomain())
    }

    /**
     * Manually re-runs the server-side `provisionInitialAdmin` callable (`asia-south1`)
     * for the currently authenticated Firebase user and re-syncs local profile state only
     * when the refreshed server-issued ID token contains `claims["admin"] == true`.
     */
    suspend fun triggerInitialAdminProvisionAndSync(): com.styleoai.app.data.remote.AdminProvisionResult {
        val result = FirebaseBootstrap.requestInitialAdminProvisionDetailed(context)
        if (result is com.styleoai.app.data.remote.AdminProvisionResult.Granted) {
            syncAuthenticatedFirebaseSession()
        }
        return result
    }

    suspend fun logout() {
        FirebaseBootstrap.signOut(context)
        sessionStore.setActiveUid(null)
    }

    suspend fun deleteAccount(uid: String): Result<Unit> {
        return try {
            db.withTransaction {
                dao.deleteUserJobs(uid)
                dao.deleteUserTransactions(uid)
                dao.deleteWallet(uid)
                dao.deleteUser(uid)
            }
            FirebaseBootstrap.signOut(context)
            sessionStore.setActiveUid(null)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- User Flows ----

    fun observeUser(uid: String): Flow<UserProfile?> =
        dao.observeUser(uid).map { it?.toDomain() }

    fun observeWallet(uid: String): Flow<WalletSummary?> =
        dao.observeWallet(uid).map { it?.toDomain() }

    fun observeTransactions(uid: String): Flow<List<CreditTransaction>> =
        dao.observeTransactions(uid).map { list -> list.map { it.toDomain() } }

    fun observePublishedTemplates(): Flow<List<StyleTemplate>> =
        dao.observePublishedTemplates().map { list -> list.map { it.toDomain() } }

    fun observeActiveCategories(): Flow<List<TemplateCategory>> =
        combine(dao.observeActiveCategories(), dao.observePublishedTemplates()) { cats, templates ->
            cats.map { cat ->
                cat.toDomain(templateCount = templates.count { it.category.equals(cat.name, ignoreCase = true) })
            }
        }

    fun observeAllCategories(): Flow<List<TemplateCategory>> =
        combine(dao.observeAllCategories(), dao.observeAllTemplates()) { cats, templates ->
            cats.map { cat ->
                cat.toDomain(templateCount = templates.count { it.category.equals(cat.name, ignoreCase = true) })
            }
        }

    fun observeFavoriteIds(uid: String): Flow<Set<String>> =
        dao.observeFavoriteIds(uid).map { it.toSet() }

    fun observeUserJobs(uid: String): Flow<List<GenerationJob>> =
        dao.observeUserJobs(uid).map { list -> list.map { it.toDomain() } }

    fun observeJob(jobId: String): Flow<GenerationJob?> =
        dao.observeJob(jobId).map { it?.toDomain() }

    fun observeUserSubscription(uid: String): Flow<UserSubscription?> =
        dao.observeUserSubscription(uid).map { it?.toDomain() }

    fun observeUserPayments(uid: String): Flow<List<PaymentRecord>> =
        dao.observeUserPayments(uid).map { list -> list.map { it.toDomain() } }

    fun observePlans(): Flow<List<SubscriptionPlan>> =
        dao.observePlans().map { list -> list.map { it.toDomain() } }

    fun observePackages(): Flow<List<CreditPackage>> =
        dao.observePackages().map { list -> list.map { it.toDomain() } }

    fun observeUserNotifications(uid: String): Flow<List<AppNotification>> =
        dao.observeUserNotifications(uid).map { list -> list.map { it.toDomain() } }

    fun observeSettings(): Flow<AppSettings> =
        dao.observeSettings().map {
            it?.toDomain() ?: AppSettings(
                maintenanceMode = false,
                allowUserModelSelection = true,
                freeTrialEnabled = true,
                defaultTrialPlanId = "plan_pro_monthly",
                rateLimitPerMinute = 10,
                announcementBanner = "",
                supportEmail = "support@styleoai.app",
                minimumAppVersion = "1.0.0"
            )
        }

    fun observeModels(): Flow<List<AiModelConfig>> =
        dao.observeAllModels().map { list -> list.map { it.toDomain() } }

    fun isTrialDismissedFor(uid: String): Flow<Boolean> =
        sessionStore.isTrialDismissedFor(uid)

    suspend fun dismissTrialPopup(uid: String) {
        sessionStore.setTrialDismissedFor(uid, true)
    }

    suspend fun toggleFavorite(uid: String, templateId: String, currentlyFav: Boolean) {
        val key = "${uid}_$templateId"
        if (currentlyFav) dao.removeFavorite(key)
        else dao.addFavorite(FavoriteTemplateEntity(key, uid, templateId, System.currentTimeMillis()))
    }

    suspend fun updateProfile(uid: String, displayName: String, notificationsEnabled: Boolean): Result<Unit> {
        val trimmed = displayName.trim()
        if (trimmed.length < 2) return Result.failure(IllegalArgumentException("Name must be at least 2 characters."))
        val user = dao.getUser(uid) ?: return Result.failure(IllegalStateException("User not found"))
        dao.upsertUser(user.copy(displayName = trimmed, notificationsEnabled = notificationsEnabled, lastActiveAt = System.currentTimeMillis()))
        FirebaseBootstrap.updateOwnProfileInFirestore(context, uid, trimmed, notificationsEnabled)
        return Result.success(Unit)
    }

    suspend fun markNotificationRead(id: String) {
        dao.markNotificationRead(id)
    }

    // ---- Free Trial + AutoPay Authorization (Sandbox verified flow) ----

    suspend fun startFreeTrialWithAutoPay(
        uid: String,
        planId: String,
        mandateMethod: String,
        idempotencyKey: String = "trial_${uid}_$planId"
    ): Result<UserSubscription> {
        if (!BuildConfig.ENABLE_SANDBOX_MODE) {
            return Result.failure(
                IllegalStateException(
                    "Trial activation requires verified backend AutoPay mandate authorization (Razorpay / Play Billing)."
                )
            )
        }
        return try {
            val existingPayment = dao.getPaymentByIdempotencyKey(idempotencyKey)
            if (existingPayment != null) {
                val existingSub = dao.getUserSubscription(uid)
                if (existingSub != null) return Result.success(existingSub.toDomain())
            }
            val user = dao.getUser(uid) ?: return Result.failure(IllegalStateException("User not found"))
            if (!user.trialEligible) return Result.failure(IllegalStateException("Free trial has already been used for this account."))
            val plan = dao.getPlan(planId) ?: return Result.failure(IllegalStateException("Selected plan unavailable."))

            val now = System.currentTimeMillis()
            val trialEnds = now + plan.trialDurationDays * 86_400_000L
            val subId = newId("sub")
            val paymentId = newId("pay")

            val subEntity = SubscriptionEntity(
                id = subId,
                userId = uid,
                planId = plan.id,
                planName = plan.name,
                priceInr = plan.priceInr,
                billingFrequency = plan.billingFrequency,
                status = SubscriptionStatus.TRIALING.name,
                autoPayStatus = "Authorized ($mandateMethod - Sandbox)",
                mandateReference = "mnd_${UUID.randomUUID().toString().take(8)}",
                trialEndsAt = trialEnds,
                nextBillingAt = trialEnds,
                startedAt = now,
                cancelledAt = null
            )

            db.withTransaction {
                dao.upsertSubscription(subEntity)
                dao.upsertUser(user.copy(trialEligible = false, lastActiveAt = now))
                dao.upsertPayment(
                    PaymentEntity(
                        id = paymentId,
                        userId = uid,
                        kind = PaymentKind.TRIAL_AUTH.name,
                        referenceId = subId,
                        description = "${plan.name} AutoPay mandate verification (Sandbox)",
                        amountInr = plan.authAmountInr,
                        feeInr = 0.0,
                        status = PaymentStatus.SUCCESS.name,
                        providerRef = "rzp_sandbox_${paymentId.takeLast(6)}",
                        idempotencyKey = idempotencyKey,
                        timestamp = now
                    )
                )
                val wallet = dao.getWallet(uid) ?: WalletEntity(uid, 0, 0, 0, 0, now)
                val prev = wallet.paidCredits + wallet.bonusCredits + wallet.trialCredits
                val updatedWallet = wallet.copy(trialCredits = wallet.trialCredits + plan.trialCredits, updatedAt = now)
                dao.upsertWallet(updatedWallet)
                dao.insertTransaction(
                    CreditTransactionEntity(
                        id = newId("tx"),
                        userId = uid,
                        type = CreditTxType.TRIAL_GRANT.name,
                        amount = plan.trialCredits,
                        previousBalance = prev,
                        newBalance = prev + plan.trialCredits,
                        referenceId = subId,
                        note = "${plan.trialDurationDays}-day free trial credits (${plan.name})",
                        status = "COMPLETED",
                        timestamp = now
                    )
                )
                dao.upsertNotification(
                    NotificationEntity(
                        id = newId("notif"),
                        userId = uid,
                        title = "Free Trial Activated",
                        body = "${plan.trialCredits} trial credits added for ${plan.name}. First billing scheduled after ${plan.trialDurationDays} days unless cancelled.",
                        category = "SUBSCRIPTION",
                        read = false,
                        timestamp = now
                    )
                )
            }
            sessionStore.setTrialDismissedFor(uid, true)
            Result.success(subEntity.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelSubscription(uid: String): Result<Unit> {
        return try {
            val sub = dao.getUserSubscription(uid) ?: return Result.failure(IllegalStateException("No active subscription."))
            val now = System.currentTimeMillis()
            dao.upsertSubscription(
                sub.copy(
                    status = SubscriptionStatus.CANCELLED.name,
                    autoPayStatus = "Mandate Cancelled (No future charges)",
                    cancelledAt = now
                )
            )
            dao.upsertNotification(
                NotificationEntity(
                    id = newId("notif"),
                    userId = uid,
                    title = "Subscription Cancelled",
                    body = "${sub.planName} renewal has been stopped. Remaining credits remain available.",
                    category = "SUBSCRIPTION",
                    read = false,
                    timestamp = now
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- Razorpay Test Mode / Demo Credit Package Checkout ----

    suspend fun createTestCreditOrder(uid: String, packageId: String): Result<TestPaymentOrder> {
        val pkg = dao.getPackage(packageId) ?: return Result.failure(IllegalStateException("Package unavailable."))
        if (StyleoApiClient.isConfigured()) {
            return runCatching {
                val api = StyleoApiClient.create(context)
                    ?: throw IllegalStateException("Backend API client unavailable.")
                val resp = api.createTestCreditOrder(CreateOrderRequestDto(packageId))
                if (!resp.isSuccessful) {
                    val raw = resp.errorBody()?.string().orEmpty()
                    val msg = runCatching { JSONObject(raw).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "Test order rejected (HTTP ${resp.code()})."
                    throw IllegalStateException(msg)
                }
                val body = resp.body() ?: throw IllegalStateException("Empty test order response.")
                if (!body.mode.equals("TEST", ignoreCase = true)) {
                    throw IllegalStateException("Refusing non-TEST mode order inside Test Mode checkout.")
                }
                TestPaymentOrder(
                    orderId = body.orderId,
                    packageId = pkg.id,
                    packageName = pkg.name,
                    amountInr = body.amountPaise / 100.0,
                    amountPaise = body.amountPaise,
                    currency = body.currency,
                    keyId = body.keyId,
                    credits = body.credits.takeIf { it > 0 } ?: pkg.credits,
                    bonusCredits = body.bonusCredits.takeIf { it >= 0 } ?: pkg.bonusCredits,
                    isBackendBacked = true
                )
            }
        }
        if (!allowLocalTestPayments) {
            return Result.failure(
                IllegalStateException(
                    "Razorpay Test Mode requires the backend API URL (STYLEO_API_BASE_URL) with TEST keys configured."
                )
            )
        }
        val orderId = "order_demo_${UUID.randomUUID().toString().take(12)}"
        return Result.success(
            TestPaymentOrder(
                orderId = orderId,
                packageId = pkg.id,
                packageName = pkg.name,
                amountInr = pkg.priceInr,
                amountPaise = Math.round(pkg.priceInr * 100.0),
                currency = "INR",
                keyId = "rzp_test_demo_local",
                credits = pkg.credits,
                bonusCredits = pkg.bonusCredits,
                isBackendBacked = false
            )
        )
    }

    suspend fun completeTestCreditOrder(
        uid: String,
        order: TestPaymentOrder,
        outcome: TestPaymentOutcome
    ): Result<TestPaymentResult> {
        val pkg = dao.getPackage(order.packageId) ?: return Result.failure(IllegalStateException("Package unavailable."))
        val now = System.currentTimeMillis()
        val idempotency = "test_${order.orderId}"

        if (order.isBackendBacked && StyleoApiClient.isConfigured()) {
            return runCatching {
                val api = StyleoApiClient.create(context)
                    ?: throw IllegalStateException("Backend API client unavailable.")
                val resp = api.verifyTestPayment(
                    TestPaymentVerifyRequestDto(
                        packageId = order.packageId,
                        orderId = order.orderId,
                        outcome = outcome.name
                    )
                )
                val body = resp.body()
                if (!resp.isSuccessful || body == null) {
                    val raw = resp.errorBody()?.string().orEmpty()
                    val msg = runCatching { JSONObject(raw).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "Verification failed (HTTP ${resp.code()})."
                    throw IllegalStateException(msg)
                }
                val payId = body.paymentId ?: "pay_test_${now % 1000000}"
                val status = when {
                    body.status.equals("SUCCESS", true) && body.signatureVerified -> PaymentStatus.SUCCESS
                    body.status.equals("CANCELLED", true) -> PaymentStatus.FAILED
                    else -> PaymentStatus.FAILED
                }
                recordTestPaymentLocally(
                    uid = uid,
                    pkg = pkg,
                    orderId = order.orderId,
                    paymentId = payId,
                    status = status,
                    idempotencyKey = idempotency,
                    noteSuffix = "TEST MODE · ${if (body.signatureVerified) "Server HMAC Verified" else body.status}",
                    creditWallet = status == PaymentStatus.SUCCESS && body.signatureVerified,
                    now = now
                )
                TestPaymentResult(
                    orderId = order.orderId,
                    paymentId = body.paymentId,
                    outcome = outcome,
                    statusMessage = body.message.ifBlank {
                        when (outcome) {
                            TestPaymentOutcome.SUCCESS -> "Test payment verified on server. ${body.creditsAdded} credits added."
                            TestPaymentOutcome.FAILURE -> "Test payment marked as FAILED. No credits added."
                            TestPaymentOutcome.CANCELLED -> "Test payment cancelled. No credits added."
                        }
                    },
                    serverVerified = body.signatureVerified,
                    creditsAdded = if (status == PaymentStatus.SUCCESS && body.signatureVerified) body.creditsAdded else 0
                )
            }
        }

        if (!allowLocalTestPayments) {
            return Result.failure(
                IllegalStateException("Demo test payments without backend require a debug sandbox build.")
            )
        }

        return try {
            val payId = "pay_demo_${UUID.randomUUID().toString().take(10)}"
            val isSuccess = outcome == TestPaymentOutcome.SUCCESS
            val status = if (isSuccess) PaymentStatus.SUCCESS else PaymentStatus.FAILED
            val added = recordTestPaymentLocally(
                uid = uid,
                pkg = pkg,
                orderId = order.orderId,
                paymentId = payId,
                status = status,
                idempotencyKey = idempotency,
                noteSuffix = when (outcome) {
                    TestPaymentOutcome.SUCCESS -> "DEMO TEST MODE (Local Sandbox)"
                    TestPaymentOutcome.FAILURE -> "DEMO TEST MODE (Simulated Failure)"
                    TestPaymentOutcome.CANCELLED -> "DEMO TEST MODE (Cancelled)"
                },
                creditWallet = isSuccess,
                now = now
            )
            Result.success(
                TestPaymentResult(
                    orderId = order.orderId,
                    paymentId = if (outcome == TestPaymentOutcome.CANCELLED) null else payId,
                    outcome = outcome,
                    statusMessage = when (outcome) {
                        TestPaymentOutcome.SUCCESS -> "Demo test payment succeeded (no real charge). $added credits added locally."
                        TestPaymentOutcome.FAILURE -> "Simulated payment failure recorded. No credits added."
                        TestPaymentOutcome.CANCELLED -> "Test payment cancelled by user. No credits added."
                    },
                    serverVerified = false,
                    creditsAdded = added
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun recordTestPaymentLocally(
        uid: String,
        pkg: CreditPackageEntity,
        orderId: String,
        paymentId: String,
        status: PaymentStatus,
        idempotencyKey: String,
        noteSuffix: String,
        creditWallet: Boolean,
        now: Long
    ): Int {
        var added = 0
        db.withTransaction {
            if (dao.getPaymentByIdempotencyKey(idempotencyKey) != null) return@withTransaction
            val totalCredits = pkg.credits + pkg.bonusCredits
            val fee = pkg.priceInr * 0.02
            dao.upsertPayment(
                PaymentEntity(
                    id = paymentId,
                    userId = uid,
                    kind = PaymentKind.CREDIT_PACKAGE.name,
                    referenceId = pkg.id,
                    description = "${pkg.name} (${pkg.credits} + ${pkg.bonusCredits} bonus · $noteSuffix)",
                    amountInr = pkg.priceInr,
                    feeInr = if (creditWallet) fee else 0.0,
                    status = status.name,
                    providerRef = "$orderId|$paymentId",
                    idempotencyKey = idempotencyKey,
                    timestamp = now
                )
            )
            if (creditWallet) {
                val wallet = dao.getWallet(uid) ?: WalletEntity(uid, 0, 0, 0, 0, now)
                val prev = wallet.paidCredits + wallet.bonusCredits + wallet.trialCredits
                dao.upsertWallet(
                    wallet.copy(
                        paidCredits = wallet.paidCredits + pkg.credits,
                        bonusCredits = wallet.bonusCredits + pkg.bonusCredits,
                        updatedAt = now
                    )
                )
                dao.insertTransaction(
                    CreditTransactionEntity(
                        id = newId("tx"),
                        userId = uid,
                        type = CreditTxType.PACKAGE_PURCHASE.name,
                        amount = totalCredits,
                        previousBalance = prev,
                        newBalance = prev + totalCredits,
                        referenceId = paymentId,
                        note = "${pkg.name} ($noteSuffix)",
                        status = "COMPLETED",
                        timestamp = now
                    )
                )
                added = totalCredits
            }
        }
        return added
    }

    // ---- Atomic Credit Reservation + Async AI Generation Job ----

    suspend fun submitGenerationJob(
        uid: String,
        generationType: GenerationType,
        templateId: String?,
        userPrompt: String,
        userInstruction: String,
        inputImageUri: String?,
        requestedModelId: String?,
        aspectRatio: String,
        resolution: String
    ): Result<String> {
        val settings = dao.getSettings()
        if (settings?.maintenanceMode == true) {
            return Result.failure(IllegalStateException("Studio is temporarily under maintenance."))
        }
        val user = dao.getUser(uid)
        val template = if (!templateId.isNullOrBlank()) dao.getTemplate(templateId) else null
        if (templateId != null && template == null) {
            return Result.failure(IllegalStateException("Template no longer exists."))
        }
        if (template != null && template.status != TemplateStatus.PUBLISHED.name && user?.role != UserRole.ADMIN.name) {
            return Result.failure(IllegalStateException("This template is currently unpublished."))
        }
        if (template != null &&
            template.generationType != GenerationType.BOTH.name &&
            template.generationType != generationType.name
        ) {
            return Result.failure(
                IllegalArgumentException("This template only supports ${template.generationType.replace('_', '-').lowercase()} generation.")
            )
        }

        // Authoritative backend calculation: NEVER trust client creditCost or template prompt/model!
        val effectiveModelId = if (template != null) {
            template.modelId
        } else if (settings?.allowUserModelSelection != false && !requestedModelId.isNullOrBlank()) {
            requestedModelId
        } else {
            dao.observeAllModels().first().firstOrNull {
                it.enabled && if (generationType == GenerationType.IMAGE_TO_IMAGE) it.defaultForI2i else it.defaultForT2i
            }?.id ?: "model_studio_fast"
        }

        val model = dao.getModel(effectiveModelId)
            ?: return Result.failure(IllegalStateException("Selected AI model is unavailable."))
        if (!model.enabled) {
            return Result.failure(IllegalStateException("${model.displayName} is currently disabled by admin."))
        }

        val resMultiplier = OutputResolution.entries.firstOrNull { it.code == resolution }?.multiplier ?: 1
        val authoritativeCost = if (template != null) template.creditCost else (model.creditCost * resMultiplier).coerceAtLeast(1)
        val effectivePrompt = if (template != null) {
            val basePrompt = template.prompt.ifBlank { "Apply the ${template.name} visual style" }
            if (userInstruction.isNotBlank()) "$basePrompt. User refinement: ${userInstruction.trim()}"
            else basePrompt
        } else {
            userPrompt.trim()
        }
        if (effectivePrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a prompt or pick a template."))
        }
        // Always require the user's own source photograph for IMAGE_TO_IMAGE — never substitute template preview/reference!
        if (generationType == GenerationType.IMAGE_TO_IMAGE && inputImageUri.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Please upload your source photograph for Image-to-Image generation."))
        }

        val jobId = newId("job")
        val now = System.currentTimeMillis()

        // Step 1: Atomic credit reservation
        try {
            db.withTransaction {
                val wallet = dao.getWallet(uid) ?: throw IllegalStateException("Wallet not found.")
                val available = wallet.paidCredits + wallet.bonusCredits + wallet.trialCredits
                if (available < authoritativeCost) {
                    throw IllegalStateException("Insufficient credits. Need $authoritativeCost, available $available.")
                }
                var remaining = authoritativeCost
                val takeTrial = minOf(wallet.trialCredits, remaining)
                remaining -= takeTrial
                val takeBonus = minOf(wallet.bonusCredits, remaining)
                remaining -= takeBonus
                val takePaid = minOf(wallet.paidCredits, remaining)

                val newWallet = wallet.copy(
                    trialCredits = wallet.trialCredits - takeTrial,
                    bonusCredits = wallet.bonusCredits - takeBonus,
                    paidCredits = wallet.paidCredits - takePaid,
                    reservedCredits = wallet.reservedCredits + authoritativeCost,
                    updatedAt = now
                )
                dao.upsertWallet(newWallet)
                dao.insertTransaction(
                    CreditTransactionEntity(
                        id = newId("tx"),
                        userId = uid,
                        type = CreditTxType.RESERVE.name,
                        amount = -authoritativeCost,
                        previousBalance = available,
                        newBalance = available - authoritativeCost,
                        referenceId = jobId,
                        note = "Reserved for ${template?.name ?: generationType.label}",
                        status = "RESERVED",
                        timestamp = now
                    )
                )
                dao.upsertJob(
                    GenerationJobEntity(
                        id = jobId,
                        userId = uid,
                        templateId = template?.id,
                        templateName = template?.name ?: "Custom ${generationType.label}",
                        templateVersion = template?.version ?: 0,
                        generationType = generationType.name,
                        prompt = effectivePrompt,
                        userInstruction = userInstruction.trim(),
                        inputImageUri = inputImageUri,
                        outputImageUri = null,
                        modelId = model.id,
                        aspectRatio = template?.aspectRatio ?: aspectRatio,
                        resolution = template?.resolution ?: resolution,
                        creditCost = authoritativeCost,
                        estimatedApiCostInr = model.estimatedCostPerGenInr * resMultiplier,
                        isEstimatedCost = true,
                        isPreviewPlaceholder = aiRepository.requiresFirebaseSetup,
                        status = JobStatus.QUEUED.name,
                        errorMessage = null,
                        createdAt = now,
                        completedAt = null
                    )
                )
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return Result.success(jobId)
    }

    suspend fun processQueuedJob(jobId: String) {
        val job = dao.getJob(jobId) ?: return
        if (job.status != JobStatus.QUEUED.name && job.status != JobStatus.PROCESSING.name) return
        val template = job.templateId?.let { dao.getTemplate(it) }
        val model = dao.getModel(job.modelId)

        dao.upsertJob(job.copy(status = JobStatus.PROCESSING.name))
        val aiResult = aiRepository.generate(
            AiGenerationRequest(
                jobId = job.id,
                generationType = GenerationType.entries.firstOrNull { it.name == job.generationType } ?: GenerationType.TEXT_TO_IMAGE,
                templateId = job.templateId,
                templateCategory = template?.category,
                userInstruction = job.userInstruction,
                prompt = job.prompt,
                negativePrompt = template?.negativePrompt.orEmpty(),
                modelId = job.modelId,
                aspectRatio = job.aspectRatio,
                resolution = job.resolution,
                inputImageUri = job.inputImageUri,
                templatePreviewUri = template?.previewImageUri
            )
        )

        val now = System.currentTimeMillis()
        db.withTransaction {
            val freshJob = dao.getJob(jobId) ?: return@withTransaction
            if (freshJob.status == JobStatus.CANCELLED.name) return@withTransaction
            val wallet = dao.getWallet(freshJob.userId)

            aiResult.fold(
                onSuccess = { response ->
                    dao.upsertJob(
                        freshJob.copy(
                            status = JobStatus.COMPLETED.name,
                            outputImageUri = response.outputImageUri,
                            isPreviewPlaceholder = response.isPreviewPlaceholder,
                            errorMessage = null,
                            completedAt = now
                        )
                    )
                    if (wallet != null) {
                        val newReserved = (wallet.reservedCredits - freshJob.creditCost).coerceAtLeast(0)
                        dao.upsertWallet(wallet.copy(reservedCredits = newReserved, updatedAt = now))
                        val avail = wallet.paidCredits + wallet.bonusCredits + wallet.trialCredits
                        dao.insertTransaction(
                            CreditTransactionEntity(
                                id = newId("tx"),
                                userId = freshJob.userId,
                                type = CreditTxType.DEDUCT.name,
                                amount = -freshJob.creditCost,
                                previousBalance = avail + freshJob.creditCost,
                                newBalance = avail,
                                referenceId = freshJob.id,
                                note = "Finalized generation (${freshJob.templateName})",
                                status = "FINALIZED",
                                timestamp = now
                            )
                        )
                    }
                    if (template != null) {
                        dao.upsertTemplate(template.copy(usageCount = template.usageCount + 1))
                    }
                    if (model != null) {
                        dao.upsertModel(model.copy(totalCalls = model.totalCalls + 1))
                    }
                    dao.upsertNotification(
                        NotificationEntity(
                            id = newId("notif"),
                            userId = freshJob.userId,
                            title = "Creation Ready",
                            body = "${freshJob.templateName} finished processing.",
                            category = "GENERATION",
                            read = false,
                            timestamp = now
                        )
                    )
                },
                onFailure = { error ->
                    dao.upsertJob(
                        freshJob.copy(
                            status = JobStatus.FAILED.name,
                            errorMessage = error.message ?: "Generation failed.",
                            completedAt = now
                        )
                    )
                    if (wallet != null) {
                        val prevAvail = wallet.paidCredits + wallet.bonusCredits + wallet.trialCredits
                        dao.upsertWallet(
                            wallet.copy(
                                paidCredits = wallet.paidCredits + freshJob.creditCost,
                                reservedCredits = (wallet.reservedCredits - freshJob.creditCost).coerceAtLeast(0),
                                updatedAt = now
                            )
                        )
                        dao.insertTransaction(
                            CreditTransactionEntity(
                                id = newId("tx"),
                                userId = freshJob.userId,
                                type = CreditTxType.RELEASE.name,
                                amount = freshJob.creditCost,
                                previousBalance = prevAvail,
                                newBalance = prevAvail + freshJob.creditCost,
                                referenceId = freshJob.id,
                                note = "Auto-refunded failed job",
                                status = "REFUNDED",
                                timestamp = now
                            )
                        )
                    }
                    if (model != null) {
                        dao.upsertModel(model.copy(totalCalls = model.totalCalls + 1, failedCalls = model.failedCalls + 1))
                    }
                }
            )
        }
    }

    suspend fun deleteJob(jobId: String) {
        dao.deleteJob(jobId)
    }

    // ---- Admin Flows ----

    fun observeAllUsers(): Flow<List<UserProfile>> =
        dao.observeAllUsers().map { list -> list.map { it.toDomain() } }

    fun observeAllWallets(): Flow<List<WalletSummary>> =
        dao.observeAllWallets().map { list -> list.map { it.toDomain() } }

    fun observeAllTemplates(): Flow<List<StyleTemplate>> =
        dao.observeAllTemplates().map { list -> list.map { it.toDomain() } }

    fun observeTemplateVersions(templateId: String): Flow<List<TemplateVersionRecord>> =
        dao.observeTemplateVersions(templateId).map { list -> list.map { it.toDomain() } }

    fun observeAllJobs(): Flow<List<GenerationJob>> =
        dao.observeAllJobs().map { list -> list.map { it.toDomain() } }

    fun observeAllSubscriptions(): Flow<List<UserSubscription>> =
        dao.observeAllSubscriptions().map { list -> list.map { it.toDomain() } }

    fun observeAllPayments(): Flow<List<PaymentRecord>> =
        dao.observeAllPayments().map { list -> list.map { it.toDomain() } }

    fun observeAllRefunds(): Flow<List<RefundRecord>> =
        dao.observeAllRefunds().map { list -> list.map { it.toDomain() } }

    fun observeAllTransactions(): Flow<List<CreditTransaction>> =
        dao.observeAllTransactions().map { list -> list.map { it.toDomain() } }

    fun observeAuditLogs(): Flow<List<AdminAuditLog>> =
        dao.observeAuditLogs().map { list -> list.map { it.toDomain() } }

    suspend fun adminSaveTemplate(
        adminUid: String,
        existingId: String?,
        name: String,
        description: String,
        category: String,
        previewImageUri: String,
        referenceImageUri: String?,
        generationType: GenerationType,
        prompt: String,
        negativePrompt: String,
        modelId: String,
        creditCost: Int,
        aspectRatio: String,
        resolution: String,
        trending: Boolean,
        status: TemplateStatus,
        sortOrder: Int
    ): Result<StyleTemplate> {
        if (name.isBlank() || prompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Template name and AI prompt are required."))
        }
        val now = System.currentTimeMillis()
        val prev = existingId?.let { dao.getTemplate(it) }
        val id = prev?.id ?: newId("tpl")
        val nextVersion = (prev?.version ?: 0) + 1
        val entity = TemplateEntity(
            id = id,
            name = name.trim(),
            description = description.trim(),
            category = category.trim().ifBlank { "Cyberpunk" },
            previewImageUri = previewImageUri.ifBlank { "res://img_tpl_cyberpunk" },
            referenceImageUri = referenceImageUri?.takeIf { it.isNotBlank() },
            generationType = generationType.name,
            prompt = prompt.trim(),
            negativePrompt = negativePrompt.trim(),
            modelId = modelId,
            creditCost = creditCost.coerceAtLeast(1),
            aspectRatio = aspectRatio,
            resolution = resolution,
            trending = trending,
            status = status.name,
            sortOrder = sortOrder,
            version = nextVersion,
            usageCount = prev?.usageCount ?: 0,
            createdAt = prev?.createdAt ?: now,
            updatedAt = now
        )
        if (StyleoApiClient.isConfigured()) {
            val api = StyleoApiClient.create(context)
                ?: return Result.failure(IllegalStateException("Backend API client unavailable."))
            val resp = api.adminSaveTemplate(entity.toAdminSaveDto())
            if (!resp.isSuccessful) {
                return Result.failure(IllegalStateException("Backend rejected template save (HTTP ${resp.code()})."))
            }
        }
        db.withTransaction {
            dao.upsertTemplate(entity)
            dao.insertTemplateVersion(
                TemplateVersionEntity(
                    id = "${id}_v$nextVersion",
                    templateId = id,
                    version = nextVersion,
                    prompt = entity.prompt,
                    negativePrompt = entity.negativePrompt,
                    modelId = entity.modelId,
                    creditCost = entity.creditCost,
                    aspectRatio = entity.aspectRatio,
                    resolution = entity.resolution,
                    savedAt = now,
                    savedBy = adminUid
                )
            )
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    id = newId("log"),
                    adminUid = adminUid,
                    action = if (prev == null) "CREATE_TEMPLATE" else "UPDATE_TEMPLATE",
                    targetCollection = "templates",
                    targetId = id,
                    previousValue = prev?.let { "v${it.version} ${it.status}" } ?: "none",
                    newValue = "v$nextVersion ${entity.status} (${entity.creditCost} cr)",
                    timestamp = now
                )
            )
        }
        return Result.success(entity.toDomain())
    }

    suspend fun syncPublishedTemplatesFromBackend(): Result<Int> {
        val api = StyleoApiClient.create(context) ?: return Result.success(0)
        return runCatching {
            val resp = api.getPublishedTemplates()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Failed to sync templates (HTTP ${resp.code()}).")
            }
            val remote = resp.body()?.templates.orEmpty()
            val now = System.currentTimeMillis()
            val remoteIds = remote.map { it.id }.toSet()
            db.withTransaction {
                remote.forEach { dto ->
                    val existing = dao.getTemplate(dto.id)
                    dao.upsertTemplate(dto.toEntity(existing = existing, now = now, forceStatus = TemplateStatus.PUBLISHED.name))
                }
                // Hide locally cached published templates that were unpublished/removed remotely
                dao.observePublishedTemplates().first().forEach { local ->
                    if (local.id !in remoteIds) {
                        dao.upsertTemplate(local.copy(status = TemplateStatus.UNPUBLISHED.name, updatedAt = now))
                    }
                }
            }
            remote.size
        }
    }

    suspend fun syncAllTemplatesForAdmin(): Result<Int> {
        val api = StyleoApiClient.create(context) ?: return Result.success(0)
        return runCatching {
            val resp = api.adminGetAllTemplates()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Admin template sync failed (HTTP ${resp.code()}).")
            }
            val remote = resp.body()?.templates.orEmpty()
            val now = System.currentTimeMillis()
            db.withTransaction {
                remote.forEach { dto ->
                    val existing = dao.getTemplate(dto.id)
                    dao.upsertTemplate(dto.toEntity(existing = existing, now = now))
                }
            }
            remote.size
        }
    }

    private fun TemplateEntity.toAdminSaveDto() = AdminTemplateSaveDto(
        id = id,
        name = name,
        description = description,
        category = category,
        previewImageUri = previewImageUri,
        referenceImageUri = referenceImageUri,
        generationType = generationType,
        prompt = prompt,
        negativePrompt = negativePrompt,
        modelId = modelId,
        creditCost = creditCost,
        aspectRatio = aspectRatio,
        resolution = resolution,
        trending = trending,
        status = status,
        sortOrder = sortOrder
    )

    private fun TemplateDto.toEntity(
        existing: TemplateEntity?,
        now: Long,
        forceStatus: String? = null
    ) = TemplateEntity(
        id = id,
        name = name,
        description = description,
        category = category,
        previewImageUri = previewImageUri,
        referenceImageUri = referenceImageUri,
        generationType = generationType,
        prompt = prompt.ifBlank { existing?.prompt.orEmpty() },
        negativePrompt = negativePrompt.ifBlank { existing?.negativePrompt.orEmpty() },
        modelId = modelId,
        creditCost = creditCost.coerceAtLeast(1),
        aspectRatio = aspectRatio,
        resolution = resolution,
        trending = trending,
        status = forceStatus ?: status,
        sortOrder = sortOrder,
        version = version,
        usageCount = usageCount,
        createdAt = existing?.createdAt ?: now,
        updatedAt = now
    )

    suspend fun adminSetTemplateStatus(adminUid: String, templateId: String, status: TemplateStatus) {
        val prev = dao.getTemplate(templateId) ?: return
        val updated = prev.copy(status = status.name, updatedAt = System.currentTimeMillis())
        if (StyleoApiClient.isConfigured()) {
            val api = StyleoApiClient.create(context) ?: return
            val resp = runCatching { api.adminSaveTemplate(updated.toAdminSaveDto()) }.getOrNull()
            if (resp?.isSuccessful != true) return
        }
        dao.upsertTemplate(updated)
        dao.insertAuditLog(
            AdminAuditLogEntity(
                newId("log"), adminUid, "TEMPLATE_STATUS", "templates", templateId,
                prev.status, status.name, updated.updatedAt
            )
        )
    }

    suspend fun adminToggleTemplateTrending(adminUid: String, templateId: String) {
        val prev = dao.getTemplate(templateId) ?: return
        val updated = prev.copy(trending = !prev.trending, updatedAt = System.currentTimeMillis())
        if (StyleoApiClient.isConfigured()) {
            val api = StyleoApiClient.create(context) ?: return
            val resp = runCatching { api.adminSaveTemplate(updated.toAdminSaveDto()) }.getOrNull()
            if (resp?.isSuccessful != true) return
        }
        dao.upsertTemplate(updated)
        dao.insertAuditLog(
            AdminAuditLogEntity(
                newId("log"), adminUid, "TEMPLATE_TRENDING", "templates", templateId,
                prev.trending.toString(), updated.trending.toString(), updated.updatedAt
            )
        )
    }

    suspend fun adminDeleteTemplate(adminUid: String, templateId: String) {
        val prev = dao.getTemplate(templateId) ?: return
        if (StyleoApiClient.isConfigured()) {
            val api = StyleoApiClient.create(context) ?: return
            val resp = runCatching { api.adminDeleteTemplate(templateId) }.getOrNull()
            if (resp?.isSuccessful != true) return
        }
        dao.deleteTemplate(templateId)
        dao.insertAuditLog(
            AdminAuditLogEntity(
                newId("log"), adminUid, "DELETE_TEMPLATE", "templates", templateId,
                prev.name, "DELETED", System.currentTimeMillis()
            )
        )
    }

    // ---- Admin Category Management System ----

    private fun slugifyCategory(name: String): String =
        name.trim().lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "category" }

    suspend fun syncCategoriesFromBackend(isAdmin: Boolean): Result<Int> {
        val api = StyleoApiClient.create(context) ?: return Result.success(0)
        return runCatching {
            val resp = if (isAdmin) api.adminGetAllCategories() else api.getActiveCategories()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Category sync failed (HTTP ${resp.code()}).")
            }
            val remote = resp.body()?.categories.orEmpty()
            val now = System.currentTimeMillis()
            db.withTransaction {
                remote.forEach { dto ->
                    val existing = dao.getCategory(dto.id)
                    dao.upsertCategory(
                        CategoryEntity(
                            id = dto.id,
                            name = dto.name,
                            slug = dto.slug,
                            description = dto.description,
                            sortOrder = dto.sortOrder,
                            active = dto.active,
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now
                        )
                    )
                }
            }
            remote.size
        }
    }

    suspend fun adminCreateCategory(
        adminUid: String,
        name: String,
        description: String,
        sortOrder: Int,
        active: Boolean
    ): Result<TemplateCategory> {
        val trimmed = name.trim()
        if (trimmed.length < 2 || trimmed.length > 40) {
            return Result.failure(IllegalArgumentException("Category name must be between 2 and 40 characters."))
        }
        val slug = slugifyCategory(trimmed)
        if (dao.getCategoryBySlug(slug) != null) {
            return Result.failure(IllegalArgumentException("A category named \"$trimmed\" already exists."))
        }
        val now = System.currentTimeMillis()
        var entity = CategoryEntity(
            id = "cat_${slug.replace('-', '_')}_${UUID.randomUUID().toString().take(4)}",
            name = trimmed,
            slug = slug,
            description = description.trim().take(200),
            sortOrder = sortOrder.coerceIn(0, 9999),
            active = active,
            createdAt = now,
            updatedAt = now
        )
        if (StyleoApiClient.isConfigured()) {
            val api = StyleoApiClient.create(context)
                ?: return Result.failure(IllegalStateException("Backend API client unavailable."))
            val resp = runCatching {
                api.adminCreateCategory(
                    AdminCategorySaveDto(entity.name, entity.description, entity.sortOrder, entity.active)
                )
            }.getOrElse { return Result.failure(it) }
            if (!resp.isSuccessful) {
                val raw = resp.errorBody()?.string().orEmpty()
                val msg = runCatching { JSONObject(raw).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "Backend rejected category creation (HTTP ${resp.code()})."
                return Result.failure(IllegalStateException(msg))
            }
            resp.body()?.category?.let { dto ->
                entity = entity.copy(id = dto.id, name = dto.name, slug = dto.slug)
            }
        }
        db.withTransaction {
            dao.upsertCategory(entity)
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, "CREATE_CATEGORY", "categories", entity.id,
                    "none", "${entity.name} (active=${entity.active})", now
                )
            )
        }
        return Result.success(entity.toDomain())
    }

    suspend fun adminUpdateCategory(
        adminUid: String,
        categoryId: String,
        name: String,
        description: String,
        sortOrder: Int,
        active: Boolean
    ): Result<TemplateCategory> {
        val prev = dao.getCategory(categoryId)
            ?: return Result.failure(IllegalStateException("Category not found."))
        val trimmed = name.trim()
        if (trimmed.length < 2 || trimmed.length > 40) {
            return Result.failure(IllegalArgumentException("Category name must be between 2 and 40 characters."))
        }
        val slug = slugifyCategory(trimmed)
        val duplicate = dao.getCategoryBySlug(slug)
        if (duplicate != null && duplicate.id != categoryId) {
            return Result.failure(IllegalArgumentException("Another category already uses the name \"$trimmed\"."))
        }
        val now = System.currentTimeMillis()
        val updated = prev.copy(
            name = trimmed,
            slug = slug,
            description = description.trim().take(200),
            sortOrder = sortOrder.coerceIn(0, 9999),
            active = active,
            updatedAt = now
        )
        if (StyleoApiClient.isConfigured()) {
            val api = StyleoApiClient.create(context)
                ?: return Result.failure(IllegalStateException("Backend API client unavailable."))
            val resp = runCatching {
                api.adminUpdateCategory(
                    categoryId,
                    AdminCategorySaveDto(updated.name, updated.description, updated.sortOrder, updated.active)
                )
            }.getOrElse { return Result.failure(it) }
            if (!resp.isSuccessful) {
                val raw = resp.errorBody()?.string().orEmpty()
                val msg = runCatching { JSONObject(raw).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "Backend rejected category update (HTTP ${resp.code()})."
                return Result.failure(IllegalStateException(msg))
            }
        }
        db.withTransaction {
            dao.upsertCategory(updated)
            if (!prev.name.equals(updated.name, ignoreCase = false)) {
                dao.renameTemplateCategory(prev.name, updated.name, now)
            }
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, "UPDATE_CATEGORY", "categories", categoryId,
                    "${prev.name} (active=${prev.active})", "${updated.name} (active=${updated.active})", now
                )
            )
        }
        val count = dao.countTemplatesInCategory(updated.name)
        return Result.success(updated.toDomain(count))
    }

    suspend fun adminDeleteCategory(
        adminUid: String,
        categoryId: String,
        reassignToCategoryId: String? = null
    ): Result<Unit> {
        val target = dao.getCategory(categoryId)
            ?: return Result.failure(IllegalStateException("Category not found."))
        val count = dao.countTemplatesInCategory(target.name)
        val reassignTarget = reassignToCategoryId?.takeIf { it.isNotBlank() }?.let { dao.getCategory(it) }

        if (count > 0 && reassignTarget == null) {
            return Result.failure(
                IllegalStateException("Cannot delete \"${target.name}\" because $count template(s) are assigned to it. Choose a category to reassign them first.")
            )
        }
        if (reassignTarget != null && reassignTarget.id == categoryId) {
            return Result.failure(IllegalArgumentException("Cannot reassign templates to the same category being deleted."))
        }
        if (StyleoApiClient.isConfigured()) {
            val api = StyleoApiClient.create(context)
                ?: return Result.failure(IllegalStateException("Backend API client unavailable."))
            val resp = runCatching {
                api.adminDeleteCategory(categoryId, reassignTarget?.id)
            }.getOrElse { return Result.failure(it) }
            if (!resp.isSuccessful) {
                val raw = resp.errorBody()?.string().orEmpty()
                val msg = runCatching { JSONObject(raw).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "Backend rejected category deletion (HTTP ${resp.code()})."
                return Result.failure(IllegalStateException(msg))
            }
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (count > 0 && reassignTarget != null) {
                dao.renameTemplateCategory(target.name, reassignTarget.name, now)
            }
            dao.deleteCategory(categoryId)
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, "DELETE_CATEGORY", "categories", categoryId,
                    "${target.name} ($count templates)",
                    if (reassignTarget != null) "DELETED -> reassigned to ${reassignTarget.name}" else "DELETED",
                    now
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun adminMoveTemplateToCategory(
        adminUid: String,
        templateId: String,
        targetCategoryId: String
    ): Result<Unit> {
        val tpl = dao.getTemplate(templateId)
            ?: return Result.failure(IllegalStateException("Template not found."))
        val targetCat = dao.getCategory(targetCategoryId)
            ?: return Result.failure(IllegalStateException("Target category not found."))
        if (tpl.category.equals(targetCat.name, ignoreCase = false)) {
            return Result.success(Unit)
        }
        val updated = tpl.copy(category = targetCat.name, updatedAt = System.currentTimeMillis())
        if (StyleoApiClient.isConfigured()) {
            val api = StyleoApiClient.create(context)
                ?: return Result.failure(IllegalStateException("Backend API client unavailable."))
            val resp = runCatching { api.adminSaveTemplate(updated.toAdminSaveDto()) }
                .getOrElse { return Result.failure(it) }
            if (!resp.isSuccessful) {
                return Result.failure(IllegalStateException("Backend rejected template reassignment (HTTP ${resp.code()})."))
            }
        }
        db.withTransaction {
            dao.updateTemplateCategory(templateId, targetCat.name, updated.updatedAt)
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, "MOVE_TEMPLATE_CATEGORY", "templates", templateId,
                    tpl.category, targetCat.name, updated.updatedAt
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun adminUpdateModel(adminUid: String, model: AiModelConfig) {
        val prev = dao.getModel(model.id) ?: return
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (model.defaultForT2i) {
                dao.observeAllModels().first().filter { it.id != model.id && it.defaultForT2i }.forEach {
                    dao.upsertModel(it.copy(defaultForT2i = false))
                }
            }
            if (model.defaultForI2i) {
                dao.observeAllModels().first().filter { it.id != model.id && it.defaultForI2i }.forEach {
                    dao.upsertModel(it.copy(defaultForI2i = false))
                }
            }
            dao.upsertModel(
                prev.copy(
                    enabled = model.enabled,
                    defaultForT2i = model.defaultForT2i,
                    defaultForI2i = model.defaultForI2i,
                    creditCost = model.creditCost.coerceAtLeast(1),
                    estimatedCostPerGenInr = model.estimatedCostPerGenInr.coerceAtLeast(0.1),
                    tier = model.tier,
                    fallbackModelId = model.fallbackModelId
                )
            )
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, "UPDATE_MODEL", "ai_models", model.id,
                    "enabled=${prev.enabled},cost=${prev.creditCost}",
                    "enabled=${model.enabled},cost=${model.creditCost}",
                    now
                )
            )
        }
    }

    suspend fun adminAdjustUserCredits(adminUid: String, userId: String, delta: Int, reason: String): Result<Unit> {
        if (delta == 0) return Result.failure(IllegalArgumentException("Credit delta cannot be zero."))
        val now = System.currentTimeMillis()
        return try {
            db.withTransaction {
                val wallet = dao.getWallet(userId) ?: WalletEntity(userId, 0, 0, 0, 0, now)
                val prevAvail = wallet.paidCredits + wallet.bonusCredits + wallet.trialCredits
                val updatedBonus = (wallet.bonusCredits + delta).coerceAtLeast(0)
                val updatedWallet = wallet.copy(bonusCredits = updatedBonus, updatedAt = now)
                val newAvail = updatedWallet.paidCredits + updatedWallet.bonusCredits + updatedWallet.trialCredits
                dao.upsertWallet(updatedWallet)
                dao.insertTransaction(
                    CreditTransactionEntity(
                        id = newId("tx"),
                        userId = userId,
                        type = CreditTxType.ADMIN_ADJUST.name,
                        amount = newAvail - prevAvail,
                        previousBalance = prevAvail,
                        newBalance = newAvail,
                        referenceId = adminUid,
                        note = reason.ifBlank { "Admin adjustment" },
                        status = "COMPLETED",
                        timestamp = now
                    )
                )
                dao.insertAuditLog(
                    AdminAuditLogEntity(
                        newId("log"), adminUid, "ADJUST_CREDITS", "user_wallets", userId,
                        prevAvail.toString(), newAvail.toString(), now
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminRefundPayment(adminUid: String, paymentId: String, reason: String): Result<Unit> {
        if (!BuildConfig.ENABLE_SANDBOX_MODE) {
            val api = StyleoApiClient.create(context)
                ?: return Result.failure(IllegalStateException("Live refunds require the production backend (STYLEO_API_BASE_URL)."))
            val resp = api.adminRefundPayment(paymentId, com.styleoai.app.data.remote.AdminRefundRequestDto(reason))
            return if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(IllegalStateException("Refund rejected: HTTP ${resp.code()}"))
        }
        val pay = dao.getPayment(paymentId) ?: return Result.failure(IllegalStateException("Payment not found."))
        if (pay.status == PaymentStatus.REFUNDED.name) {
            return Result.failure(IllegalStateException("Payment already refunded."))
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.upsertPayment(pay.copy(status = PaymentStatus.REFUNDED.name))
            dao.upsertRefund(
                RefundEntity(
                    id = newId("ref"),
                    paymentId = paymentId,
                    userId = pay.userId,
                    amountInr = pay.amountInr,
                    reason = reason.ifBlank { "Admin refund" },
                    status = "PROCESSED_SANDBOX",
                    processedBy = adminUid,
                    timestamp = now
                )
            )
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, "REFUND_PAYMENT", "payments", paymentId,
                    pay.status, "REFUNDED (₹${pay.amountInr})", now
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun adminRefundFailedJob(adminUid: String, jobId: String): Result<Unit> {
        val job = dao.getJob(jobId) ?: return Result.failure(IllegalStateException("Job not found."))
        val now = System.currentTimeMillis()
        db.withTransaction {
            val wallet = dao.getWallet(job.userId) ?: return@withTransaction
            val prev = wallet.paidCredits + wallet.bonusCredits + wallet.trialCredits
            dao.upsertWallet(
                wallet.copy(
                    bonusCredits = wallet.bonusCredits + job.creditCost,
                    updatedAt = now
                )
            )
            dao.insertTransaction(
                CreditTransactionEntity(
                    id = newId("tx"),
                    userId = job.userId,
                    type = CreditTxType.REFUND.name,
                    amount = job.creditCost,
                    previousBalance = prev,
                    newBalance = prev + job.creditCost,
                    referenceId = job.id,
                    note = "Manual refund for job ${job.id.takeLast(6)}",
                    status = "COMPLETED",
                    timestamp = now
                )
            )
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, "REFUND_JOB_CREDITS", "generation_jobs", job.id,
                    job.status, "Refunded ${job.creditCost} cr", now
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun adminSetUserBlocked(adminUid: String, targetUid: String, blocked: Boolean): Result<Unit> {
        if (adminUid == targetUid) {
            return Result.failure(IllegalArgumentException("You cannot block your own admin account."))
        }
        val user = dao.getUser(targetUid) ?: return Result.failure(IllegalStateException("User not found."))
        val now = System.currentTimeMillis()
        val updated = user.copy(active = !blocked, lastActiveAt = user.lastActiveAt)
        db.withTransaction {
            dao.upsertUser(updated)
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, if (blocked) "BLOCK_USER" else "UNBLOCK_USER",
                    "users", targetUid,
                    "active=${user.active}", "active=${updated.active}", now
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun adminRetryJob(adminUid: String, jobId: String): Result<Unit> {
        val job = dao.getJob(jobId) ?: return Result.failure(IllegalStateException("Job not found."))
        if (job.status != JobStatus.FAILED.name && job.status != JobStatus.CANCELLED.name) {
            return Result.failure(IllegalStateException("Only failed or cancelled jobs can be retried."))
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.upsertJob(job.copy(status = JobStatus.QUEUED.name, errorMessage = null, completedAt = null))
            dao.insertAuditLog(
                AdminAuditLogEntity(
                    newId("log"), adminUid, "RETRY_JOB", "generation_jobs", jobId,
                    job.status, JobStatus.QUEUED.name, now
                )
            )
        }
        processQueuedJob(jobId)
        return Result.success(Unit)
    }

    suspend fun adminSavePlan(adminUid: String, plan: SubscriptionPlan) {
        val now = System.currentTimeMillis()
        dao.upsertPlan(
            SubscriptionPlanEntity(
                plan.id, plan.name, plan.priceInr, plan.billingFrequency,
                plan.trialDurationDays, plan.trialCredits, plan.monthlyCredits,
                plan.authAmountInr, plan.autoPayEnabled, plan.available, plan.features
            )
        )
        dao.insertAuditLog(
            AdminAuditLogEntity(
                newId("log"), adminUid, "UPDATE_PLAN", "subscription_plans", plan.id,
                "config", "₹${plan.priceInr}/${plan.billingFrequency}, trial=${plan.trialDurationDays}d", now
            )
        )
    }

    suspend fun adminSaveSettings(adminUid: String, settings: AppSettings) {
        val now = System.currentTimeMillis()
        dao.upsertSettings(
            AppSettingsEntity(
                id = "global",
                maintenanceMode = settings.maintenanceMode,
                allowUserModelSelection = settings.allowUserModelSelection,
                freeTrialEnabled = settings.freeTrialEnabled,
                defaultTrialPlanId = settings.defaultTrialPlanId,
                rateLimitPerMinute = settings.rateLimitPerMinute,
                announcementBanner = settings.announcementBanner,
                supportEmail = settings.supportEmail,
                minimumAppVersion = settings.minimumAppVersion
            )
        )
        dao.insertAuditLog(
            AdminAuditLogEntity(
                newId("log"), adminUid, "UPDATE_SETTINGS", "app_settings", "global",
                "settings", "maintenance=${settings.maintenanceMode},trial=${settings.freeTrialEnabled}", now
            )
        )
    }

    suspend fun adminBroadcastNotification(adminUid: String, title: String, body: String) {
        val now = System.currentTimeMillis()
        dao.upsertNotification(
            NotificationEntity(newId("notif"), null, title.trim(), body.trim(), "ANNOUNCEMENT", false, now)
        )
        dao.insertAuditLog(
            AdminAuditLogEntity(
                newId("log"), adminUid, "BROADCAST_NOTIFICATION", "notifications", "all",
                "none", title.trim(), now
            )
        )
    }

    // ---- Analytics Aggregation from Real DB Records ----

    fun computeAnalytics(
        range: DateRangeFilter,
        users: List<UserProfile>,
        wallets: List<WalletSummary>,
        jobs: List<GenerationJob>,
        subs: List<UserSubscription>,
        payments: List<PaymentRecord>,
        refunds: List<RefundRecord>,
        txs: List<CreditTransaction>,
        customDays: Int = 30
    ): AnalyticsSnapshot {
        val now = System.currentTimeMillis()
        val effectiveDays = when (range) {
            DateRangeFilter.CUSTOM -> customDays.coerceIn(1, 365)
            else -> range.days
        }
        val cutoff = effectiveDays?.let { now - it * 86_400_000L } ?: 0L

        val fUsers = users.filter { it.createdAt >= cutoff }
        val fJobs = jobs.filter { it.createdAt >= cutoff }
        val fPays = payments.filter { it.timestamp >= cutoff }
        val fRefs = refunds.filter { it.timestamp >= cutoff }
        val fTxs = txs.filter { it.timestamp >= cutoff }

        val successJobs = fJobs.filter { it.status == JobStatus.COMPLETED }
        val failedJobs = fJobs.filter { it.status == JobStatus.FAILED }
        val pendingJobs = fJobs.filter { it.status == JobStatus.QUEUED || it.status == JobStatus.PROCESSING }

        val successPays = fPays.filter { it.status == PaymentStatus.SUCCESS || it.status == PaymentStatus.REFUNDED }
        val grossRev = successPays.sumOf { it.amountInr }
        val refundTotal = fRefs.sumOf { it.amountInr }
        val feesTotal = successPays.sumOf { it.feeInr }
        val netRev = (grossRev - refundTotal - feesTotal).coerceAtLeast(0.0)

        val totalAiCost = fJobs.sumOf { it.estimatedApiCostInr }
        val failedCost = failedJobs.sumOf { it.estimatedApiCostInr }

        val trialSubs = subs.count { it.status == SubscriptionStatus.TRIALING }
        val activeSubs = subs.count { it.status == SubscriptionStatus.ACTIVE }
        val convertedTotal = activeSubs + trialSubs
        val convRate = if (convertedTotal > 0) (activeSubs.toDouble() / convertedTotal.toDouble()) * 100.0 else 0.0

        val dayFmt = SimpleDateFormat("MMM d", Locale.US)
        val bucketCount = when (range) {
            DateRangeFilter.TODAY, DateRangeFilter.YESTERDAY -> 1
            DateRangeFilter.LAST_7 -> 7
            else -> 6
        }
        val bucketSpanMs = when (range) {
            DateRangeFilter.TODAY, DateRangeFilter.YESTERDAY -> 86_400_000L
            DateRangeFilter.LAST_7 -> 86_400_000L
            DateRangeFilter.LAST_30 -> 5 * 86_400_000L
            else -> 14 * 86_400_000L
        }
        val trends = (bucketCount - 1 downTo 0).map { i ->
            val end = now - i * bucketSpanMs
            val start = end - bucketSpanMs
            DailyTrendPoint(
                label = dayFmt.format(Date(end)),
                generations = fJobs.count { it.createdAt in start..end },
                revenueInr = successPays.filter { it.timestamp in start..end }.sumOf { it.amountInr },
                aiCostInr = fJobs.filter { it.createdAt in start..end }.sumOf { it.estimatedApiCostInr },
                newUsers = fUsers.count { it.createdAt in start..end }
            )
        }

        val tplUsage = fJobs.groupingBy { it.templateName }.eachCount().toList().sortedByDescending { it.second }.take(6)
        val modelUsage = fJobs.groupBy { it.modelId }.map { (modelId, list) ->
            Triple(modelId, list.size, list.sumOf { it.estimatedApiCostInr })
        }.sortedByDescending { it.second }

        return AnalyticsSnapshot(
            totalUsers = users.size,
            newUsersInRange = fUsers.size,
            activeUsers = users.count { it.lastActiveAt >= now - 7 * 86_400_000L },
            trialUsers = trialSubs,
            paidSubscribers = activeSubs,
            autoPayAuthorizations = subs.count { it.mandateReference.isNotBlank() },
            upcomingRenewals = subs.count { it.nextBillingAt != null && it.status != SubscriptionStatus.CANCELLED },
            cancelledSubscriptions = subs.count { it.status == SubscriptionStatus.CANCELLED },
            expiredSubscriptions = subs.count { it.status == SubscriptionStatus.EXPIRED },
            trialToPaidRate = convRate,
            totalGenerations = fJobs.size,
            successfulGenerations = successJobs.size,
            failedGenerations = failedJobs.size,
            pendingJobs = pendingJobs.size,
            t2iCount = fJobs.count { it.generationType == GenerationType.TEXT_TO_IMAGE },
            i2iCount = fJobs.count { it.generationType == GenerationType.IMAGE_TO_IMAGE },
            grossRevenueInr = grossRev,
            refundTotalInr = refundTotal,
            providerFeesInr = feesTotal,
            netRevenueInr = netRev,
            subscriptionRevenueInr = successPays.filter { it.kind != PaymentKind.CREDIT_PACKAGE }.sumOf { it.amountInr },
            packageRevenueInr = successPays.filter { it.kind == PaymentKind.CREDIT_PACKAGE }.sumOf { it.amountInr },
            successfulPayments = fPays.count { it.status == PaymentStatus.SUCCESS },
            failedPayments = fPays.count { it.status == PaymentStatus.FAILED },
            totalAiExpenseInr = totalAiCost,
            avgCostPerGenInr = if (fJobs.isNotEmpty()) totalAiCost / fJobs.size else 0.0,
            costPerSuccessInr = if (successJobs.isNotEmpty()) totalAiCost / successJobs.size else 0.0,
            failedGenCostInr = failedCost,
            estimatedGrossProfitInr = netRev - totalAiCost,
            totalCreditsIssued = fTxs.filter { it.amount > 0 }.sumOf { it.amount },
            totalCreditsUsed = fTxs.filter { it.type == CreditTxType.DEDUCT }.sumOf { kotlin.math.abs(it.amount) },
            remainingPaidCredits = wallets.sumOf { it.paidCredits },
            remainingBonusCredits = wallets.sumOf { it.bonusCredits },
            remainingTrialCredits = wallets.sumOf { it.trialCredits },
            templateUsage = tplUsage,
            modelUsage = modelUsage,
            dailyTrend = trends
        )
    }

    fun exportReportFile(snapshot: AnalyticsSnapshot, range: DateRangeFilter, format: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeRange = range.label.lowercase(Locale.US).replace(" ", "_")
        val ext = if (format.equals("XLSX", true)) "xls" else "csv"
        val file = File(dir, "styleoai_report_${safeRange}.$ext")

        if (ext == "xls") {
            // Excel-compatible SpreadsheetML XML workbook (opens cleanly in Excel / Sheets without heavy Apache POI dependency)
            val sb = StringBuilder()
            sb.appendLine("""<?xml version="1.0"?>""")
            sb.appendLine("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
            sb.appendLine("""<Worksheet ss:Name="StyleoAI Report"><Table>""")
            fun row(metric: String, value: String, note: String = "") {
                sb.appendLine("""<Row><Cell><Data ss:Type="String">$metric</Data></Cell><Cell><Data ss:Type="String">$value</Data></Cell><Cell><Data ss:Type="String">$note</Data></Cell></Row>""")
            }
            row("Metric", "Value", "Source Note")
            row("Date Range", range.label, "Local Database")
            row("Total Users", snapshot.totalUsers.toString(), "Actual")
            row("New Users", snapshot.newUsersInRange.toString(), "Actual")
            row("Total Generations", snapshot.totalGenerations.toString(), "Actual")
            row("Successful Generations", snapshot.successfulGenerations.toString(), "Actual")
            row("Failed Generations", snapshot.failedGenerations.toString(), "Actual")
            row("Gross Revenue (INR)", "%.2f".format(snapshot.grossRevenueInr), "Local Sandbox")
            row("Refunds (INR)", "%.2f".format(snapshot.refundTotalInr), "Local Sandbox")
            row("Net Revenue (INR)", "%.2f".format(snapshot.netRevenueInr), "Local Sandbox")
            row("AI Expense (INR)", "%.2f".format(snapshot.totalAiExpenseInr), "Estimated")
            row("Estimated Profit (INR)", "%.2f".format(snapshot.estimatedGrossProfitInr), "Estimated")
            row("Credits Issued", snapshot.totalCreditsIssued.toString(), "Ledger")
            row("Credits Used", snapshot.totalCreditsUsed.toString(), "Ledger")
            sb.appendLine("""</Table></Worksheet></Workbook>""")
            file.writeText(sb.toString())
        } else {
            val csv = buildString {
                appendLine("Metric,Value,Source")
                appendLine("Date Range,\"${range.label}\",Local DB")
                appendLine("Total Users,${snapshot.totalUsers},Actual")
                appendLine("New Users,${snapshot.newUsersInRange},Actual")
                appendLine("Active Users,${snapshot.activeUsers},Actual")
                appendLine("Trial Users,${snapshot.trialUsers},Actual")
                appendLine("Paid Subscribers,${snapshot.paidSubscribers},Actual")
                appendLine("Total Generations,${snapshot.totalGenerations},Actual")
                appendLine("Successful Generations,${snapshot.successfulGenerations},Actual")
                appendLine("Failed Generations,${snapshot.failedGenerations},Actual")
                appendLine("Gross Revenue INR,${"%.2f".format(snapshot.grossRevenueInr)},Sandbox")
                appendLine("Refunds INR,${"%.2f".format(snapshot.refundTotalInr)},Sandbox")
                appendLine("Net Revenue INR,${"%.2f".format(snapshot.netRevenueInr)},Sandbox")
                appendLine("AI API Expense INR,${"%.2f".format(snapshot.totalAiExpenseInr)},Estimated")
                appendLine("Estimated Profit INR,${"%.2f".format(snapshot.estimatedGrossProfitInr)},Estimated")
                appendLine("Total Credits Issued,${snapshot.totalCreditsIssued},Ledger")
                appendLine("Total Credits Used,${snapshot.totalCreditsUsed},Ledger")
            }
            file.writeText(csv)
        }
        return file
    }

    private fun newId(prefix: String) = "${prefix}_${UUID.randomUUID().toString().take(10)}"
}
