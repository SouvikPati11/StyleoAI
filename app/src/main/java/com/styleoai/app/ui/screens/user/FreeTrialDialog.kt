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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.styleoai.app.model.SubscriptionPlan
import com.styleoai.app.ui.components.FirebaseNoticeBanner
import com.styleoai.app.ui.components.GradientButton
import com.styleoai.app.ui.components.formatDateOnly
import com.styleoai.app.ui.components.formatInr
import com.styleoai.app.ui.theme.*

@Composable
fun FreeTrialPopupDialog(
    plan: SubscriptionPlan,
    onStartTrial: (mandateMethod: String) -> Unit,
    onNotNow: () -> Unit
) {
    val c = StyleoTheme.colors
    var selectedMethod by remember { mutableStateOf("UPI AutoPay") }
    val methods = listOf("UPI AutoPay", "Card Mandate")
    val firstChargeMs = remember(plan.trialDurationDays) {
        System.currentTimeMillis() + plan.trialDurationDays * 86_400_000L
    }

    Dialog(
        onDismissRequest = onNotNow,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 440.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(28.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.borderStrong)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    IconButton(
                        onClick = onNotNow,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("trial_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textSecondary)
                    }

                    // Golden Crown + Sparkles emblem matching Reference Image 2
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 8.dp)
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(WarningAmber.copy(alpha = 0.30f), Color.Transparent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = "Free Trial Crown",
                            tint = WarningAmber,
                            modifier = Modifier.size(56.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = BrandVioletLight,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(20.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                                .size(16.dp)
                        )
                    }
                }

                Text(
                    text = "Start Free Trial",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Enjoy ${plan.trialDurationDays} Days Free Access to ${plan.name}!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center
                )

                // Green Checkmark Benefits List
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BenefitCheckRow("Get ${plan.trialCredits} Trial Credits")
                    BenefitCheckRow("Access Premium Templates & 2K/4K Export")
                    BenefitCheckRow("AutoPay Authorization Required (${formatInr(plan.authAmountInr)} auth)")
                }

                // Tinted Auto-renewal pill matching Ref 2
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.primaryContainer.copy(alpha = if (c.isDark) 0.5f else 0.72f))
                        .border(1.dp, c.borderStrong, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "After trial, ${formatInr(plan.priceInr)}/${plan.billingFrequency.lowercase()}\nwill be charged automatically.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.onPrimaryContainer,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "First billing: ${formatDateOnly(firstChargeMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.primary
                    )
                }

                // Mandate method selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    methods.forEach { method ->
                        val selected = selectedMethod == method
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { selectedMethod = method },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.primaryContainer else c.surfaceVariant,
                            border = BorderStroke(1.2.dp, if (selected) c.primary else c.border)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = method,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) c.onPrimaryContainer else c.textSecondary
                                )
                            }
                        }
                    }
                }

                FirebaseNoticeBanner("Sandbox preview: AutoPay mandate is verified locally. No real charge occurs.")

                GradientButton(
                    text = "Start Free Trial",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { onStartTrial(selectedMethod) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "start_free_trial_button"
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("not_now_trial_button")
                        .clickable(onClick = onNotNow),
                    shape = RoundedCornerShape(16.dp),
                    color = c.primaryContainer.copy(alpha = if (c.isDark) 0.35f else 0.65f),
                    border = BorderStroke(1.dp, c.border)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Not Now",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = c.textPrimary
                        )
                    }
                }

                Text(
                    text = "You can cancel anytime before ${formatDateOnly(firstChargeMs)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textTertiary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun BenefitCheckRow(text: String) {
    val c = StyleoTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(SuccessEmerald),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = c.textPrimary
        )
    }
}
