package com.styleoai.app.ui.screens.user

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.*
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@Composable
fun SubscriptionScreen(
    subscription: UserSubscription?,
    plans: List<SubscriptionPlan>,
    payments: List<PaymentRecord>,
    onStartTrial: (planId: String, method: String) -> Unit,
    onCancelSubscription: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = StyleoTheme.colors
    var confirmCancel by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.textPrimary)
                }
                Text(
                    "Subscription",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
            }
        }

        // Crown Purple Gradient Current Plan Card matching Reference Image 2
        item {
            val st = subscription?.status ?: SubscriptionStatus.NONE
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (c.isDark) 6.dp else 12.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = BrandViolet.copy(alpha = 0.35f)
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .background(BrandHeroGradient)
                    .padding(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.WorkspacePremium,
                            contentDescription = "Plan Crown",
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Text(
                        text = subscription?.planName ?: "Free Creator Tier",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    if (subscription != null) {
                        Text(
                            text = "${formatInr(subscription.priceInr)} / ${subscription.billingFrequency.lowercase()}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFFF3E8FF)
                        )
                        StatusBadge(
                            text = st.label.uppercase(),
                            color = when (st) {
                                SubscriptionStatus.ACTIVE -> SuccessEmerald
                                SubscriptionStatus.TRIALING -> Color(0xFFFDE68A)
                                SubscriptionStatus.CANCELLED -> Color(0xFFFCA5A5)
                                else -> Color.White
                            },
                            containerColor = Color.Black.copy(alpha = 0.25f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.18f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PlanLine("AutoPay Mandate", subscription.autoPayStatus)
                            PlanLine("Mandate Ref", subscription.mandateReference)
                            if (subscription.trialEndsAt != null) PlanLine("Trial Ends", formatDateOnly(subscription.trialEndsAt))
                            PlanLine("Next Billing", if (st == SubscriptionStatus.CANCELLED) "Stopped" else formatDateOnly(subscription.nextBillingAt))
                        }
                        if (st == SubscriptionStatus.TRIALING || st == SubscriptionStatus.ACTIVE) {
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                onClick = { confirmCancel = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cancel_subscription_button"),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("Cancel Subscription", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                }
                            }
                        }
                    } else {
                        Text(
                            "Upgrade to unlock trial credits, 2K/4K studio exports, and priority rendering.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFEDE9FE),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item {
            FirebaseNoticeBanner("Billing disclosure: Play Store releases must comply with Play Billing / eligible regional billing rules. Local mode runs in sandbox.")
        }

        item { SectionHeader("Available Plans") }

        items(plans.filter { it.available }, key = { it.id }) { plan ->
            val featured = plan.id == "plan_pro_monthly"
            GlassCard(borderColor = if (featured) c.primary else c.border) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plan.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                            Text(
                                "${plan.trialDurationDays}-day free trial · ${plan.trialCredits} trial cr",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.warning
                            )
                        }
                        StatusBadge("${formatInr(plan.priceInr)}/${plan.billingFrequency}", c.primary, c.primaryContainer)
                    }
                    Text(
                        "${plan.monthlyCredits} credits/${plan.billingFrequency.lowercase()} · Mandate auth ${formatInr(plan.authAmountInr)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary
                    )
                    plan.features.split("|").filter { it.isNotBlank() }.forEach { feat ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = c.success, modifier = Modifier.size(18.dp))
                            Text(feat, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                        }
                    }
                    if (subscription == null || subscription.status == SubscriptionStatus.NONE) {
                        GradientButton(
                            text = "Start ${plan.trialDurationDays}-Day Free Trial",
                            onClick = { onStartTrial(plan.id, "UPI AutoPay") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item { SectionHeader("Payment History") }

        if (payments.isEmpty()) {
            item { Text("No payments recorded yet.", style = MaterialTheme.typography.bodySmall, color = c.textTertiary) }
        } else {
            items(payments, key = { it.id }) { pay ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(pay.description, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                            Text("${pay.kind.label} · ${formatTimestamp(pay.timestamp)}", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                formatInr(pay.amountInr),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = c.textPrimary
                            )
                            StatusBadge(
                                text = pay.status.label,
                                color = if (pay.status == PaymentStatus.SUCCESS) c.success else c.warning,
                                containerColor = if (pay.status == PaymentStatus.SUCCESS) c.successContainer else c.warningContainer
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            containerColor = c.cardElevated,
            title = { Text("Cancel Subscription?", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("AutoPay renewal will stop immediately so no next scheduled charge occurs. Existing credits stay in your wallet.", color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmCancel = false
                    onCancelSubscription()
                }) { Text("Confirm Cancel", color = c.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = false }) { Text("Keep Plan", color = c.textSecondary) }
            }
        )
    }
}

@Composable
private fun PlanLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
    }
}
