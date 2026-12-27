package com.styleoai.app.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.styleoai.app.BuildConfig
import com.styleoai.app.data.remote.StyleoApiClient
import com.styleoai.app.model.AppThemeMode
import com.styleoai.app.model.StyleTemplate
import com.styleoai.app.model.UserRole
import com.styleoai.app.ui.components.PulsingStudioLoader
import com.styleoai.app.ui.components.StyleoBrandLogoMark
import com.styleoai.app.ui.screens.admin.*
import com.styleoai.app.ui.screens.auth.LoginScreen
import com.styleoai.app.ui.screens.user.*
import com.styleoai.app.ui.theme.*
import com.styleoai.app.viewmodel.StyleoViewModel
import kotlinx.coroutines.launch

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val USER_TABS = listOf(
    NavTab("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavTab("Explore", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_explore"),
    NavTab("Create", Icons.Rounded.Add, Icons.Rounded.Add, "nav_create"),
    NavTab("Creations", Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_creations"),
    NavTab("Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
)

private val ADMIN_BOTTOM_SECTIONS = listOf(
    AdminSection.DASHBOARD,
    AdminSection.USERS,
    AdminSection.TEMPLATES,
    AdminSection.REPORTS,
    AdminSection.SETTINGS
)

private enum class UserOverlay { NONE, TEMPLATE_DETAIL, RESULT, WALLET, SUBSCRIPTION }

@Composable
fun StyleoNavApp(viewModel: StyleoViewModel) {
    val c = StyleoTheme.colors
    val isBootstrapping by viewModel.isBootstrapping.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Granted or gracefully ignored */ }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    Scaffold(
        containerColor = c.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = c.cardElevated,
                    contentColor = c.textPrimary
                )
            }
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isBootstrapping -> {
                    Box(modifier = Modifier.fillMaxSize().background(c.background), contentAlignment = Alignment.Center) {
                        PulsingStudioLoader("Preparing StyleoAI Studio…")
                    }
                }
                currentUser == null -> {
                    LoginScreen(
                        state = authState,
                        onContinueWithGoogle = { viewModel.continueWithGoogle(context) }
                    )
                }
                currentUser!!.role == UserRole.ADMIN -> {
                    AdminShell(viewModel = viewModel)
                }
                else -> {
                    UserShell(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun UserShell(viewModel: StyleoViewModel) {
    val c = StyleoTheme.colors
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val wallet by viewModel.wallet.collectAsStateWithLifecycle()
    val transactions by viewModel.userTransactions.collectAsStateWithLifecycle()
    val templates by viewModel.publishedTemplates.collectAsStateWithLifecycle()
    val activeCategories by viewModel.activeCategories.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val jobs by viewModel.userJobs.collectAsStateWithLifecycle()
    val subscription by viewModel.userSubscription.collectAsStateWithLifecycle()
    val payments by viewModel.userPayments.collectAsStateWithLifecycle()
    val notifications by viewModel.userNotifications.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val packages by viewModel.creditPackages.collectAsStateWithLifecycle()
    val activeTestOrder by viewModel.activeTestOrder.collectAsStateWithLifecycle()
    val isProcessingTestPayment by viewModel.isProcessingTestPayment.collectAsStateWithLifecycle()
    val lastTestPaymentResult by viewModel.lastTestPaymentResult.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val draft by viewModel.generatorDraft.collectAsStateWithLifecycle()
    val activeJob by viewModel.activeJob.collectAsStateWithLifecycle()
    val showTrialPopup by viewModel.shouldShowFreeTrialPopup.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isCheckingAdminAccess by viewModel.isCheckingAdminAccess.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = context as? Activity
    val tabBackStack = remember { mutableStateListOf(0) }
    val selectedTab = tabBackStack.lastOrNull() ?: 0
    var showExitDialog by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(UserOverlay.NONE) }
    var selectedTemplate by remember { mutableStateOf<StyleTemplate?>(null) }
    val activeUser = user ?: return

    fun navigateToTab(index: Int) {
        if (index == selectedTab) return
        if (index == 0) {
            tabBackStack.clear()
            tabBackStack.add(0)
        } else {
            tabBackStack.remove(index)
            tabBackStack.add(index)
        }
    }

    // Proper Back navigation: nested tabs return to immediately previous screen; Home shows Stay/Exit dialog
    BackHandler(enabled = overlay == UserOverlay.NONE && !showTrialPopup) {
        if (tabBackStack.size > 1) {
            tabBackStack.removeAt(tabBackStack.lastIndex)
        } else if (selectedTab != 0) {
            tabBackStack.clear()
            tabBackStack.add(0)
        } else {
            showExitDialog = true
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 0 || selectedTab == 1) {
            viewModel.refreshTemplates()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(c.background)) {
        val useRail = maxWidth >= 600.dp

        when (overlay) {
            UserOverlay.TEMPLATE_DETAIL -> {
                val liveTemplate = selectedTemplate?.let { sel ->
                    templates.firstOrNull { it.id == sel.id } ?: sel
                }
                if (liveTemplate == null) {
                    overlay = UserOverlay.NONE
                } else {
                    TemplateGenerationScreen(
                        template = liveTemplate,
                        draft = draft,
                        wallet = wallet,
                        models = models,
                        isFavorite = favorites.contains(liveTemplate.id),
                        isAdminTestMode = false,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onUpdateDraft = viewModel::updateDraft,
                        onGenerate = {
                            viewModel.submitGeneration {
                                overlay = UserOverlay.RESULT
                            }
                        },
                        onOpenWallet = { overlay = UserOverlay.WALLET },
                        onBack = { overlay = UserOverlay.NONE }
                    )
                }
            }
            UserOverlay.RESULT -> GenerationResultScreen(
                job = activeJob,
                onBack = { overlay = UserOverlay.NONE },
                onGenerateAgain = { job ->
                    val matchedTpl = job.templateId?.let { id -> templates.firstOrNull { it.id == id } }
                    if (matchedTpl != null) {
                        viewModel.openGeneratorWithTemplate(matchedTpl)
                        selectedTemplate = matchedTpl
                        overlay = UserOverlay.TEMPLATE_DETAIL
                    } else {
                        viewModel.openGeneratorMode(job.generationType)
                        viewModel.updateDraft { it.copy(prompt = job.prompt, selectedTemplateId = job.templateId) }
                        overlay = UserOverlay.NONE
                        navigateToTab(2)
                    }
                },
                onDelete = viewModel::deleteJob
            )
            UserOverlay.WALLET -> WalletScreen(
                wallet = wallet,
                packages = packages,
                transactions = transactions,
                activeTestOrder = activeTestOrder,
                isProcessingTestPayment = isProcessingTestPayment,
                lastTestPaymentResult = lastTestPaymentResult,
                onBuyPackage = viewModel::startTestCreditCheckout,
                onResolveTestPayment = viewModel::resolveTestCreditCheckout,
                onDismissTestOrder = viewModel::dismissTestPaymentDialog,
                onClearTestResult = viewModel::clearLastTestPaymentResult,
                onBack = { overlay = UserOverlay.NONE }
            )
            UserOverlay.SUBSCRIPTION -> SubscriptionScreen(
                subscription = subscription,
                plans = plans,
                payments = payments,
                onStartTrial = viewModel::startFreeTrial,
                onCancelSubscription = viewModel::cancelSubscription,
                onBack = { overlay = UserOverlay.NONE }
            )
            UserOverlay.NONE -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = c.navBarBg,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            Spacer(Modifier.height(12.dp))
                            StyleoBrandLogoMark(size = 36.dp)
                            Spacer(Modifier.height(16.dp))
                            USER_TABS.forEachIndexed { idx, tab ->
                                NavigationRailItem(
                                    selected = selectedTab == idx,
                                    onClick = { navigateToTab(idx) },
                                    icon = {
                                        Icon(
                                            if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = c.primary,
                                        selectedTextColor = c.primary,
                                        indicatorColor = c.primaryContainer,
                                        unselectedIconColor = c.textTertiary,
                                        unselectedTextColor = c.textTertiary
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Crossfade(targetState = selectedTab, label = "user_tabs") { tab ->
                            when (tab) {
                                0 -> HomeScreen(
                                    user = activeUser,
                                    wallet = wallet,
                                    subscription = subscription,
                                    templates = templates,
                                    favoriteIds = favorites,
                                    recentJobs = jobs,
                                    notifications = notifications,
                                    settings = settings,
                                    onOpenWallet = { overlay = UserOverlay.WALLET },
                                    onOpenSubscription = { overlay = UserOverlay.SUBSCRIPTION },
                                    onOpenExplore = { navigateToTab(1) },
                                    onOpenCreateMode = { mode ->
                                        viewModel.openGeneratorMode(mode)
                                        navigateToTab(2)
                                    },
                                    onOpenTemplate = { tpl ->
                                        viewModel.openGeneratorWithTemplate(tpl)
                                        selectedTemplate = tpl
                                        overlay = UserOverlay.TEMPLATE_DETAIL
                                    },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onOpenJob = { jobId ->
                                        viewModel.openJobResult(jobId)
                                        overlay = UserOverlay.RESULT
                                    },
                                    onOpenProfile = { navigateToTab(4) },
                                    onMarkNotificationRead = viewModel::markNotificationRead
                                )
                                1 -> ExploreScreen(
                                    templates = templates,
                                    managedCategories = activeCategories,
                                    favoriteIds = favorites,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onOpenTemplate = { tpl ->
                                        viewModel.openGeneratorWithTemplate(tpl)
                                        selectedTemplate = tpl
                                        overlay = UserOverlay.TEMPLATE_DETAIL
                                    }
                                )
                                2 -> CreateScreen(
                                    draft = draft,
                                    wallet = wallet,
                                    templates = templates,
                                    models = models,
                                    settings = settings,
                                    onUpdateDraft = viewModel::updateDraft,
                                    onSubmit = {
                                        viewModel.submitGeneration {
                                            overlay = UserOverlay.RESULT
                                        }
                                    },
                                    onOpenWallet = { overlay = UserOverlay.WALLET }
                                )
                                3 -> CreationsScreen(
                                    jobs = jobs,
                                    onOpenJob = { jobId ->
                                        viewModel.openJobResult(jobId)
                                        overlay = UserOverlay.RESULT
                                    },
                                    onDeleteJob = viewModel::deleteJob,
                                    onStartCreate = { navigateToTab(2) }
                                )
                                else -> ProfileScreen(
                                    user = activeUser,
                                    wallet = wallet,
                                    settings = settings,
                                    themeMode = themeMode,
                                    onThemeChange = viewModel::setThemeMode,
                                    onOpenWallet = { overlay = UserOverlay.WALLET },
                                    onOpenSubscription = { overlay = UserOverlay.SUBSCRIPTION },
                                    onUpdateProfile = viewModel::updateProfile,
                                    onLogout = viewModel::logout,
                                    onDeleteAccount = viewModel::deleteCurrentAccount,
                                    isCheckingAdminAccess = isCheckingAdminAccess,
                                    onCheckAdminAccess = viewModel::verifyAdminAccess
                                )
                            }
                        }

                        // Elevated Center-FAB Bottom Navigation Bar matching Ref 1 & Ref 2
                        if (!useRail) {
                            CenterFabBottomBar(
                                selectedIndex = selectedTab,
                                onSelect = { navigateToTab(it) },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTrialPopup && overlay == UserOverlay.NONE) {
        val trialPlan = plans.firstOrNull { it.id == settings.defaultTrialPlanId } ?: plans.firstOrNull()
        if (trialPlan != null) {
            FreeTrialPopupDialog(
                plan = trialPlan,
                onStartTrial = { method -> viewModel.startFreeTrial(trialPlan.id, method) },
                onNotNow = viewModel::dismissFreeTrialPopup
            )
        }
    }

    if (showExitDialog) {
        ExitConfirmationDialog(
            onStay = { showExitDialog = false },
            onExit = {
                showExitDialog = false
                activity?.finish()
            }
        )
    }
}

@Composable
private fun ExitConfirmationDialog(
    onStay: () -> Unit,
    onExit: () -> Unit
) {
    val c = StyleoTheme.colors
    AlertDialog(
        onDismissRequest = onStay,
        containerColor = c.cardElevated,
        title = {
            Text(
                text = "Exit StyleoAI?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary
            )
        },
        text = {
            Text(
                text = "Are you sure you want to close the app?",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary
            )
        },
        dismissButton = {
            TextButton(
                onClick = onStay,
                modifier = Modifier.heightIn(min = 48.dp).testTag("exit_dialog_stay_button")
            ) {
                Text("Stay", color = c.primary, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(
                onClick = onExit,
                colors = ButtonDefaults.buttonColors(containerColor = c.error),
                modifier = Modifier.heightIn(min = 48.dp).testTag("exit_dialog_exit_button")
            ) {
                Text("Exit", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun CenterFabBottomBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 18.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Bar surface
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = c.navBarBg,
            shadowElevation = if (c.isDark) 0.dp else 14.dp,
            border = BorderStroke(1.dp, c.border.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                UserNavItem(USER_TABS[0], selectedIndex == 0, Modifier.weight(1f)) { onSelect(0) }
                UserNavItem(USER_TABS[1], selectedIndex == 1, Modifier.weight(1f)) { onSelect(1) }
                Spacer(Modifier.width(68.dp))
                UserNavItem(USER_TABS[3], selectedIndex == 3, Modifier.weight(1f)) { onSelect(3) }
                UserNavItem(USER_TABS[4], selectedIndex == 4, Modifier.weight(1f)) { onSelect(4) }
            }
        }

        // Raised Center Gradient "+" FAB matching Ref 1 & Ref 2
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-18).dp)
                .size(62.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = BrandViolet.copy(alpha = 0.55f),
                    spotColor = BrandViolet.copy(alpha = 0.55f)
                )
                .clip(CircleShape)
                .background(BrandGradient)
                .border(4.dp, c.background, CircleShape)
                .testTag(USER_TABS[2].tag)
                .clickable { onSelect(2) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Create AI Photo",
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
private fun UserNavItem(
    tab: NavTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = StyleoTheme.colors
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .testTag(tab.tag)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
            tint = if (selected) c.primary else c.textTertiary,
            modifier = Modifier.size(23.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) c.primary else c.textTertiary,
            maxLines = 1
        )
    }
}

@Composable
private fun AdminShell(viewModel: StyleoViewModel) {
    val c = StyleoTheme.colors
    val adminUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val users by viewModel.allUsers.collectAsStateWithLifecycle()
    val wallets by viewModel.allWallets.collectAsStateWithLifecycle()
    val templates by viewModel.allTemplates.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val categoryBusy by viewModel.categoryBusy.collectAsStateWithLifecycle()
    val categoryError by viewModel.categoryError.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val jobs by viewModel.allJobs.collectAsStateWithLifecycle()
    val subscriptions by viewModel.allSubscriptions.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val payments by viewModel.allPayments.collectAsStateWithLifecycle()
    val refunds by viewModel.allRefunds.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val range by viewModel.reportRange.collectAsStateWithLifecycle()
    val customDays by viewModel.customRangeDays.collectAsStateWithLifecycle()
    val activeJob by viewModel.activeJob.collectAsStateWithLifecycle()
    val adminWallet by viewModel.wallet.collectAsStateWithLifecycle()
    val adminDraft by viewModel.generatorDraft.collectAsStateWithLifecycle()
    val adminFavorites by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = context as? Activity
    val sectionBackStack = remember { mutableStateListOf(AdminSection.DASHBOARD) }
    val selectedSection = sectionBackStack.lastOrNull() ?: AdminSection.DASHBOARD
    var showExitDialog by remember { mutableStateOf(false) }
    var testTemplate by remember { mutableStateOf<StyleTemplate?>(null) }
    var showTestResult by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val activeAdmin = adminUser ?: return
    val isBackendConfigured = remember { StyleoApiClient.isConfigured() }

    fun navigateToSection(section: AdminSection) {
        if (section == selectedSection) return
        if (section == AdminSection.DASHBOARD) {
            sectionBackStack.clear()
            sectionBackStack.add(AdminSection.DASHBOARD)
        } else {
            sectionBackStack.remove(section)
            sectionBackStack.add(section)
        }
    }

    BackHandler(enabled = !showTestResult && testTemplate == null) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            sectionBackStack.size > 1 -> sectionBackStack.removeAt(sectionBackStack.lastIndex)
            selectedSection != AdminSection.DASHBOARD -> {
                sectionBackStack.clear()
                sectionBackStack.add(AdminSection.DASHBOARD)
            }
            else -> showExitDialog = true
        }
    }

    if (showTestResult) {
        GenerationResultScreen(
            job = activeJob,
            onBack = { showTestResult = false },
            onGenerateAgain = { showTestResult = false },
            onDelete = viewModel::deleteJob
        )
        return
    }

    testTemplate?.let { tpl ->
        val liveTpl = templates.firstOrNull { it.id == tpl.id } ?: tpl
        TemplateGenerationScreen(
            template = liveTpl,
            draft = adminDraft,
            wallet = adminWallet,
            models = models,
            isFavorite = adminFavorites.contains(liveTpl.id),
            isAdminTestMode = true,
            onToggleFavorite = viewModel::toggleFavorite,
            onUpdateDraft = viewModel::updateDraft,
            onGenerate = {
                viewModel.submitGeneration {
                    testTemplate = null
                    showTestResult = true
                }
            },
            onOpenWallet = { /* Admin wallet managed via Users & Credits */ },
            onBack = { testTemplate = null }
        )
        return
    }

    if (showExitDialog) {
        ExitConfirmationDialog(
            onStay = { showExitDialog = false },
            onExit = {
                showExitDialog = false
                activity?.finish()
            }
        )
    }

    val contentBlock: @Composable () -> Unit = {
        Crossfade(targetState = selectedSection, label = "admin_sections") { section ->
            when (section) {
                AdminSection.DASHBOARD -> AdminDashboardScreen(
                    adminUser = activeAdmin,
                    analytics = analytics,
                    range = range,
                    customDays = customDays,
                    recentUsers = users.sortedByDescending { it.createdAt },
                    recentPayments = payments.sortedByDescending { it.timestamp },
                    recentLogs = auditLogs,
                    onSelectRange = viewModel::setReportRange,
                    onSetCustomDays = viewModel::setCustomRangeDays,
                    onNavigateSection = { navigateToSection(it) },
                    onLogout = viewModel::logout,
                    isBackendConfigured = isBackendConfigured
                )
                AdminSection.TEMPLATES -> AdminTemplatesScreen(
                    templates = templates,
                    categories = allCategories,
                    models = models,
                    observeVersions = viewModel::observeTemplateVersions,
                    onSaveTemplate = viewModel::adminSaveTemplate,
                    onSetStatus = viewModel::adminSetTemplateStatus,
                    onToggleTrending = viewModel::adminToggleTrending,
                    onDelete = viewModel::adminDeleteTemplate,
                    onTestGenerate = { tpl ->
                        viewModel.openGeneratorWithTemplate(tpl)
                        testTemplate = tpl
                    }
                )
                AdminSection.CATEGORIES -> AdminCategoriesScreen(
                    categories = allCategories,
                    templates = templates,
                    isBusy = categoryBusy,
                    errorMessage = categoryError,
                    onClearError = viewModel::clearCategoryError,
                    onCreateCategory = viewModel::adminCreateCategory,
                    onUpdateCategory = viewModel::adminUpdateCategory,
                    onDeleteCategory = viewModel::adminDeleteCategory,
                    onMoveTemplate = viewModel::adminMoveTemplateToCategory
                )
                AdminSection.MODELS -> AdminModelsScreen(
                    models = models,
                    onUpdateModel = viewModel::adminUpdateModel
                )
                AdminSection.REPORTS -> AdminReportsScreen(
                    analytics = analytics,
                    range = range,
                    customDays = customDays,
                    onSelectRange = viewModel::setReportRange,
                    onSetCustomDays = viewModel::setCustomRangeDays,
                    onExportReport = viewModel::exportReport
                )
                AdminSection.SETTINGS -> AdminSettingsScreen(
                    settings = settings,
                    themeMode = themeMode,
                    isBackendConfigured = isBackendConfigured,
                    onThemeChange = viewModel::setThemeMode,
                    onSaveSettings = viewModel::adminSaveSettings,
                    onBroadcast = viewModel::adminBroadcast,
                    onRefreshTemplates = viewModel::refreshTemplates,
                    onOpenModels = { navigateToSection(AdminSection.MODELS) },
                    onOpenPayments = { navigateToSection(AdminSection.PAYMENTS) },
                    onOpenReports = { navigateToSection(AdminSection.REPORTS) },
                    onLogout = viewModel::logout
                )
                AdminSection.ACTIVITY_LOGS -> AdminActivityLogsScreen(auditLogs = auditLogs)
                else -> AdminOperationsScreen(
                    section = section,
                    adminUid = activeAdmin.uid,
                    users = users,
                    wallets = wallets,
                    jobs = jobs,
                    subscriptions = subscriptions,
                    plans = plans,
                    payments = payments,
                    refunds = refunds,
                    onAdjustCredits = viewModel::adminAdjustCredits,
                    onSetUserBlocked = viewModel::adminSetUserBlocked,
                    onRetryJob = viewModel::adminRetryJob,
                    onRefundJob = viewModel::adminRefundJob,
                    onRefundPayment = viewModel::adminRefundPayment,
                    onSavePlan = viewModel::adminSavePlan
                )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(c.background)) {
        val useSidebar = maxWidth >= 600.dp

        if (useSidebar) {
            // Persistent Left Sidebar matching Reference Image 1 (Admin Templates/Console)
            Row(modifier = Modifier.fillMaxSize()) {
                AdminSidebar(
                    selected = selectedSection,
                    themeMode = themeMode,
                    onSelect = { navigateToSection(it) },
                    onToggleTheme = {
                        viewModel.setThemeMode(if (c.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                    },
                    onLogout = viewModel::logout,
                    modifier = Modifier.width(236.dp).fillMaxHeight()
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    contentBlock()
                }
            }
        } else {
            // Mobile: ModalNavigationDrawer listing ALL admin sections + top menu bar + quick bottom nav
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = c.sidebarBg,
                        modifier = Modifier.width(264.dp)
                    ) {
                        AdminSidebarContent(
                            selected = selectedSection,
                            themeMode = themeMode,
                            onSelect = {
                                navigateToSection(it)
                                scope.launch { drawerState.close() }
                            },
                            onToggleTheme = {
                                viewModel.setThemeMode(if (c.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                            },
                            onLogout = viewModel::logout
                        )
                    }
                }
            ) {
                Scaffold(
                    containerColor = c.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        Surface(
                            color = c.surface,
                            border = BorderStroke(1.dp, c.border.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("admin_drawer_button")
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Open Admin Menu", tint = c.textPrimary)
                                    }
                                    StyleoBrandLogoMark(size = 24.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        selectedSection.label,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.setThemeMode(if (c.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                                    },
                                    modifier = Modifier.testTag("admin_theme_toggle")
                                ) {
                                    Icon(
                                        if (c.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                        contentDescription = "Toggle theme",
                                        tint = c.primary
                                    )
                                }
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = c.navBarBg,
                            tonalElevation = 0.dp
                        ) {
                            ADMIN_BOTTOM_SECTIONS.forEach { sec ->
                                val selected = selectedSection == sec
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToSection(sec) },
                                    icon = { Icon(sec.icon, contentDescription = sec.label) },
                                    label = { Text(sec.shortLabel, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = c.primary,
                                        selectedTextColor = c.primary,
                                        indicatorColor = c.primaryContainer,
                                        unselectedIconColor = c.textTertiary,
                                        unselectedTextColor = c.textTertiary
                                    ),
                                    modifier = Modifier.testTag("admin_nav_${sec.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        contentBlock()
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSidebar(
    selected: AdminSection,
    themeMode: AppThemeMode,
    onSelect: (AdminSection) -> Unit,
    onToggleTheme: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    Surface(
        modifier = modifier,
        color = c.sidebarBg
    ) {
        AdminSidebarContent(selected, themeMode, onSelect, onToggleTheme, onLogout)
    }
}

@Composable
private fun AdminSidebarContent(
    selected: AdminSection,
    themeMode: AppThemeMode,
    onSelect: (AdminSection) -> Unit,
    onToggleTheme: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StyleoBrandLogoMark(size = 34.dp)
            Column {
                Text("StyleoAI", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Text("Admin Panel", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB5AFD4))
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 4.dp))

        AdminSection.entries.forEach { sec ->
            val isActive = selected == sec
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) BrandViolet else Color.Transparent)
                    .testTag("sidebar_${sec.name.lowercase()}")
                    .clickable { onSelect(sec) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = sec.icon,
                    contentDescription = sec.label,
                    tint = if (isActive) Color.White else Color(0xFFB5AFD4),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = sec.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isActive) Color.White else Color(0xFFDCD8F0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleTheme)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.Brightness6, contentDescription = "Switch Theme", tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
            Text("Theme: ${themeMode.label}", style = MaterialTheme.typography.labelLarge, color = Color(0xFFDCD8F0))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onLogout)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.Logout, contentDescription = "Logout", tint = Color(0xFFFCA5A5), modifier = Modifier.size(20.dp))
            Text("Logout", style = MaterialTheme.typography.labelLarge, color = Color(0xFFFCA5A5))
        }
    }
}
