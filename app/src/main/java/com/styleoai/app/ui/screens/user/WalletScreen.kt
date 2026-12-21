package com.styleoai.app.ui.screens.user

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styleoai.app.model.CreditPackage
import com.styleoai.app.model.CreditTransaction
import com.styleoai.app.model.WalletSummary
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@Composable
fun WalletScreen(
    wallet: WalletSummary?,
    packages: List<CreditPackage>,
    transactions: List<CreditTransaction>,
    onBuyPackage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = StyleoTheme.colors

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
                    "My Credits",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
            }
        }

        // Purple Gradient Balance Hero Card matching Reference Image 2
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (c.isDark) 6.dp else 12.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = BrandViolet.copy(alpha = 0.35f)
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .background(CreditCardGradient)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "%,d".format(wallet?.availableCredits ?: 0),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 38.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                            Text(
                                text = "Available Credits",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFEDE9FE)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Paid,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    // Credit Bucket Breakdown
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.18f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BucketLine("Paid Credits", wallet?.paidCredits ?: 0, Color(0xFFDDD6FE))
                        BucketLine("Bonus Credits", wallet?.bonusCredits ?: 0, Color(0xFF7DD3FC))
                        BucketLine("Trial Credits", wallet?.trialCredits ?: 0, Color(0xFFFDE68A))
                        BucketLine("Reserved (Active Jobs)", wallet?.reservedCredits ?: 0, Color(0xFFE5E7EB))
                    }
                }
            }
        }

        item {
            FirebaseNoticeBanner("Sandbox wallet checkout — real Razorpay / Google Play Billing verification activates in production.")
        }

        item {
            SectionHeader("Buy Credits")
        }

        items(packages.filter { it.available }, key = { it.id }) { pkg ->
            GlassCard(
                borderColor = if (pkg.popular) c.primary else c.border,
                onClick = { onBuyPackage(pkg.id) },
                modifier = Modifier.testTag("buy_pkg_${pkg.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(pkg.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                            if (pkg.popular) {
                                StatusBadge("POPULAR", BrandPink, if (c.isDark) Color(0xFF3A1228) else Color(0xFFFCE7F3))
                            }
                        }
                        Text(
                            "${pkg.credits} credits + ${pkg.bonusCredits} bonus",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.primary
                    ) {
                        Text(
                            text = formatInr(pkg.priceInr),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        item {
            SectionHeader("Transaction History")
        }

        if (transactions.isEmpty()) {
            item {
                Text("No credit transactions yet.", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                val isPositive = tx.amount > 0
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isPositive) c.successContainer else c.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPositive) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = if (isPositive) c.success else c.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tx.note.ifBlank { tx.type.label }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                            Text("${tx.type.label} · ${formatTimestamp(tx.timestamp)}", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (isPositive) "+${tx.amount}" else "${tx.amount}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isPositive) c.success else c.error
                            )
                            Text("Bal ${tx.newBalance}", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BucketLine(label: String, value: Int, dotColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
        }
        Text(
            text = "%,d".format(value),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = Color.White
        )
    }
}
