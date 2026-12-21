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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminOperationsScreen(
    section: AdminSection,
    adminUid: String,
    users: List<UserProfile>,
    wallets: List<WalletSummary>,
    jobs: List<GenerationJob>,
    subscriptions: List<UserSubscription>,
    plans: List<SubscriptionPlan>,
    payments: List<PaymentRecord>,
    refunds: List<RefundRecord>,
    onAdjustCredits: (userId: String, delta: Int, reason: String) -> Unit,
    onSetUserBlocked: (userId: String, blocked: Boolean) -> Unit,
    onRetryJob: (jobId: String) -> Unit,
    onRefundJob: (jobId: String) -> Unit,
    onRefundPayment: (paymentId: String, reason: String) -> Unit,
    onSavePlan: (SubscriptionPlan) -> Unit
) {
    val c = StyleoTheme.colors
    var search by remember(section) { mutableStateOf("") }
    var filterChip by remember(section) { mutableStateOf("All") }
    var adjustTarget by remember { mutableStateOf<UserProfile?>(null) }
    var detailUser by remember { mutableStateOf<UserProfile?>(null) }
    var showNewPlanDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    section.label,
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                Text(
                    when (section) {
                        AdminSection.USERS -> "${users.size} accounts · Search, manage credits & access"
                        AdminSection.GENERATIONS -> "${jobs.size} jobs · Monitor, retry failures & refund"
                        AdminSection.PLANS -> "${plans.size} subscription plans & trial rules"
                        AdminSection.SUBSCRIPTIONS -> "${subscriptions.size} user subscriptions & AutoPay mandates"
                        AdminSection.PAYMENTS -> "${payments.size} payment transactions & webhook status"
                        AdminSection.REFUNDS -> "${refunds.size} processed refunds"
                        else -> "Operations"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
            }
            if (section == AdminSection.PLANS) {
                Surface(
                    onClick = { showNewPlanDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = c.primary,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Plan", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (section == AdminSection.USERS || section == AdminSection.GENERATIONS || section == AdminSection.PAYMENTS) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search ${section.label.lowercase()}...", color = c.textTertiary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = styleoTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
        }

        val chips = when (section) {
            AdminSection.USERS -> listOf("All", "Active", "Blocked", "Admins")
            AdminSection.GENERATIONS -> listOf("All", "Completed", "Failed", "Pending")
            AdminSection.SUBSCRIPTIONS -> listOf("All", "Active", "Free Trial", "Cancelled", "Expired")
            AdminSection.PAYMENTS -> listOf("All", "Success", "Failed", "Refunded")
            else -> emptyList()
        }
        if (chips.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chips) { tab ->
                    val selected = filterChip == tab
                    FilterChip(
                        selected = selected,
                        onClick = { filterChip = tab },
                        label = { Text(tab, fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.primary,
                            selectedLabelColor = Color.White,
                            containerColor = c.card,
                            labelColor = c.textSecondary
                        )
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            when (section) {
                AdminSection.USERS -> {
                    val filteredUsers = users.filter { u ->
                        val qMatch = search.isBlank() || u.displayName.contains(search, true) || u.phoneNumber.contains(search, true)
                        val cMatch = when (filterChip) {
                            "Active" -> u.active
                            "Blocked" -> !u.active
                            "Admins" -> u.role == UserRole.ADMIN
                            else -> true
                        }
                        qMatch && cMatch
                    }
                    if (filteredUsers.isEmpty()) item { EmptyStatePanel(Icons.Outlined.People, "No matching users", "Try adjusting your search or filter.") }
                    items(filteredUsers, key = { it.uid }) { user ->
                        val w = wallets.firstOrNull { it.userId == user.uid }
                        val sub = subscriptions.firstOrNull { it.userId == user.uid }
                        GlassCard(onClick = { detailUser = user }) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier.size(42.dp).clip(CircleShape).background(if (user.active) c.primaryContainer else c.errorContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            user.displayName.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (user.active) c.primary else c.error
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                                        Text("${user.countryCode} ${user.phoneNumber}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily), color = c.textSecondary)
                                    }
                                    StatusBadge(
                                        if (user.active) user.role.name else "BLOCKED",
                                        if (user.active) c.primary else c.error,
                                        if (user.active) c.primaryContainer else c.errorContainer
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Credits: ${w?.availableCredits ?: 0}", style = MaterialTheme.typography.labelMedium, color = c.warning)
                                    Text("Plan: ${sub?.status?.label ?: "Free"}", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { adjustTarget = user },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text("Credits", style = MaterialTheme.typography.labelSmall, color = c.primary) }
                                    if (user.uid != adminUid) {
                                        OutlinedButton(
                                            onClick = { onSetUserBlocked(user.uid, user.active) },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                            border = BorderStroke(1.dp, if (user.active) c.error.copy(alpha = 0.5f) else c.success.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                if (user.active) "Block" else "Unblock",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (user.active) c.error else c.success
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                AdminSection.GENERATIONS -> {
                    val filteredJobs = jobs.filter { j ->
                        val qMatch = search.isBlank() || j.templateName.contains(search, true) || j.modelId.contains(search, true)
                        val cMatch = when (filterChip) {
                            "Completed" -> j.status == JobStatus.COMPLETED
                            "Failed" -> j.status == JobStatus.FAILED
                            "Pending" -> j.status == JobStatus.QUEUED || j.status == JobStatus.PROCESSING
                            else -> true
                        }
                        qMatch && cMatch
                    }
                    if (filteredJobs.isEmpty()) item { EmptyStatePanel(Icons.Outlined.AutoAwesome, "No generation jobs", "Jobs submitted by users appear here.") }
                    items(filteredJobs, key = { it.id }) { job ->
                        GlassCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StyleoImage(
                                        uri = job.outputImageUri ?: job.inputImageUri,
                                        contentDescription = job.templateName,
                                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(job.templateName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${job.generationType.label} · ${job.modelId} · ${job.creditCost} cr", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                        Text("${formatTimestamp(job.createdAt)} · Est. ${formatInr(job.estimatedApiCostInr)}", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                                    }
                                    StatusBadge(
                                        job.status.label,
                                        when (job.status) {
                                            JobStatus.COMPLETED -> c.success
                                            JobStatus.FAILED -> c.error
                                            else -> c.warning
                                        },
                                        when (job.status) {
                                            JobStatus.COMPLETED -> c.successContainer
                                            JobStatus.FAILED -> c.errorContainer
                                            else -> c.warningContainer
                                        }
                                    )
                                }
                                if (!job.errorMessage.isNullOrBlank()) {
                                    Text("Error: ${job.errorMessage}", style = MaterialTheme.typography.bodySmall, color = c.error)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (job.status == JobStatus.FAILED || job.status == JobStatus.CANCELLED) {
                                        OutlinedButton(onClick = { onRetryJob(job.id) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                            Text("Retry Job", style = MaterialTheme.typography.labelSmall, color = c.info)
                                        }
                                    }
                                    OutlinedButton(onClick = { onRefundJob(job.id) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                        Text("Refund Credits", style = MaterialTheme.typography.labelSmall, color = c.warning)
                                    }
                                }
                            }
                        }
                    }
                }
                AdminSection.PLANS -> {
                    items(plans, key = { it.id }) { plan ->
                        var priceText by remember(plan) { mutableStateOf(plan.priceInr.toInt().toString()) }
                        var trialDaysText by remember(plan) { mutableStateOf(plan.trialDurationDays.toString()) }
                        var trialCrText by remember(plan) { mutableStateOf(plan.trialCredits.toString()) }
                        GlassCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(plan.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                                    Switch(checked = plan.available, onCheckedChange = { onSavePlan(plan.copy(available = it)) })
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = priceText, onValueChange = { priceText = it.filter(Char::isDigit) }, label = { Text("INR") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                    OutlinedTextField(value = trialDaysText, onValueChange = { trialDaysText = it.filter(Char::isDigit) }, label = { Text("Trial d") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                    OutlinedTextField(value = trialCrText, onValueChange = { trialCrText = it.filter(Char::isDigit) }, label = { Text("Trial cr") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                }
                                GradientButton(
                                    text = "Update Plan",
                                    onClick = {
                                        onSavePlan(
                                            plan.copy(
                                                priceInr = priceText.toDoubleOrNull() ?: plan.priceInr,
                                                trialDurationDays = trialDaysText.toIntOrNull() ?: plan.trialDurationDays,
                                                trialCredits = trialCrText.toIntOrNull() ?: plan.trialCredits
                                            )
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                AdminSection.SUBSCRIPTIONS -> {
                    val filteredSubs = subscriptions.filter { s ->
                        when (filterChip) {
                            "Active" -> s.status == SubscriptionStatus.ACTIVE
                            "Free Trial" -> s.status == SubscriptionStatus.TRIALING
                            "Cancelled" -> s.status == SubscriptionStatus.CANCELLED
                            "Expired" -> s.status == SubscriptionStatus.EXPIRED
                            else -> true
                        }
                    }
                    if (filteredSubs.isEmpty()) item { EmptyStatePanel(Icons.Outlined.CardMembership, "No subscriptions found", "User trials and active plans appear here.") }
                    items(filteredSubs, key = { it.id }) { sub ->
                        GlassCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(sub.planName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                                    StatusBadge(
                                        sub.status.label,
                                        when (sub.status) {
                                            SubscriptionStatus.ACTIVE -> c.success
                                            SubscriptionStatus.TRIALING -> c.warning
                                            else -> c.error
                                        },
                                        when (sub.status) {
                                            SubscriptionStatus.ACTIVE -> c.successContainer
                                            SubscriptionStatus.TRIALING -> c.warningContainer
                                            else -> c.errorContainer
                                        }
                                    )
                                }
                                Text("User: ${sub.userId.takeLast(8)} · ${formatInr(sub.priceInr)}/${sub.billingFrequency}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                Text("AutoPay: ${sub.autoPayStatus} · Ref: ${sub.mandateReference}", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                                Text("Next Bill: ${formatDateOnly(sub.nextBillingAt)}", style = MaterialTheme.typography.labelSmall, color = c.primary)
                            }
                        }
                    }
                }
                AdminSection.PAYMENTS -> {
                    val filteredPays = payments.filter { p ->
                        val qMatch = search.isBlank() || p.description.contains(search, true) || p.providerRef.contains(search, true)
                        val cMatch = when (filterChip) {
                            "Success" -> p.status == PaymentStatus.SUCCESS
                            "Failed" -> p.status == PaymentStatus.FAILED
                            "Refunded" -> p.status == PaymentStatus.REFUNDED
                            else -> true
                        }
                        qMatch && cMatch
                    }
                    if (filteredPays.isEmpty()) item { EmptyStatePanel(Icons.Outlined.ReceiptLong, "No payments yet", "Sandbox trials and credit pack purchases appear here.") }
                    items(filteredPays, key = { it.id }) { pay ->
                        GlassCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(pay.description, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary, modifier = Modifier.weight(1f))
                                    Text(formatInr(pay.amountInr), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold), color = c.textPrimary)
                                }
                                Text("${pay.kind.label} · ${pay.providerRef} · ${formatTimestamp(pay.timestamp)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    StatusBadge(
                                        "${pay.status.label} · Webhook: Verified (Sandbox)",
                                        if (pay.status == PaymentStatus.SUCCESS) c.success else c.warning,
                                        if (pay.status == PaymentStatus.SUCCESS) c.successContainer else c.warningContainer
                                    )
                                    if (pay.status != PaymentStatus.REFUNDED) {
                                        TextButton(onClick = { onRefundPayment(pay.id, "Admin issued refund") }) {
                                            Text("Refund", color = c.error, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                AdminSection.REFUNDS -> {
                    if (refunds.isEmpty()) item { EmptyStatePanel(Icons.Outlined.CurrencyExchange, "No refunds processed", "Refunds issued from Payments appear here.") }
                    items(refunds, key = { it.id }) { r ->
                        GlassCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Refund ${formatInr(r.amountInr)}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.error)
                                    StatusBadge(r.status, c.error, c.errorContainer)
                                }
                                Text("Payment ${r.paymentId.takeLast(8)} · User ${r.userId.takeLast(8)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                Text("Reason: ${r.reason} · ${formatTimestamp(r.timestamp)}", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                            }
                        }
                    }
                }
                else -> {}
            }
        }
    }

    // User Detail Bottom Sheet
    detailUser?.let { user ->
        val w = wallets.firstOrNull { it.userId == user.uid }
        val userJobs = jobs.filter { it.userId == user.uid }
        val sub = subscriptions.firstOrNull { it.userId == user.uid }
        ModalBottomSheet(onDismissRequest = { detailUser = null }, containerColor = c.cardElevated) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(user.displayName, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                Text("${user.countryCode} ${user.phoneNumber} · Role: ${user.role.name} · ${if (user.active) "Active" else "Blocked"}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                Text("Wallet: ${w?.availableCredits ?: 0} cr (Paid ${w?.paidCredits ?: 0} · Bonus ${w?.bonusCredits ?: 0} · Trial ${w?.trialCredits ?: 0})", style = MaterialTheme.typography.labelMedium, color = c.warning)
                Text("Subscription: ${sub?.planName ?: "None"} (${sub?.status?.label ?: "Free"})", style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                HorizontalDivider(color = c.border)
                Text("Recent Generations (${userJobs.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                if (userJobs.isEmpty()) {
                    Text("No generations yet.", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                } else {
                    userJobs.take(4).forEach { j ->
                        Text("• ${j.templateName} (${j.status.label} · ${j.creditCost} cr)", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
        }
    }

    // Credit Adjustment Dialog
    adjustTarget?.let { user ->
        var deltaText by remember { mutableStateOf("25") }
        var reason by remember { mutableStateOf("Support bonus credits") }
        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            containerColor = c.cardElevated,
            title = { Text("Adjust Credits: ${user.displayName}", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = deltaText, onValueChange = { deltaText = it }, label = { Text("Amount (+ or -)") }, colors = styleoTextFieldColors(), singleLine = true, shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Audit Reason") }, colors = styleoTextFieldColors(), shape = RoundedCornerShape(12.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val delta = deltaText.toIntOrNull() ?: 0
                    if (delta != 0) onAdjustCredits(user.uid, delta, reason)
                    adjustTarget = null
                }) { Text("Apply", color = c.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { adjustTarget = null }) { Text("Cancel", color = c.textSecondary) } }
        )
    }

    // New Plan Dialog
    if (showNewPlanDialog) {
        var name by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("299") }
        var trialDays by remember { mutableStateOf("7") }
        var trialCr by remember { mutableStateOf("50") }
        var monthlyCr by remember { mutableStateOf("400") }
        AlertDialog(
            onDismissRequest = { showNewPlanDialog = false },
            containerColor = c.cardElevated,
            title = { Text("Create Subscription Plan", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan Name") }, colors = styleoTextFieldColors(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit) }, label = { Text("INR") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = trialDays, onValueChange = { trialDays = it.filter(Char::isDigit) }, label = { Text("Trial d") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = trialCr, onValueChange = { trialCr = it.filter(Char::isDigit) }, label = { Text("Trial cr") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = monthlyCr, onValueChange = { monthlyCr = it.filter(Char::isDigit) }, label = { Text("Monthly cr") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onSavePlan(
                            SubscriptionPlan(
                                id = "plan_${System.currentTimeMillis()}",
                                name = name.trim(),
                                priceInr = price.toDoubleOrNull() ?: 299.0,
                                billingFrequency = "Monthly",
                                trialDurationDays = trialDays.toIntOrNull() ?: 7,
                                trialCredits = trialCr.toIntOrNull() ?: 50,
                                monthlyCredits = monthlyCr.toIntOrNull() ?: 400,
                                authAmountInr = 2.0,
                                autoPayEnabled = true,
                                available = true,
                                features = "Priority queue|2K/4K Studio Exports|All Trending Templates"
                            )
                        )
                        showNewPlanDialog = false
                    }
                }) { Text("Create", color = c.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showNewPlanDialog = false }) { Text("Cancel", color = c.textSecondary) } }
        )
    }
}
