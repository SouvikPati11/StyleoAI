package com.styleoai.app.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.*
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@Composable
fun AdminDashboardScreen(
    adminUser: UserProfile,
    analytics: AnalyticsSnapshot,
    range: DateRangeFilter,
    customDays: Int,
    recentUsers: List<UserProfile>,
    recentPayments: List<PaymentRecord>,
    recentLogs: List<AdminAuditLog>,
    onSelectRange: (DateRangeFilter) -> Unit,
    onSetCustomDays: (Int) -> Unit,
    onNavigateSection: (AdminSection) -> Unit,
    onLogout: () -> Unit,
    isBackendConfigured: Boolean = false
) {
    val c = StyleoTheme.colors
    var showCustomDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header matching Ref 1 (Light) & Ref 2 (Dark Admin Console)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(BrandGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.WorkspacePremium,
                            contentDescription = "Admin Console",
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            "Admin Console",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        Text(
                            "${adminUser.accountLabel} · " +
                                if (isBackendConfigured) "Cloud + Local Metrics" else "Local DB Metrics",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onLogout, modifier = Modifier.testTag("admin_logout_button")) {
                    Icon(Icons.Outlined.Logout, contentDescription = "Log out", tint = c.error)
                }
            }
        }

        // Date Range Filter Chips: Today | 7D | 30D | 90D | Custom
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        DateRangeFilter.TODAY,
                        DateRangeFilter.LAST_7,
                        DateRangeFilter.LAST_30,
                        DateRangeFilter.LAST_90,
                        DateRangeFilter.CUSTOM
                    )
                ) { opt ->
                    val selected = range == opt
                    val label = if (opt == DateRangeFilter.CUSTOM && selected) "Custom (${customDays}d)" else opt.label
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (opt == DateRangeFilter.CUSTOM) showCustomDialog = true
                            else onSelectRange(opt)
                        },
                        label = { Text(label, fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.primary,
                            selectedLabelColor = Color.White,
                            containerColor = c.card,
                            labelColor = c.textSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = c.border,
                            selectedBorderColor = c.primary
                        )
                    )
                }
            }
        }

        // KPI Grid matching Ref 1 (pastel-tinted Light cards) & Ref 2 (rich dark violet cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = "Total Users",
                        value = "%,d".format(analytics.totalUsers),
                        subtitle = "${analytics.activeUsers} active · +${analytics.newUsersInRange} new",
                        accent = BrandIndigo,
                        icon = Icons.Outlined.People,
                        containerTint = if (c.isDark) c.card else Color(0xFFF0EDFF),
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Generations",
                        value = "%,d".format(analytics.totalGenerations),
                        subtitle = "${analytics.successfulGenerations} ok · ${analytics.failedGenerations} fail",
                        accent = BrandViolet,
                        icon = Icons.Outlined.AutoAwesome,
                        containerTint = if (c.isDark) c.card else Color(0xFFF5F0FF),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = "Total Revenue",
                        value = formatInrShort(analytics.grossRevenueInr),
                        subtitle = "Net ${formatInrShort(analytics.netRevenueInr)} · Sub ${formatInrShort(analytics.subscriptionRevenueInr)}",
                        accent = SuccessEmerald,
                        icon = Icons.Outlined.Payments,
                        containerTint = if (c.isDark) c.card else Color(0xFFEAFBF4),
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Active Subs",
                        value = "${analytics.paidSubscribers}",
                        subtitle = "${analytics.trialUsers} trialing · ${analytics.autoPayAuthorizations} AutoPay",
                        accent = WarningAmber,
                        icon = Icons.Outlined.WorkspacePremium,
                        containerTint = if (c.isDark) c.card else Color(0xFFFFF6E6),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = "AI Expense (Est.)",
                        value = formatInr(analytics.totalAiExpenseInr),
                        subtitle = "Avg ${formatInr(analytics.avgCostPerGenInr)}/gen",
                        accent = BrandPink,
                        icon = Icons.Outlined.Memory,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Est. Margin",
                        value = formatInr(analytics.estimatedGrossProfitInr),
                        subtitle = if (analytics.estimatedGrossProfitInr >= 0) "Net − Est. AI" else "Negative margin",
                        accent = if (analytics.estimatedGrossProfitInr >= 0) SuccessEmerald else ErrorCoral,
                        icon = Icons.Outlined.TrendingUp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Revenue Overview Smooth Area/Line Chart matching Ref 1 & Ref 2!
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Revenue Overview",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = c.textPrimary
                            )
                            Text(
                                "${formatInr(analytics.grossRevenueInr)} gross in ${if (range == DateRangeFilter.CUSTOM) "${customDays}d" else range.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = c.primaryContainer,
                            onClick = { onNavigateSection(AdminSection.REPORTS) }
                        ) {
                            Text(
                                "Reports →",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    SmoothAreaLineChart(
                        points = analytics.dailyTrend,
                        valueSelector = { it.revenueInr.toFloat() },
                        lineColor = c.primary,
                        peakFormatter = { formatInrShort(it.toDouble()) }
                    )
                }
            }
        }

        // Generation Activity & User Growth Charts
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Generation Activity vs AI Cost",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LegendDot("Jobs", c.primary)
                            LegendDot("Est. AI", BrandPink)
                        }
                    }
                    TrendBarChart(
                        points = analytics.dailyTrend,
                        valueSelector = { it.generations.toFloat() },
                        barColor = c.primary,
                        secondaryColor = BrandPink,
                        secondarySelector = { it.aiCostInr.toFloat() }
                    )
                }
            }
        }

        // Subscription Overview Donut
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Subscription Overview",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary
                    )
                    RatioDonutChart(
                        slices = listOf(
                            Triple("Active Paid", analytics.paidSubscribers.toFloat(), SuccessEmerald),
                            Triple("Free Trial", analytics.trialUsers.toFloat(), WarningAmber),
                            Triple("Cancelled", analytics.cancelledSubscriptions.toFloat(), ErrorCoral)
                        ),
                        centerLabel = "${analytics.paidSubscribers + analytics.trialUsers}\nsubs"
                    )
                }
            }
        }

        // Recent Transactions & Activity Feed matching Ref 1
        item {
            GlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Recent Activity",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        TextButton(onClick = { onNavigateSection(AdminSection.ACTIVITY_LOGS) }) {
                            Text("View All →", color = c.primary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (recentUsers.isEmpty() && recentPayments.isEmpty() && recentLogs.isEmpty()) {
                        Text("No activity recorded yet.", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                    } else {
                        recentUsers.take(2).forEach { u ->
                            ActivityItemRow(
                                icon = Icons.Outlined.PersonAdd,
                                accent = BrandIndigo,
                                title = "User: ${u.displayName}",
                                subtitle = "${u.accountLabel} · ${u.role.name}",
                                trailing = formatTimestamp(u.createdAt)
                            )
                        }
                        recentPayments.take(2).forEach { p ->
                            ActivityItemRow(
                                icon = Icons.Outlined.Payments,
                                accent = SuccessEmerald,
                                title = p.description,
                                subtitle = "${p.status.label} · ${p.kind.label}",
                                trailing = formatInr(p.amountInr)
                            )
                        }
                        recentLogs.take(3).forEach { log ->
                            ActivityItemRow(
                                icon = Icons.Outlined.History,
                                accent = c.primary,
                                title = log.action.replace("_", " "),
                                subtitle = "${log.targetCollection} → ${log.newValue}",
                                trailing = formatTimestamp(log.timestamp)
                            )
                        }
                    }
                }
            }
        }

        item {
            FirebaseNoticeBanner(
                if (isBackendConfigured) {
                    "Cloud backend URL configured. Template changes sync via Admin API; metrics combine local cache and synced records."
                } else {
                    "Metrics reflect real local Room DB records. Deploy backend and set STYLEO_API_BASE_URL for live cloud sync & Gemini billing."
                }
            )
        }

        // Quick Module Grid (all 12 modules accessible)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "All Admin Modules",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                val rows = AdminSection.entries.filter { it != AdminSection.DASHBOARD }.chunked(2)
                rows.forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { sec ->
                            GlassCard(
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateSection(sec) },
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(c.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(sec.icon, contentDescription = sec.label, tint = c.primary, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        sec.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCustomDialog) {
        var daysInput by remember { mutableStateOf(customDays.toString()) }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            containerColor = c.cardElevated,
            title = { Text("Custom Date Range", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = daysInput,
                    onValueChange = { daysInput = it.filter(Char::isDigit).take(3) },
                    label = { Text("Number of days (1–365)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = styleoTextFieldColors(),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val d = daysInput.toIntOrNull()?.coerceIn(1, 365) ?: 14
                    onSetCustomDays(d)
                    showCustomDialog = false
                }) { Text("Apply", color = c.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel", color = c.textSecondary) }
            }
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val c = StyleoTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
    }
}

@Composable
private fun ActivityItemRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    trailing: String
) {
    val c = StyleoTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (c.isDark) 0.22f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(trailing, style = MaterialTheme.typography.labelSmall, color = c.textTertiary, maxLines = 1)
    }
}
