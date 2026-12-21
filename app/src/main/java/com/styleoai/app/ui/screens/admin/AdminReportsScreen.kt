package com.styleoai.app.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.AnalyticsSnapshot
import com.styleoai.app.model.DateRangeFilter
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*
import java.io.File

@Composable
fun AdminReportsScreen(
    analytics: AnalyticsSnapshot,
    range: DateRangeFilter,
    customDays: Int,
    onSelectRange: (DateRangeFilter) -> Unit,
    onSetCustomDays: (Int) -> Unit,
    onExportReport: (String) -> File
) {
    val c = StyleoTheme.colors
    val context = LocalContext.current
    val sections = listOf("Revenue", "Users", "Generations", "Subscriptions", "Payments", "Refunds", "AI Costs", "Credits")
    var selectedSection by remember { mutableStateOf("Revenue") }
    var showCustomDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            "Reports & Analytics",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = c.textPrimary
        )
        Text(
            "Real database aggregations · Actual vs Estimated",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary
        )
        Spacer(Modifier.height(10.dp))

        // Section Pills matching Ref 1 Reports & Analytics
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sections) { sec ->
                val selected = selectedSection == sec
                FilterChip(
                    selected = selected,
                    onClick = { selectedSection = sec },
                    label = { Text(sec, fontWeight = FontWeight.SemiBold) },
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
        Spacer(Modifier.height(6.dp))

        // Date Range Filter
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DateRangeFilter.entries) { opt ->
                val selected = range == opt
                val label = if (opt == DateRangeFilter.CUSTOM && selected) "Custom (${customDays}d)" else opt.label
                FilterChip(
                    selected = selected,
                    onClick = {
                        if (opt == DateRangeFilter.CUSTOM) showCustomDialog = true
                        else onSelectRange(opt)
                    },
                    label = { Text(label) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.primaryContainer,
                        selectedLabelColor = c.onPrimaryContainer,
                        containerColor = c.surfaceVariant,
                        labelColor = c.textSecondary
                    )
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        // Export Actions
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = {
                    val file = onExportReport("CSV")
                    shareReportFile(context, file, "text/csv")
                },
                shape = RoundedCornerShape(12.dp),
                color = c.infoContainer,
                border = BorderStroke(1.dp, c.info.copy(alpha = 0.35f)),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_csv_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.info)
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = c.info)
                }
            }
            Surface(
                onClick = {
                    val file = onExportReport("XLSX")
                    shareReportFile(context, file, "application/vnd.ms-excel")
                },
                shape = RoundedCornerShape(12.dp),
                color = c.successContainer,
                border = BorderStroke(1.dp, c.success.copy(alpha = 0.35f)),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_xls_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.success)
                    Spacer(Modifier.width(6.dp))
                    Text("Export Excel", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = c.success)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            when (selectedSection) {
                "Revenue" -> {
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
                                            formatInr(analytics.netRevenueInr),
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = c.textPrimary
                                        )
                                        Text("Net Revenue (${range.label})", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                    }
                                    StatusBadge("Sandbox", c.success, c.successContainer)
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
                    item {
                        ReportTableCard(
                            "Revenue Breakdown (Sandbox)",
                            listOf(
                                "Gross Revenue" to formatInr(analytics.grossRevenueInr),
                                "Subscription Revenue" to formatInr(analytics.subscriptionRevenueInr),
                                "Credit Pack Revenue" to formatInr(analytics.packageRevenueInr),
                                "Refunds" to formatInr(analytics.refundTotalInr),
                                "Provider Fees" to formatInr(analytics.providerFeesInr),
                                "Net Revenue" to formatInr(analytics.netRevenueInr)
                            )
                        )
                    }
                }
                "Users" -> {
                    item {
                        GlassCard {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("User Growth Trend", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                                TrendBarChart(analytics.dailyTrend, valueSelector = { it.newUsers.toFloat() }, barColor = BrandIndigo)
                            }
                        }
                    }
                    item {
                        ReportTableCard(
                            "User Metrics",
                            listOf(
                                "Total Registered" to analytics.totalUsers.toString(),
                                "New in Range" to analytics.newUsersInRange.toString(),
                                "Active (7d)" to analytics.activeUsers.toString(),
                                "Trial Users" to analytics.trialUsers.toString(),
                                "Paid Subscribers" to analytics.paidSubscribers.toString()
                            )
                        )
                    }
                }
                "Generations" -> {
                    item {
                        GlassCard {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Generation Volume", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                                SmoothAreaLineChart(analytics.dailyTrend, valueSelector = { it.generations.toFloat() }, lineColor = c.primary)
                            }
                        }
                    }
                    item {
                        ReportTableCard(
                            "AI Generation Metrics",
                            listOf(
                                "Total" to analytics.totalGenerations.toString(),
                                "Successful" to analytics.successfulGenerations.toString(),
                                "Failed" to analytics.failedGenerations.toString(),
                                "Pending / Queue" to analytics.pendingJobs.toString(),
                                "Text-to-Image" to analytics.t2iCount.toString(),
                                "Image-to-Image" to analytics.i2iCount.toString()
                            )
                        )
                    }
                    if (analytics.templateUsage.isNotEmpty()) {
                        item {
                            ReportTableCard(
                                "Template Usage",
                                analytics.templateUsage.map { (name, count) -> name to "$count jobs" }
                            )
                        }
                    }
                }
                "Subscriptions" -> item {
                    ReportTableCard(
                        "Subscription & AutoPay Report",
                        listOf(
                            "Active Subscriptions" to analytics.paidSubscribers.toString(),
                            "Trialing Subscriptions" to analytics.trialUsers.toString(),
                            "AutoPay Authorizations" to analytics.autoPayAuthorizations.toString(),
                            "Upcoming Renewals" to analytics.upcomingRenewals.toString(),
                            "Cancelled" to analytics.cancelledSubscriptions.toString(),
                            "Expired" to analytics.expiredSubscriptions.toString(),
                            "Trial → Paid Rate" to "${String.format("%.1f", analytics.trialToPaidRate)}%"
                        )
                    )
                }
                "Payments" -> item {
                    ReportTableCard(
                        "Payment Report",
                        listOf(
                            "Successful Payments" to analytics.successfulPayments.toString(),
                            "Failed Payments" to analytics.failedPayments.toString(),
                            "Gross Collected" to formatInr(analytics.grossRevenueInr),
                            "Provider Fees" to formatInr(analytics.providerFeesInr)
                        )
                    )
                }
                "Refunds" -> item {
                    ReportTableCard(
                        "Refund Summary",
                        listOf(
                            "Total Refunded" to formatInr(analytics.refundTotalInr),
                            "Net After Refunds" to formatInr(analytics.netRevenueInr)
                        )
                    )
                }
                "AI Costs" -> {
                    item {
                        ReportTableCard(
                            "AI API Costs (Estimated)",
                            listOf(
                                "Total Estimated Cost" to formatInr(analytics.totalAiExpenseInr),
                                "Avg Cost / Gen" to formatInr(analytics.avgCostPerGenInr),
                                "Cost / Successful Gen" to formatInr(analytics.costPerSuccessInr),
                                "Failed Gen Cost" to formatInr(analytics.failedGenCostInr),
                                "Est. Gross Profit" to formatInr(analytics.estimatedGrossProfitInr)
                            )
                        )
                    }
                    if (analytics.modelUsage.isNotEmpty()) {
                        item {
                            ReportTableCard(
                                "Model-wise Usage & Est. Cost",
                                analytics.modelUsage.map { (id, count, cost) -> id to "$count calls · ${formatInr(cost)}" }
                            )
                        }
                    }
                }
                "Credits" -> item {
                    ReportTableCard(
                        "Credit Ledger Report",
                        listOf(
                            "Total Credits Issued" to analytics.totalCreditsIssued.toString(),
                            "Total Credits Used" to analytics.totalCreditsUsed.toString(),
                            "Remaining Paid" to analytics.remainingPaidCredits.toString(),
                            "Remaining Bonus" to analytics.remainingBonusCredits.toString(),
                            "Remaining Trial" to analytics.remainingTrialCredits.toString()
                        )
                    )
                }
            }
        }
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
                    label = { Text("Days (1–365)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = styleoTextFieldColors(),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetCustomDays(daysInput.toIntOrNull()?.coerceIn(1, 365) ?: 14)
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
private fun ReportTableCard(title: String, rows: List<Pair<String, String>>) {
    val c = StyleoTheme.colors
    GlassCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            HorizontalDivider(color = c.border)
            rows.forEach { (label, value) ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    Text(
                        value,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = c.textPrimary
                    )
                }
            }
        }
    }
}
