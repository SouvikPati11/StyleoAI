package com.styleoai.app.viewmodel

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.styleoai.app.BuildConfig
import com.styleoai.app.data.local.SessionStore
import com.styleoai.app.data.local.StyleoDatabase
import com.styleoai.app.data.remote.FirebaseBootstrap
import com.styleoai.app.data.remote.StyleoApiClient
import com.styleoai.app.data.repository.PreviewPlaceholderAiRepository
import com.styleoai.app.data.repository.ProductionAiRepository
import com.styleoai.app.data.repository.StyleoRepository
import com.styleoai.app.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.concurrent.TimeUnit

data class AuthFlowState(
    val countryCode: CountryCodeOption = SUPPORTED_COUNTRIES.first(),
    val phoneNumber: String = "",
    val otpSent: Boolean = false,
    val otpCode: String = "",
    val resendSeconds: Int = 0,
    val isLoading: Boolean = false,
    val error: String? = null,
    val infoMessage: String? = null
)

data class GeneratorDraft(
    val mode: GenerationType = GenerationType.TEXT_TO_IMAGE,
    val selectedTemplateId: String? = null,
    val prompt: String = "",
    val userInstruction: String = "",
    val inputImageUri: String? = null,
    val aspectRatio: String = AspectRatioOption.PORTRAIT_3_4.code,
    val resolution: String = OutputResolution.HD_1K.code,
    val selectedModelId: String? = null,
    val isSubmitting: Boolean = false,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class StyleoViewModel(application: Application) : AndroidViewModel(application) {
    val isProductionAiActive: Boolean = !BuildConfig.ENABLE_SANDBOX_MODE ||
        BuildConfig.IS_PRODUCTION_BUILD ||
        (FirebaseBootstrap.isConfigured(application) && StyleoApiClient.isConfigured())

    val repository = StyleoRepository(
        context = application,
        db = StyleoDatabase.getInstance(application),
        sessionStore = SessionStore(application),
        aiRepository = if (isProductionAiActive) {
            ProductionAiRepository(application)
        } else {
            PreviewPlaceholderAiRepository()
        }
    )

    private val _isBootstrapping = MutableStateFlow(true)
    val isBootstrapping: StateFlow<Boolean> = _isBootstrapping.asStateFlow()

    val activeUid: StateFlow<String?> = repository.activeUid
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val themeMode: StateFlow<AppThemeMode> = repository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.LIGHT)

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    val currentUser: StateFlow<UserProfile?> = activeUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(null) else repository.observeUser(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val wallet: StateFlow<WalletSummary?> = activeUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(null) else repository.observeWallet(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val userTransactions: StateFlow<List<CreditTransaction>> = activeUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(emptyList()) else repository.observeTransactions(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val publishedTemplates: StateFlow<List<StyleTemplate>> = repository.observePublishedTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteIds: StateFlow<Set<String>> = activeUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(emptySet()) else repository.observeFavoriteIds(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val userJobs: StateFlow<List<GenerationJob>> = activeUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(emptyList()) else repository.observeUserJobs(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userSubscription: StateFlow<UserSubscription?> = activeUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(null) else repository.observeUserSubscription(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val userPayments: StateFlow<List<PaymentRecord>> = activeUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(emptyList()) else repository.observeUserPayments(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userNotifications: StateFlow<List<AppNotification>> = activeUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(emptyList()) else repository.observeUserNotifications(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val plans: StateFlow<List<SubscriptionPlan>> = repository.observePlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val creditPackages: StateFlow<List<CreditPackage>> = repository.observePackages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val models: StateFlow<List<AiModelConfig>> = repository.observeModels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = repository.observeSettings()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            AppSettings(false, true, true, "plan_pro_monthly", 10, "", "support@styleoai.app", "1.0.0")
        )

    private val _trialPopupDismissedThisSession = MutableStateFlow(false)
    val shouldShowFreeTrialPopup: StateFlow<Boolean> = combine(
        currentUser,
        settings,
        userSubscription,
        _trialPopupDismissedThisSession,
        activeUid.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(true) else repository.isTrialDismissedFor(uid)
        }
    ) { user, appSettings, sub, dismissedSession, dismissedPersist ->
        user != null &&
            user.role == UserRole.USER &&
            user.trialEligible &&
            appSettings.freeTrialEnabled &&
            (sub == null || sub.status == SubscriptionStatus.NONE) &&
            !dismissedSession &&
            !dismissedPersist
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Auth UI State
    private val _authState = MutableStateFlow(AuthFlowState())
    val authState: StateFlow<AuthFlowState> = _authState.asStateFlow()

    // Generator draft
    private val _generatorDraft = MutableStateFlow(GeneratorDraft())
    val generatorDraft: StateFlow<GeneratorDraft> = _generatorDraft.asStateFlow()

    // Active result job ID
    private val _activeJobId = MutableStateFlow<String?>(null)
    val activeJob: StateFlow<GenerationJob?> = _activeJobId.flatMapLatest { id ->
        if (id.isNullOrBlank()) flowOf(null) else repository.observeJob(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Toast / feedback banner
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Admin State
    val allUsers: StateFlow<List<UserProfile>> = repository.observeAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allWallets: StateFlow<List<WalletSummary>> = repository.observeAllWallets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allTemplates: StateFlow<List<StyleTemplate>> = repository.observeAllTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allJobs: StateFlow<List<GenerationJob>> = repository.observeAllJobs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allSubscriptions: StateFlow<List<UserSubscription>> = repository.observeAllSubscriptions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allPayments: StateFlow<List<PaymentRecord>> = repository.observeAllPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allRefunds: StateFlow<List<RefundRecord>> = repository.observeAllRefunds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allTransactions: StateFlow<List<CreditTransaction>> = repository.observeAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val auditLogs: StateFlow<List<AdminAuditLog>> = repository.observeAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _reportRange = MutableStateFlow(DateRangeFilter.LAST_30)
    val reportRange: StateFlow<DateRangeFilter> = _reportRange.asStateFlow()

    private val _customRangeDays = MutableStateFlow(14)
    val customRangeDays: StateFlow<Int> = _customRangeDays.asStateFlow()

    val analytics: StateFlow<AnalyticsSnapshot> = combine(
        combine(_reportRange, _customRangeDays) { r, d -> r to d },
        allUsers, allWallets, allJobs,
        combine(allSubscriptions, allPayments, allRefunds, allTransactions) { s, p, r, t -> listOf(s, p, r, t) }
    ) { rangePair, users, wallets, jobs, bundle ->
        @Suppress("UNCHECKED_CAST")
        repository.computeAnalytics(
            range = rangePair.first,
            users = users,
            wallets = wallets,
            jobs = jobs,
            subs = bundle[0] as List<UserSubscription>,
            payments = bundle[1] as List<PaymentRecord>,
            refunds = bundle[2] as List<RefundRecord>,
            txs = bundle[3] as List<CreditTransaction>,
            customDays = rangePair.second
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        repository.computeAnalytics(DateRangeFilter.LAST_30, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    )

    private var storedVerificationId: String? = null
    private var storedResendToken: PhoneAuthProvider.ForceResendingToken? = null

    init {
        viewModelScope.launch {
            repository.initialize()
            val fbUser = FirebaseBootstrap.authOrNull(getApplication())?.currentUser
            if (fbUser != null && activeUid.value == null) {
                val phone = fbUser.phoneNumber.orEmpty()
                repository.syncAuthenticatedFirebaseSession("", phone)
                FirebaseBootstrap.fetchAndSyncFcmToken(getApplication())
            }
            _isBootstrapping.value = false
        }
    }

    fun clearToast() { _toastMessage.value = null }
    private fun showToast(msg: String) { _toastMessage.value = msg }

    // ---- Auth Actions ----
    fun updateCountryCode(option: CountryCodeOption) {
        _authState.update { it.copy(countryCode = option, error = null) }
    }

    fun updatePhoneNumber(value: String) {
        _authState.update { it.copy(phoneNumber = value.filter { ch -> ch.isDigit() }.take(15), error = null) }
    }

    fun updateOtpCode(value: String) {
        _authState.update { it.copy(otpCode = value.filter { ch -> ch.isDigit() }.take(6), error = null) }
    }

    fun sendOtp(activity: Activity? = null) {
        val state = _authState.value
        val cleanedPhone = state.phoneNumber.filter { it.isDigit() }
        if (cleanedPhone.length < 7) {
            _authState.update { it.copy(error = "Please enter a valid mobile number.") }
            return
        }
        val auth = FirebaseBootstrap.authOrNull(getApplication())
        if (auth == null) {
            _authState.update {
                it.copy(
                    isLoading = false,
                    error = "Firebase is not initialized. Verify app/google-services.json matches com.styleoai.app."
                )
            }
            return
        }
        if (activity == null) {
            _authState.update {
                it.copy(
                    isLoading = false,
                    error = "Activity context required for Firebase Phone Auth verification."
                )
            }
            return
        }

        val e164Phone = "${state.countryCode.dialCode}$cleanedPhone"
        _authState.update { it.copy(isLoading = true, error = null, infoMessage = null) }

        val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164Phone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(createPhoneAuthCallbacks(state.countryCode.dialCode, cleanedPhone))

        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    }

    fun changePhoneNumber() {
        storedVerificationId = null
        storedResendToken = null
        _authState.update { it.copy(otpSent = false, otpCode = "", error = null, infoMessage = null, resendSeconds = 0, isLoading = false) }
    }

    fun resendOtp(activity: Activity? = null) {
        val state = _authState.value
        if (state.resendSeconds > 0) return
        val auth = FirebaseBootstrap.authOrNull(getApplication())
        val cleanedPhone = state.phoneNumber.filter { it.isDigit() }
        if (auth == null || activity == null) {
            _authState.update { it.copy(error = "Unable to resend OTP without active Firebase session.") }
            return
        }
        val e164Phone = "${state.countryCode.dialCode}$cleanedPhone"
        _authState.update { it.copy(isLoading = true, error = null) }

        val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164Phone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(createPhoneAuthCallbacks(state.countryCode.dialCode, cleanedPhone))
        storedResendToken?.let { optionsBuilder.setForceResendingToken(it) }

        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    }

    private fun createPhoneAuthCallbacks(
        countryCode: String,
        cleanedPhone: String
    ): PhoneAuthProvider.OnVerificationStateChangedCallbacks {
        return object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                signInWithPhoneCredential(credential, countryCode, cleanedPhone)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                val raw = e.localizedMessage.orEmpty()
                val friendlyMessage = when {
                    e is FirebaseAuthInvalidCredentialsException ->
                        "Invalid phone number or app credentials (check SHA-1/SHA-256 registration in Firebase Console)."
                    e is FirebaseTooManyRequestsException ->
                        "SMS quota or rate limit exceeded for this device/project. Try again later."
                    raw.contains("recaptcha", ignoreCase = true) ||
                        raw.contains("play integrity", ignoreCase = true) ||
                        raw.contains("app identifier", ignoreCase = true) ->
                        "Phone verification requires Play Integrity API or SHA-1/SHA-256 fingerprints registered for com.styleoai.app in styleoai-dev."
                    else ->
                        raw.ifBlank { "Phone verification failed. Ensure Phone Auth is enabled in Firebase Console." }
                }
                _authState.update {
                    it.copy(isLoading = false, error = friendlyMessage)
                }
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                storedVerificationId = verificationId
                storedResendToken = token
                _authState.update {
                    it.copy(
                        isLoading = false,
                        otpSent = true,
                        resendSeconds = 60,
                        error = null,
                        infoMessage = "Verification code sent to ${it.countryCode.dialCode} $cleanedPhone."
                    )
                }
                startOtpCountdown()
            }
        }
    }

    private fun startOtpCountdown() {
        viewModelScope.launch {
            while (_authState.value.resendSeconds > 0 && _authState.value.otpSent) {
                delay(1000L)
                _authState.update { it.copy(resendSeconds = (it.resendSeconds - 1).coerceAtLeast(0)) }
            }
        }
    }

    fun verifyOtp() {
        val state = _authState.value
        if (state.otpCode.length != 6) {
            _authState.update { it.copy(error = "Enter the 6-digit OTP code.") }
            return
        }
        val verificationId = storedVerificationId
        if (verificationId.isNullOrBlank()) {
            _authState.update { it.copy(error = "Verification session expired. Please resend OTP.") }
            return
        }
        val credential = PhoneAuthProvider.getCredential(verificationId, state.otpCode)
        signInWithPhoneCredential(
            credential = credential,
            countryCode = state.countryCode.dialCode,
            cleanedPhone = state.phoneNumber.filter { it.isDigit() }
        )
    }

    private fun signInWithPhoneCredential(
        credential: PhoneAuthCredential,
        countryCode: String,
        cleanedPhone: String
    ) {
        val auth = FirebaseBootstrap.authOrNull(getApplication()) ?: return
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null) }
            try {
                auth.signInWithCredential(credential).await()
                val sessionResult = repository.syncAuthenticatedFirebaseSession(countryCode, cleanedPhone)
                sessionResult.fold(
                    onSuccess = {
                        storedVerificationId = null
                        storedResendToken = null
                        _trialPopupDismissedThisSession.value = false
                        _authState.value = AuthFlowState()
                        launch { FirebaseBootstrap.fetchAndSyncFcmToken(getApplication()) }
                    },
                    onFailure = { e ->
                        _authState.update { it.copy(isLoading = false, error = e.message ?: "Account sync failed.") }
                    }
                )
            } catch (e: Exception) {
                _authState.update {
                    it.copy(
                        isLoading = false,
                        error = e.localizedMessage ?: "Invalid OTP code. Please try again."
                    )
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _activeJobId.value = null
            _generatorDraft.value = GeneratorDraft()
            _trialPopupDismissedThisSession.value = false
            repository.logout()
        }
    }

    fun deleteCurrentAccount() {
        val uid = activeUid.value ?: return
        viewModelScope.launch {
            repository.deleteAccount(uid).onSuccess {
                showToast("Account and local data deleted.")
            }.onFailure {
                showToast(it.message ?: "Failed to delete account.")
            }
        }
    }

    // ---- User Actions ----
    fun dismissFreeTrialPopup() {
        val uid = activeUid.value
        _trialPopupDismissedThisSession.value = true
        if (uid != null) viewModelScope.launch { repository.dismissTrialPopup(uid) }
    }

    fun startFreeTrial(planId: String, mandateMethod: String) {
        val uid = activeUid.value ?: return
        viewModelScope.launch {
            repository.startFreeTrialWithAutoPay(uid, planId, mandateMethod)
                .onSuccess { showToast("Free trial activated! Trial credits added.") }
                .onFailure { showToast(it.message ?: "Could not activate trial.") }
        }
    }

    fun cancelSubscription() {
        val uid = activeUid.value ?: return
        viewModelScope.launch {
            repository.cancelSubscription(uid)
                .onSuccess { showToast("Subscription cancelled. No future charges scheduled.") }
                .onFailure { showToast(it.message ?: "Cancellation failed.") }
        }
    }

    fun buyCreditPackage(packageId: String) {
        val uid = activeUid.value ?: return
        viewModelScope.launch {
            repository.purchaseCreditPackage(uid, packageId)
                .onSuccess { showToast(if (BuildConfig.ENABLE_SANDBOX_MODE) "Credits added (debug sandbox checkout)." else "Credits added to your wallet.") }
                .onFailure { showToast(it.message ?: "Checkout failed.") }
        }
    }

    fun toggleFavorite(templateId: String) {
        val uid = activeUid.value ?: return
        val isFav = favoriteIds.value.contains(templateId)
        viewModelScope.launch { repository.toggleFavorite(uid, templateId, isFav) }
    }

    fun updateProfile(displayName: String, notificationsEnabled: Boolean) {
        val uid = activeUid.value ?: return
        viewModelScope.launch {
            repository.updateProfile(uid, displayName, notificationsEnabled)
                .onSuccess { showToast("Profile updated.") }
                .onFailure { showToast(it.message ?: "Update failed.") }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    // ---- Generator & Jobs ----
    fun openGeneratorWithTemplate(template: StyleTemplate) {
        val mode = if (template.generationType == GenerationType.IMAGE_TO_IMAGE) GenerationType.IMAGE_TO_IMAGE else GenerationType.TEXT_TO_IMAGE
        _generatorDraft.value = GeneratorDraft(
            mode = mode,
            selectedTemplateId = template.id,
            prompt = "",
            userInstruction = "",
            aspectRatio = template.aspectRatio,
            resolution = template.resolution,
            selectedModelId = template.modelId
        )
    }

    fun openGeneratorMode(mode: GenerationType) {
        _generatorDraft.update { it.copy(mode = mode, selectedTemplateId = null, error = null) }
    }

    fun updateDraft(transform: (GeneratorDraft) -> GeneratorDraft) {
        _generatorDraft.update { transform(it).copy(error = null) }
    }

    fun submitGeneration(onJobCreated: (String) -> Unit) {
        val uid = activeUid.value ?: return
        val draft = _generatorDraft.value
        viewModelScope.launch {
            _generatorDraft.update { it.copy(isSubmitting = true, error = null) }
            val result = repository.submitGenerationJob(
                uid = uid,
                generationType = draft.mode,
                templateId = draft.selectedTemplateId,
                userPrompt = draft.prompt,
                userInstruction = draft.userInstruction,
                inputImageUri = draft.inputImageUri,
                requestedModelId = draft.selectedModelId,
                aspectRatio = draft.aspectRatio,
                resolution = draft.resolution
            )
            result.fold(
                onSuccess = { jobId ->
                    _activeJobId.value = jobId
                    _generatorDraft.update { it.copy(isSubmitting = false) }
                    onJobCreated(jobId)
                    // Launch async worker
                    launch { repository.processQueuedJob(jobId) }
                },
                onFailure = { e ->
                    _generatorDraft.update { it.copy(isSubmitting = false, error = e.message ?: "Failed to start generation.") }
                }
            )
        }
    }

    fun openJobResult(jobId: String) {
        _activeJobId.value = jobId
    }

    fun deleteJob(jobId: String) {
        viewModelScope.launch {
            repository.deleteJob(jobId)
            showToast("Creation deleted.")
        }
    }

    // ---- Admin Actions ----
    fun setReportRange(range: DateRangeFilter) { _reportRange.value = range }

    fun setCustomRangeDays(days: Int) {
        _customRangeDays.value = days.coerceIn(1, 365)
        _reportRange.value = DateRangeFilter.CUSTOM
    }

    fun observeTemplateVersions(templateId: String): Flow<List<TemplateVersionRecord>> =
        repository.observeTemplateVersions(templateId)

    fun adminSaveTemplate(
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
        sortOrder: Int,
        onDone: () -> Unit
    ) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminSaveTemplate(
                adminUid, existingId, name, description, category, previewImageUri, referenceImageUri,
                generationType, prompt, negativePrompt, modelId, creditCost, aspectRatio, resolution,
                trending, status, sortOrder
            ).onSuccess {
                showToast("Template saved (${it.status.label} · v${it.version}).")
                onDone()
            }.onFailure {
                showToast(it.message ?: "Save failed.")
            }
        }
    }

    fun adminSetTemplateStatus(templateId: String, status: TemplateStatus) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminSetTemplateStatus(adminUid, templateId, status)
            showToast("Template marked ${status.label}.")
        }
    }

    fun adminToggleTrending(templateId: String) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch { repository.adminToggleTemplateTrending(adminUid, templateId) }
    }

    fun adminDeleteTemplate(templateId: String) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminDeleteTemplate(adminUid, templateId)
            showToast("Template deleted.")
        }
    }

    fun adminUpdateModel(model: AiModelConfig) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminUpdateModel(adminUid, model)
            showToast("${model.displayName} updated.")
        }
    }

    fun adminAdjustCredits(userId: String, delta: Int, reason: String) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminAdjustUserCredits(adminUid, userId, delta, reason)
                .onSuccess { showToast("Credits adjusted ($delta cr).") }
                .onFailure { showToast(it.message ?: "Adjustment failed.") }
        }
    }

    fun adminRefundPayment(paymentId: String, reason: String) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminRefundPayment(adminUid, paymentId, reason)
                .onSuccess { showToast(if (BuildConfig.ENABLE_SANDBOX_MODE) "Payment refunded (debug sandbox)." else "Refund processed via backend.") }
                .onFailure { showToast(it.message ?: "Refund failed.") }
        }
    }

    fun adminRefundJob(jobId: String) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminRefundFailedJob(adminUid, jobId)
                .onSuccess { showToast("Job credits refunded.") }
                .onFailure { showToast(it.message ?: "Refund failed.") }
        }
    }

    fun adminSetUserBlocked(targetUid: String, blocked: Boolean) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminSetUserBlocked(adminUid, targetUid, blocked)
                .onSuccess { showToast(if (blocked) "User blocked." else "User unblocked.") }
                .onFailure { showToast(it.message ?: "Action failed.") }
        }
    }

    fun adminRetryJob(jobId: String) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminRetryJob(adminUid, jobId)
                .onSuccess { showToast("Job re-queued and processed.") }
                .onFailure { showToast(it.message ?: "Retry failed.") }
        }
    }

    fun adminSavePlan(plan: SubscriptionPlan) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminSavePlan(adminUid, plan)
            showToast("${plan.name} updated.")
        }
    }

    fun adminSaveSettings(updated: AppSettings) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            repository.adminSaveSettings(adminUid, updated)
            showToast("App settings saved.")
        }
    }

    fun adminBroadcast(title: String, body: String) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        if (title.isBlank() || body.isBlank()) {
            showToast("Title and message are required.")
            return
        }
        viewModelScope.launch {
            repository.adminBroadcastNotification(adminUid, title, body)
            showToast("Announcement sent.")
        }
    }

    fun exportReport(format: String): File =
        repository.exportReportFile(analytics.value, _reportRange.value, format)
}
