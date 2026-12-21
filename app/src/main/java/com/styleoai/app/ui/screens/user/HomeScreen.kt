package com.styleoai.app.ui.screens.user

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styleoai.app.R
import com.styleoai.app.model.*
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    user: UserProfile,
    wallet: WalletSummary?,
    subscription: UserSubscription?,
    templates: List<StyleTemplate>,
    favoriteIds: Set<String>,
    recentJobs: List<GenerationJob>,
    notifications: List<AppNotification>,
    settings: AppSettings,
    onOpenWallet: () -> Unit,
    onOpenSubscription: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenCreateMode: (GenerationType) -> Unit,
    onOpenTemplate: (StyleTemplate) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenJob: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onMarkNotificationRead: (String) -> Unit
) {
    val c = StyleoTheme.colors
    var showNotifications by remember { mutableStateOf(false) }
    val unreadCount = notifications.count { !it.read }
    val trending = remember(templates) { templates.filter { it.trending } }
    val newest = remember(templates) { templates.sortedByDescending { it.updatedAt } }
    val availableCredits = wallet?.availableCredits ?: 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Personalized Welcome Header matching Ref 1 & Ref 2
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StyleoBrandLogoMark(size = 24.dp)
                        Text(
                            text = "StyleoAI",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.primary
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Hello, ${user.displayName}",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Let's create something amazing!",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { showNotifications = true },
                        modifier = Modifier.testTag("notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge(containerColor = BrandPink) {
                                        Text("$unreadCount", color = Color.White)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = c.textPrimary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(BrandGradient)
                            .border(2.dp, c.borderStrong, CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = user.displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Purple Gradient Credit Balance Card matching Ref 1 & Ref 2
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (c.isDark) 6.dp else 12.dp,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = BrandViolet.copy(alpha = 0.35f),
                        spotColor = BrandViolet.copy(alpha = 0.35f)
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .background(CreditCardGradient)
                    .clickable(onClick = onOpenWallet)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color(0xFFEDE9FE),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Your Credits",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFEDE9FE)
                            )
                        }
                        Text(
                            text = "%,d".format(availableCredits),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .testTag("home_recharge_button")
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onOpenWallet),
                        shape = CircleShape,
                        color = Color.White
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Recharge",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = BrandPurple
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Recharge credits",
                                tint = BrandPurple,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Trial / Subscription Active Pill
        item {
            val isTrial = subscription?.status == SubscriptionStatus.TRIALING
            val isActive = subscription?.status == SubscriptionStatus.ACTIVE
            val badgeText = when {
                isTrial -> "Trial Active · Ends ${formatDateOnly(subscription?.trialEndsAt)}"
                isActive -> "${subscription?.planName} Active · Next bill ${formatDateOnly(subscription?.nextBillingAt)}"
                else -> "Unlock Free Trial & Pro Studio Credits →"
            }
            val badgeColor = when {
                isTrial || isActive -> c.success
                else -> c.primary
            }
            val badgeBg = when {
                isTrial || isActive -> c.successContainer
                else -> c.primaryContainer
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("home_subscription_card")
                    .clickable(onClick = onOpenSubscription),
                shape = CircleShape,
                color = badgeBg,
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isTrial || isActive) Icons.Rounded.CheckCircle else Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = if (isTrial || isActive) badgeColor else WarningAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Announcement Banner
        if (settings.announcementBanner.isNotBlank()) {
            item {
                FirebaseNoticeBanner(settings.announcementBanner)
            }
        }

        // Vibrant Purple Promo Banner with Portrait Thumbnail matching Ref 1 & Ref 2
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(BrandHeroGradient)
                    .clickable(onClick = onOpenExplore)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_studio),
                    contentDescription = "Create stunning AI photos",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(154.dp)
                        .clip(RoundedCornerShape(topStart = 42.dp, bottomStart = 42.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to Color(0xFF5B21B6),
                                0.54f to Color(0xE67C3AED),
                                0.85f to Color.Transparent
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.62f)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Turn Your Ideas\ninto Stunning Art",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 25.sp
                        ),
                        color = Color.White
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Explore",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions (2-column matching Ref 2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionTile(
                        title = "Text to Image",
                        subtitle = "Create from prompt",
                        icon = Icons.Rounded.AutoFixHigh,
                        accent = c.primary,
                        onClick = { onOpenCreateMode(GenerationType.TEXT_TO_IMAGE) },
                        modifier = Modifier.weight(1f).testTag("home_t2i_button")
                    )
                    QuickActionTile(
                        title = "Image to Image",
                        subtitle = "Edit your photo",
                        icon = Icons.Rounded.PhotoFilter,
                        accent = BrandIndigo,
                        onClick = { onOpenCreateMode(GenerationType.IMAGE_TO_IMAGE) },
                        modifier = Modifier.weight(1f).testTag("home_i2i_button")
                    )
                }
            }
        }

        // Trending Templates Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Trending Templates", "See All →", onOpenExplore)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(trending.ifEmpty { templates }, key = { it.id }) { tpl ->
                        TemplateCard(
                            template = tpl,
                            isFavorite = favoriteIds.contains(tpl.id),
                            onClick = { onOpenTemplate(tpl) },
                            onToggleFavorite = { onToggleFavorite(tpl.id) },
                            modifier = Modifier.width(164.dp),
                            imageHeight = 200.dp
                        )
                    }
                }
            }
        }

        // New & Popular
        if (newest.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Featured Styles", "Explore →", onOpenExplore)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(newest, key = { "new_${it.id}" }) { tpl ->
                            TemplateCard(
                                template = tpl,
                                isFavorite = favoriteIds.contains(tpl.id),
                                onClick = { onOpenTemplate(tpl) },
                                onToggleFavorite = { onToggleFavorite(tpl.id) },
                                modifier = Modifier.width(152.dp),
                                imageHeight = 176.dp
                            )
                        }
                    }
                }
            }
        }

        // Recent Creations
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Recent Creations")
                if (recentJobs.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "Your studio awaits",
                        subtitle = "Pick a trending style or craft a custom prompt to see your creations here.",
                        actionText = "Create Now",
                        onAction = { onOpenCreateMode(GenerationType.TEXT_TO_IMAGE) }
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recentJobs.take(6), key = { it.id }) { job ->
                            GlassCard(
                                modifier = Modifier.width(138.dp),
                                onClick = { onOpenJob(job.id) },
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().height(146.dp)) {
                                    StyleoImage(
                                        uri = job.outputImageUri ?: job.inputImageUri,
                                        contentDescription = job.templateName,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(modifier = Modifier.align(Alignment.TopStart).padding(6.dp)) {
                                        StatusBadge(
                                            text = if (job.isPreviewPlaceholder && job.status == JobStatus.COMPLETED) "PREVIEW" else job.status.label,
                                            color = if (job.status == JobStatus.COMPLETED) SuccessEmerald else WarningAmber,
                                            containerColor = Color(0xCC110D20)
                                        )
                                    }
                                }
                                Text(
                                    text = job.templateName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotifications) {
        ModalBottomSheet(
            onDismissRequest = { showNotifications = false },
            containerColor = c.cardElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Notifications", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                if (notifications.isEmpty()) {
                    Text("You're all caught up.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                } else {
                    notifications.take(10).forEach { notif ->
                        GlassCard(
                            borderColor = if (notif.read) c.border else c.primary,
                            onClick = { onMarkNotificationRead(notif.id) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(notif.title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                    Text(formatTimestamp(notif.timestamp), style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                                }
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    GlassCard(
        modifier = modifier,
        backgroundColor = if (c.isDark) c.card else c.primaryContainer.copy(alpha = 0.45f),
        borderColor = c.border,
        shape = RoundedCornerShape(18.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = if (c.isDark) 0.24f else 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1)
        }
    }
}
