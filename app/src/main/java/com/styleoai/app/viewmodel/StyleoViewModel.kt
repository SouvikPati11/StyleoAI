package com.styleoai.app.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.styleoai.app.BuildConfig
import com.styleoai.app.data.local.SessionStore
import com.styleoai.app.data.local.StyleoDatabase
import com.styleoai.app.data.remote.AdminProvisionResult
import com.styleoai.app.data.remote.FirebaseBootstrap
import com.styleoai.app.data.remote.GoogleAuthManager
import com.styleoai.app.data.remote.GoogleSignInResult
import com.styleoai.app.data.remote.StyleoApiClient
import com.styleoai.app.data.repository.PreviewPlaceholderAiRepository
import com.styleoai.app.data.repository.ProductionAiRepository
import com.styleoai.app.data.repository.StyleoRepository
import com.styleoai.app.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

data class AuthFlowState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val infoMessage: String? = null
)

data class GeneratorDraft(
    val mode: GenerationType = GenerationType.IMAGE_TO_IMAGE,
    val selectedTemplateId: String? = null,
    val prompt: String = "",
    val userInstruction: String = "",
    val inputImageUri: String? = null,
    val aspectRatio: String = AspectRatioOption.PORTRAIT_3_4.code,
    val resolution: String = OutputResolution.UHD_2K.code,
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

    val activeCategories: StateFlow<List<TemplateCategory>> = repository.observeActiveCategories()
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

    private val _isCheckingAdminAccess = MutableStateFlow(false)
    val isCheckingAdminAccess: StateFlow<Boolean> = _isCheckingAdminAccess.asStateFlow()

    // Admin State
    val allUsers: StateFlow<List<UserProfile>> = repository.observeAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allWallets: StateFlow<List<WalletSummary>> = repository.observeAllWallets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allTemplates: StateFlow<List<StyleTemplate>> = repository.observeAllTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allCategories: StateFlow<List<TemplateCategory>> = repository.observeAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allJobs: StateFlow<List<GenerationJob>> = repository.observeAllJobs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Razorpay Test Mode Checkout State
    private val _activeTestOrder = MutableStateFlow<TestPaymentOrder?>(null)
    val activeTestOrder: StateFlow<TestPaymentOrder?> = _activeTestOrder.asStateFlow()
    private val _isProcessingTestPayment = MutableStateFlow(false)
    val isProcessingTestPayment: StateFlow<Boolean> = _isProcessingTestPayment.asStateFlow()
    private val _lastTestPaymentResult = MutableStateFlow<TestPaymentResult?>(null)
    val lastTestPaymentResult: StateFlow<TestPaymentResult?> = _lastTestPaymentResult.asStateFlow()

    // Admin Category Status State
    private val _categoryBusy = MutableStateFlow(false)
    val categoryBusy: StateFlow<Boolean> = _categoryBusy.asStateFlow()
    private val _categoryError = MutableStateFlow<String?>(null)
    val categoryError: StateFlow<String?> = _categoryError.asStateFlow()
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

    init {
        viewModelScope.launch {
            repository.initialize()
            val fbUser = FirebaseBootstrap.authOrNull(getApplication())?.currentUser
            if (fbUser != null) {
                repository.syncAuthenticatedFirebaseSession().onSuccess { profile ->
                    if (profile.role == UserRole.ADMIN) {
                        repository.syncAllTemplatesForAdmin()
                        repository.syncCategoriesFromBackend(isAdmin = true)
                    } else {
                        repository.syncPublishedTemplatesFromBackend()
                        repository.syncCategoriesFromBackend(isAdmin = false)
                    }
                }
                FirebaseBootstrap.fetchAndSyncFcmToken(getApplication())
            }
            _isBootstrapping.value = false
        }
    }

    fun clearToast() { _toastMessage.value = null }
    private fun showToast(msg: String) { _toastMessage.value = msg }

    // ---- Google Sign-In Actions ----
    fun clearAuthError() {
        _authState.update { it.copy(error = null, infoMessage = null) }
    }

    fun continueWithGoogle(context: Context) {
        if (_authState.value.isLoading) return
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null, infoMessage = null) }
            try {
                when (val result = GoogleAuthManager.signInWithGoogle(context)) {
                    is GoogleSignInResult.Success -> {
                        repository.syncAuthenticatedFirebaseSession().fold(
                            onSuccess = { profile ->
                                _trialPopupDismissedThisSession.value = false
                                _authState.value = AuthFlowState()
                                launch {
                                    if (profile.role == UserRole.ADMIN) {
                                        repository.syncAllTemplatesForAdmin()
                                        repository.syncCategoriesFromBackend(isAdmin = true)
                                    } else {
                                        repository.syncPublishedTemplatesFromBackend()
                                        repository.syncCategoriesFromBackend(isAdmin = false)
                                    }
                                    FirebaseBootstrap.fetchAndSyncFcmToken(getApplication())
                                }
                            },
                            onFailure = { e ->
                                _authState.update {
                                    it.copy(
                                        isLoading = false,
                                        error = e.message ?: "Account synchronization failed. Please try again."
                                    )
                                }
                            }
                        )
                    }
                    is GoogleSignInResult.Cancelled -> {
                        _authState.update {
                            it.copy(
                                isLoading = false,
                                error = null,
                                infoMessage = "Sign-in cancelled. Tap Continue with Google to try again."
                            )
                        }
                    }
                    is GoogleSignInResult.Error -> {
                        _authState.update {
                            it.copy(
                                isLoading = false,
                                error = result.message,
                                infoMessage = null
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _authState.update {
                    it.copy(
                        isLoading = false,
                        error = e.localizedMessage ?: "Google Sign-In failed. Please try again."
                    )
                }
            }
        }
    }

    fun verifyAdminAccess() {
        if (_isCheckingAdminAccess.value) return
        viewModelScope.launch {
            _isCheckingAdminAccess.value = true
            try {
                when (val result = repository.triggerInitialAdminProvisionAndSync()) {
                    is AdminProvisionResult.Granted -> {
                        repository.syncAllTemplatesForAdmin()
                        showToast("Admin access verified via server custom claim.")
                    }
                    is AdminProvisionResult.NotAuthorized -> {
                        showToast("This account is not authorized for initial admin provisioning.")
                    }
                    is AdminProvisionResult.AlreadyClaimedByOther -> {
                        showToast("Initial admin provisioning was already completed for another account.")
                    }
                    is AdminProvisionResult.Unavailable -> {
                        showToast("Admin provisioning service is currently unavailable (${result.code}).")
                    }
                    is AdminProvisionResult.Error -> {
                        showToast(result.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isCheckingAdminAccess.value = false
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

    fun startTestCreditCheckout(packageId: String) {
        val uid = activeUid.value ?: return
        if (_isProcessingTestPayment.value) return
        viewModelScope.launch {
            _isProcessingTestPayment.value = true
            _lastTestPaymentResult.value = null
            repository.createTestCreditOrder(uid, packageId)
                .onSuccess { order -> _activeTestOrder.value = order }
                .onFailure { showToast(it.message ?: "Unable to start Test Mode checkout.") }
            _isProcessingTestPayment.value = false
        }
    }

    fun resolveTestCreditCheckout(outcome: TestPaymentOutcome) {
        val uid = activeUid.value ?: return
        val order = _activeTestOrder.value ?: return
        if (_isProcessingTestPayment.value) return
        viewModelScope.launch {
            _isProcessingTestPayment.value = true
            repository.completeTestCreditOrder(uid, order, outcome)
                .onSuccess { result ->
                    _activeTestOrder.value = null
                    _lastTestPaymentResult.value = result
                    showToast(result.statusMessage)
                }
                .onFailure { e ->
                    showToast(e.message ?: "Test payment verification failed.")
                }
            _isProcessingTestPayment.value = false
        }
    }

    fun dismissTestPaymentDialog() {
        if (!_isProcessingTestPayment.value) {
            _activeTestOrder.value = null
        }
    }

    fun clearLastTestPaymentResult() {
        _lastTestPaymentResult.value = null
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
    fun refreshTemplates() {
        viewModelScope.launch {
            if (currentUser.value?.role == UserRole.ADMIN) {
                repository.syncAllTemplatesForAdmin()
                repository.syncCategoriesFromBackend(isAdmin = true)
            } else {
                repository.syncPublishedTemplatesFromBackend()
                repository.syncCategoriesFromBackend(isAdmin = false)
            }
        }
    }

    fun openGeneratorWithTemplate(template: StyleTemplate) {
        // Template generation uses Photo Upload only (Prompt Only & Optional Refinement removed)
        _generatorDraft.value = GeneratorDraft(
            mode = GenerationType.IMAGE_TO_IMAGE,
            selectedTemplateId = template.id,
            prompt = "",
            userInstruction = "",
            inputImageUri = null,
            aspectRatio = template.aspectRatio.ifBlank { AspectRatioOption.PORTRAIT_3_4.code },
            resolution = template.resolution.ifBlank { OutputResolution.UHD_2K.code },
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

    fun clearCategoryError() { _categoryError.value = null }

    fun adminCreateCategory(name: String, description: String, sortOrder: Int, active: Boolean, onDone: () -> Unit) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            _categoryBusy.value = true
            _categoryError.value = null
            repository.adminCreateCategory(adminUid, name, description, sortOrder, active)
                .onSuccess {
                    showToast("Category \"${it.name}\" created.")
                    onDone()
                }
                .onFailure {
                    _categoryError.value = it.message ?: "Failed to create category."
                }
            _categoryBusy.value = false
        }
    }

    fun adminUpdateCategory(categoryId: String, name: String, description: String, sortOrder: Int, active: Boolean, onDone: () -> Unit) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            _categoryBusy.value = true
            _categoryError.value = null
            repository.adminUpdateCategory(adminUid, categoryId, name, description, sortOrder, active)
                .onSuccess {
                    showToast("Category \"${it.name}\" updated.")
                    onDone()
                }
                .onFailure {
                    _categoryError.value = it.message ?: "Failed to update category."
                }
            _categoryBusy.value = false
        }
    }

    fun adminDeleteCategory(categoryId: String, reassignToCategoryId: String?, onDone: () -> Unit) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            _categoryBusy.value = true
            _categoryError.value = null
            repository.adminDeleteCategory(adminUid, categoryId, reassignToCategoryId)
                .onSuccess {
                    showToast("Category deleted safely.")
                    onDone()
                }
                .onFailure {
                    _categoryError.value = it.message ?: "Failed to delete category."
                }
            _categoryBusy.value = false
        }
    }

    fun adminMoveTemplateToCategory(templateId: String, targetCategoryId: String) {
        val adminUid = currentUser.value?.takeIf { it.role == UserRole.ADMIN }?.uid ?: return
        viewModelScope.launch {
            _categoryBusy.value = true
            _categoryError.value = null
            repository.adminMoveTemplateToCategory(adminUid, templateId, targetCategoryId)
                .onSuccess { showToast("Template moved to new category.") }
                .onFailure { _categoryError.value = it.message ?: "Failed to move template." }
            _categoryBusy.value = false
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
