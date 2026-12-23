package com.styleoai.app.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.AdminAuditLog
import com.styleoai.app.model.AppSettings
import com.styleoai.app.model.AppThemeMode
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@Composable
fun AdminSettingsScreen(
    settings: AppSettings,
    themeMode: AppThemeMode,
    isBackendConfigured: Boolean = false,
    onThemeChange: (AppThemeMode) -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onBroadcast: (title: String, body: String) -> Unit,
    onRefreshTemplates: () -> Unit = {},
    onOpenModels: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenReports: () -> Unit,
    onLogout: () -> Unit
) {
    val c = StyleoTheme.colors
    var banner by remember(settings) { mutableStateOf(settings.announcementBanner) }
    var maint by remember(settings) { mutableStateOf(settings.maintenanceMode) }
    var trial by remember(settings) { mutableStateOf(settings.freeTrialEnabled) }
    var allowModel by remember(settings) { mutableStateOf(settings.allowUserModelSelection) }
    var notifTitle by remember { mutableStateOf("") }
    var notifBody by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary
            )
        }

        // App Information Card matching Ref 1 Admin Settings
        item {
            GlassCard(
                backgroundColor = if (c.isDark) Color(0xFF1D1538) else c.primaryContainer.copy(alpha = 0.65f),
                borderColor = c.borderStrong
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(BrandGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Information", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                        Text(
                            "StyleoAI v${settings.minimumAppVersion} · " +
                                if (isBackendConfigured) "Cloud Backend Connected" else "Local DB Mode (Backend URL Unset)",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        Text("Support: ${settings.supportEmail}", style = MaterialTheme.typography.labelSmall, color = c.primary)
                    }
                }
            }
        }

        // Appearance Theme Picker (persisted via DataStore)
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance Theme", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            Surface(
                                onClick = { onThemeChange(mode) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) c.primary else c.surfaceVariant,
                                border = BorderStroke(1.dp, if (selected) c.primary else c.border),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        mode.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) Color.White else c.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Admin Settings Rows matching Ref 1
        item {
            GlassCard {
                AdminSettingLinkRow(Icons.Outlined.Memory, "AI Model Settings", "Adapters, defaults & pricing", onOpenModels)
                HorizontalDivider(color = c.border)
                AdminSettingLinkRow(
                    Icons.Outlined.Payments,
                    "Payment Settings",
                    if (isBackendConfigured) "Razorpay AutoPay & webhook ledger" else "Awaiting backend URL for live Razorpay",
                    onOpenPayments
                )
                HorizontalDivider(color = c.border)
                AdminSettingLinkRow(Icons.Outlined.Assessment, "Export Reports", "CSV & Excel workbook download", onOpenReports)
                HorizontalDivider(color = c.border)
                AdminSettingLinkRow(
                    Icons.Outlined.CloudSync,
                    "Sync Cloud Templates",
                    if (isBackendConfigured) "Pull latest templates from backend API" else "Backend URL not set · using local cache",
                    onRefreshTemplates
                )
            }
        }

        // Remote Feature Flags & Maintenance Mode
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Platform Feature Flags", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                    AdminToggleRow("Maintenance Mode", maint) { maint = it }
                    AdminToggleRow("Free Trial Popup Enabled", trial) { trial = it }
                    AdminToggleRow("Allow User Model Selection", allowModel) { allowModel = it }
                    OutlinedTextField(
                        value = banner,
                        onValueChange = { banner = it },
                        label = { Text("Global Announcement Banner") },
                        colors = styleoTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    GradientButton(
                        text = "Save Settings",
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    maintenanceMode = maint,
                                    freeTrialEnabled = trial,
                                    allowUserModelSelection = allowModel,
                                    announcementBanner = banner
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Broadcast Announcement
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Broadcast Notification", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                    OutlinedTextField(value = notifTitle, onValueChange = { notifTitle = it }, label = { Text("Title") }, colors = styleoTextFieldColors(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = notifBody, onValueChange = { notifBody = it }, label = { Text("Message") }, colors = styleoTextFieldColors(), modifier = Modifier.fillMaxWidth(), minLines = 2)
                    GradientButton(
                        text = "Send to All Users",
                        onClick = {
                            onBroadcast(notifTitle, notifBody)
                            notifTitle = ""
                            notifBody = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Logout button matching Ref 1
        item {
            GradientButton(
                text = "Logout",
                icon = Icons.Outlined.Logout,
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
                testTag = "admin_settings_logout_button"
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun AdminActivityLogsScreen(auditLogs: List<AdminAuditLog>) {
    val c = StyleoTheme.colors
    Column(modifier = Modifier.fillMaxSize().background(c.background).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(
            "Activity Logs",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = c.textPrimary
        )
        Text(
            "Immutable audit trail of every admin action",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary
        )
        Spacer(Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            if (auditLogs.isEmpty()) {
                item {
                    EmptyStatePanel(Icons.Outlined.History, "No audit events", "Every admin update is permanently recorded here.")
                }
            }
            items(auditLogs, key = { it.id }) { log ->
                GlassCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(log.action.replace("_", " "), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.primary)
                            StatusBadge(log.targetCollection, c.textSecondary, c.surfaceVariant)
                        }
                        Text("${log.previousValue} → ${log.newValue}", style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                        Text("${formatTimestamp(log.timestamp)} · Admin ${log.adminUid.takeLast(6)}", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = StyleoTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun AdminSettingLinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val c = StyleoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = c.textTertiary)
    }
}
