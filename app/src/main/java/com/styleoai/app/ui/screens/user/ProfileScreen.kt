package com.styleoai.app.ui.screens.user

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.styleoai.app.model.AppSettings
import com.styleoai.app.model.AppThemeMode
import com.styleoai.app.model.UserProfile
import com.styleoai.app.model.WalletSummary
import com.styleoai.app.ui.components.GlassCard
import com.styleoai.app.ui.components.StatusBadge
import com.styleoai.app.ui.components.styleoTextFieldColors
import com.styleoai.app.ui.theme.*

@Composable
fun ProfileScreen(
    user: UserProfile,
    wallet: WalletSummary?,
    settings: AppSettings,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit,
    onOpenWallet: () -> Unit,
    onOpenSubscription: () -> Unit,
    onUpdateProfile: (displayName: String, notificationsEnabled: Boolean) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    isCheckingAdminAccess: Boolean = false,
    onCheckAdminAccess: (() -> Unit)? = null
) {
    val c = StyleoTheme.colors
    var editingName by remember { mutableStateOf(false) }
    var nameInput by remember(user.displayName) { mutableStateOf(user.displayName) }
    var notifEnabled by remember(user.notificationsEnabled) { mutableStateOf(user.notificationsEnabled) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = c.textPrimary,
            modifier = Modifier.fillMaxWidth()
        )

        // Centered Avatar + Name + Google Account Email
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(BrandGradient)
                        .border(3.dp, c.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!user.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = user.photoUrl,
                            contentDescription = "Google profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            user.displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
                IconButton(
                    onClick = { editingName = true },
                    modifier = Modifier.testTag("profile_edit_name_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(c.primary)
                            .border(2.dp, c.background, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit name", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
            Text(user.displayName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            Text(
                user.accountLabel,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = c.textSecondary
            )
            StatusBadge(user.role.name, c.primary, c.primaryContainer)
        }

        // Appearance (Theme Selector) + Account Group
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            SettingsRow(
                icon = when (themeMode) {
                    AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                    AppThemeMode.DARK -> Icons.Outlined.DarkMode
                    AppThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                },
                title = "Theme",
                subtitle = "${themeMode.label} theme active",
                trailingText = themeMode.label,
                tint = WarningAmber,
                onClick = { showThemeDialog = true },
                testTag = "settings_theme_row"
            )
            HorizontalDivider(color = c.border)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("Notifications", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                        Text("Job completion & renewal alerts", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
                Switch(
                    checked = notifEnabled,
                    onCheckedChange = {
                        notifEnabled = it
                        onUpdateProfile(user.displayName, it)
                    }
                )
            }
            HorizontalDivider(color = c.border)
            SettingsRow(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "My Credits",
                subtitle = "${wallet?.availableCredits ?: 0} available · View ledger & packs",
                onClick = onOpenWallet
            )
            HorizontalDivider(color = c.border)
            SettingsRow(
                icon = Icons.Outlined.WorkspacePremium,
                title = "Subscription & AutoPay",
                subtitle = "Manage plan, trial & payment history",
                onClick = onOpenSubscription
            )
            if (onCheckAdminAccess != null && user.role != com.styleoai.app.model.UserRole.ADMIN) {
                HorizontalDivider(color = c.border)
                SettingsRow(
                    icon = Icons.Outlined.AdminPanelSettings,
                    title = "Verify Admin Access",
                    subtitle = if (isCheckingAdminAccess) {
                        "Checking server-side provisioning…"
                    } else {
                        "Trigger initial admin check via Firebase"
                    },
                    trailingText = if (isCheckingAdminAccess) "Checking" else "Check",
                    onClick = { if (!isCheckingAdminAccess) onCheckAdminAccess() },
                    testTag = "verify_admin_access_row"
                )
            }
        }

        // Legal & Support
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            SettingsRow(
                icon = Icons.Outlined.PrivacyTip,
                title = "Privacy Policy",
                subtitle = "Data handling & Photo Picker privacy",
                onClick = {
                    infoDialog = "Privacy Policy" to "StyleoAI stores only the data required for photo generation, wallet accounting, and subscriptions. Media uploads use Android Photo Picker with zero broad storage permissions. You may delete your account and personal records anytime."
                }
            )
            HorizontalDivider(color = c.border)
            SettingsRow(
                icon = Icons.Outlined.Description,
                title = "Terms & Conditions",
                subtitle = "Acceptable use & billing terms",
                onClick = {
                    infoDialog = "Terms & Conditions" to "AI-generated photos must follow acceptable content standards. AutoPay trials disclose billing frequency, auth charges, and renewal dates before confirmation. Digital purchases on Google Play follow Play Billing requirements."
                }
            )
            HorizontalDivider(color = c.border)
            SettingsRow(
                icon = Icons.Outlined.SupportAgent,
                title = "Help & Support",
                subtitle = settings.supportEmail,
                onClick = {
                    infoDialog = "Help & Support" to "Contact StyleoAI Support at ${settings.supportEmail}. App version: ${settings.minimumAppVersion}."
                }
            )
            HorizontalDivider(color = c.border)
            SettingsRow(
                icon = Icons.Outlined.DeleteForever,
                title = "Delete Account",
                subtitle = "Permanently remove profile and local data",
                tint = c.error,
                onClick = { confirmDelete = true },
                testTag = "delete_account_button"
            )
        }

        // Soft Red Logout Button matching Ref 2
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("logout_button")
                .clickable(onClick = onLogout),
            shape = RoundedCornerShape(16.dp),
            color = c.errorContainer,
            border = BorderStroke(1.dp, c.error.copy(alpha = 0.35f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.Logout, contentDescription = null, tint = c.error, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Logout",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.error
                )
            }
        }
    }

    // 3-Option Theme Picker Dialog (persisted via DataStore)
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = c.cardElevated,
            title = { Text("Choose App Theme", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("First-time default is Light theme. Saved automatically on this device.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    AppThemeMode.entries.forEach { mode ->
                        val selected = themeMode == mode
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("theme_option_${mode.name}")
                                .clickable {
                                    onThemeChange(mode)
                                    showThemeDialog = false
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) c.primaryContainer else c.surfaceVariant,
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.primary else c.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(
                                        imageVector = when (mode) {
                                            AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                                            AppThemeMode.DARK -> Icons.Outlined.DarkMode
                                            AppThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                                        },
                                        contentDescription = null,
                                        tint = if (selected) c.primary else c.textSecondary
                                    )
                                    Text(
                                        text = when (mode) {
                                            AppThemeMode.LIGHT -> "Light Theme"
                                            AppThemeMode.DARK -> "Dark Theme"
                                            AppThemeMode.SYSTEM -> "System Default"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) c.onPrimaryContainer else c.textPrimary
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = c.primary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Done", color = c.primary, fontWeight = FontWeight.SemiBold) }
            }
        )
    }

    if (editingName) {
        AlertDialog(
            onDismissRequest = { editingName = false },
            containerColor = c.cardElevated,
            title = { Text("Update Display Name", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = styleoTextFieldColors()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateProfile(nameInput, notifEnabled)
                    editingName = false
                }) { Text("Save", color = c.primary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { editingName = false }) { Text("Cancel", color = c.textSecondary) }
            }
        )
    }

    infoDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { infoDialog = null },
            containerColor = c.cardElevated,
            title = { Text(title, color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = { infoDialog = null }) { Text("Close", color = c.primary, fontWeight = FontWeight.SemiBold) }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.cardElevated,
            title = { Text("Delete Account?", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This action permanently deletes your profile, wallet history, and creations.", color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDeleteAccount()
                }) { Text("Delete Forever", color = c.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = c.textSecondary) }
            }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingText: String? = null,
    tint: Color = Color.Unspecified,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val c = StyleoTheme.colors
    val resolvedTint = if (tint == Color.Unspecified) c.primary else tint
    val mod = if (testTag != null) Modifier.testTag(testTag) else Modifier
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = mod.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(resolvedTint.copy(alpha = if (c.isDark) 0.22f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = resolvedTint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (tint == c.error) c.error else c.textPrimary
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            if (trailingText != null) {
                Text(
                    trailingText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.primary,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = c.textTertiary)
        }
    }
}
