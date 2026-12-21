package com.styleoai.app.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.styleoai.app.R
import com.styleoai.app.model.DailyTrendPoint
import com.styleoai.app.model.StyleTemplate
import com.styleoai.app.ui.theme.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun resolveDrawableRes(uri: String?): Int? = when (uri) {
    "res://img_tpl_cyberpunk" -> R.drawable.img_tpl_cyberpunk
    "res://img_tpl_editorial" -> R.drawable.img_tpl_editorial
    "res://img_tpl_fantasy" -> R.drawable.img_tpl_fantasy
    "res://img_hero_studio" -> R.drawable.img_hero_studio
    "res://styleo_icon_fg" -> R.drawable.styleo_icon_fg
    else -> null
}

/**
 * Custom vector StyleoAI "S" ribbon + sparkles logo mark matching both reference images.
 */
@Composable
fun StyleoBrandLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sPath = Path().apply {
            moveTo(w * 0.72f, h * 0.20f)
            cubicTo(w * 0.56f, h * 0.08f, w * 0.26f, h * 0.14f, w * 0.26f, h * 0.34f)
            cubicTo(w * 0.26f, h * 0.52f, w * 0.76f, h * 0.46f, w * 0.74f, h * 0.68f)
            cubicTo(w * 0.72f, h * 0.88f, w * 0.40f, h * 0.90f, w * 0.24f, h * 0.76f)
        }
        drawPath(
            path = sPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF9333EA), Color(0xFF6D28D9), Color(0xFF4F46E5)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            style = Stroke(width = w * 0.20f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Gloss highlight
        val highlight = Path().apply {
            moveTo(w * 0.66f, h * 0.21f)
            cubicTo(w * 0.52f, h * 0.13f, w * 0.33f, h * 0.18f, w * 0.31f, h * 0.31f)
        }
        drawPath(
            path = highlight,
            color = Color.White.copy(alpha = 0.38f),
            style = Stroke(width = w * 0.05f, cap = StrokeCap.Round)
        )

        fun drawSparkle(cx: Float, cy: Float, r: Float, color: Color) {
            val sp = Path().apply {
                moveTo(cx, cy - r)
                quadraticTo(cx, cy, cx + r, cy)
                quadraticTo(cx, cy, cx, cy + r)
                quadraticTo(cx, cy, cx - r, cy)
                quadraticTo(cx, cy, cx, cy - r)
                close()
            }
            drawPath(sp, color = color)
        }
        drawSparkle(w * 0.84f, h * 0.24f, w * 0.11f, Color(0xFFA855F7))
        drawSparkle(w * 0.16f, h * 0.66f, w * 0.09f, Color(0xFF7C3AED))
        drawCircle(Color(0xFFC084FC), radius = w * 0.032f, center = Offset(w * 0.20f, h * 0.26f))
    }
}

/**
 * Flowing layered lavender/violet bottom waves for Login & OTP screens.
 */
@Composable
fun WavyLoginBackdrop(
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    Canvas(modifier = modifier.fillMaxWidth().height(170.dp)) {
        val w = size.width
        val h = size.height

        val backWave = Path().apply {
            moveTo(0f, h * 0.45f)
            cubicTo(w * 0.28f, h * 0.05f, w * 0.62f, h * 0.78f, w, h * 0.30f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = backWave,
            brush = Brush.verticalGradient(
                colors = listOf(c.waveSecondary.copy(alpha = 0.65f), c.wavePrimary.copy(alpha = 0.45f))
            )
        )

        val frontWave = Path().apply {
            moveTo(0f, h * 0.62f)
            cubicTo(w * 0.35f, h * 0.92f, w * 0.68f, h * 0.24f, w, h * 0.56f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = frontWave,
            brush = Brush.horizontalGradient(
                colors = listOf(c.primary.copy(alpha = if (c.isDark) 0.48f else 0.52f), c.wavePrimary.copy(alpha = 0.75f), BrandVioletLight.copy(alpha = 0.50f))
            )
        )
    }
}

@Composable
fun StyleoImage(
    uri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val c = StyleoTheme.colors
    val resId = resolveDrawableRes(uri)
    when {
        resId != null -> Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
        !uri.isNullOrBlank() -> AsyncImage(
            model = uri,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
        else -> Box(
            modifier = modifier.background(c.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = contentDescription,
                tint = c.textTertiary,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
fun styleoTextFieldColors(): TextFieldColors {
    val c = StyleoTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.primary,
        unfocusedBorderColor = c.border,
        focusedContainerColor = c.surface,
        unfocusedContainerColor = c.surfaceVariant.copy(alpha = if (c.isDark) 0.7f else 0.55f),
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedPlaceholderColor = c.textTertiary,
        unfocusedPlaceholderColor = c.textTertiary,
        focusedLabelColor = c.primary,
        unfocusedLabelColor = c.textSecondary,
        cursorColor = c.primary
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Unspecified,
    backgroundColor: Color = Color.Unspecified,
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = StyleoTheme.colors
    val resolvedBg = if (backgroundColor == Color.Unspecified) c.card else backgroundColor
    val resolvedBorder = if (borderColor == Color.Unspecified) c.border else borderColor
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    val shadowMod = if (!c.isDark) {
        Modifier.shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = c.shadowColor,
            spotColor = c.shadowColor
        )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .then(shadowMod)
            .clip(shape)
            .then(clickMod),
        shape = shape,
        color = resolvedBg,
        border = BorderStroke(1.dp, resolvedBorder)
    ) {
        Column(content = content)
    }
}

@Composable
fun StyleoCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Unspecified,
    backgroundColor: Color = Color.Unspecified,
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = GlassCard(modifier, borderColor, backgroundColor, shape, onClick, content)

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    testTag: String? = null
) {
    val c = StyleoTheme.colors
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier
    val shape = RoundedCornerShape(16.dp)
    val shadowMod = if (enabled && !loading) {
        Modifier.shadow(
            elevation = if (c.isDark) 4.dp else 8.dp,
            shape = shape,
            ambientColor = BrandViolet.copy(alpha = 0.35f),
            spotColor = BrandViolet.copy(alpha = 0.35f)
        )
    } else Modifier

    Box(
        modifier = modifier
            .then(tagMod)
            .heightIn(min = 52.dp)
            .then(shadowMod)
            .clip(shape)
            .background(
                if (enabled && !loading) BrandGradientHorizontal
                else Brush.horizontalGradient(listOf(c.surfaceVariant, c.surfaceVariant))
            )
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color.White,
                strokeWidth = 2.5.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) Color.White else c.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) Color.White else c.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (trailingIcon != null) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = if (enabled) Color.White else c.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CreditPill(
    credits: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    Surface(
        modifier = modifier
            .testTag("credit_balance_pill")
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.primaryContainer)
                    .border(1.dp, c.borderStrong, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Credits",
                    tint = WarningAmber,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "$credits",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = c.onPrimaryContainer
                )
                Text(
                    text = "cr",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.primary
                )
            }
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FlameTrendingBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xD91A1228))
            .border(1.dp, BrandFlame.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalFireDepartment,
            contentDescription = "Trending",
            tint = BrandFlame,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = "Trending",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = Color.White
        )
    }
}

@Composable
fun FirebaseNoticeBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.infoContainer)
            .border(1.dp, c.info.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = "Notice",
            tint = c.info,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = c.textPrimary.copy(alpha = 0.9f)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.primary
                )
            }
        }
    }
}

@Composable
fun KpiCard(
    title: String,
    value: String,
    subtitle: String? = null,
    accent: Color = BrandViolet,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    containerTint: Color = Color.Unspecified
) {
    val c = StyleoTheme.colors
    val cardBg = if (containerTint != Color.Unspecified) containerTint else c.card
    GlassCard(
        modifier = modifier,
        backgroundColor = cardBg,
        borderColor = c.border,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = if (c.isDark) 0.22f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun TemplateCard(
    template: StyleTemplate,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    imageHeight: Dp = 200.dp
) {
    val c = StyleoTheme.colors
    GlassCard(
        modifier = modifier.testTag("template_card_${template.id}"),
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        borderColor = c.border
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(imageHeight)) {
            StyleoImage(
                uri = template.previewImageUri,
                contentDescription = template.name,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x28000000), Color.Transparent, Color(0xE60E0A1D))
                        )
                    )
            )
            // Top badges
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if (template.trending) {
                    FlameTrendingBadge()
                } else {
                    StatusBadge(
                        text = template.category,
                        color = Color.White,
                        containerColor = Color(0xB3191230)
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("fav_${template.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0x990D0A1A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite template",
                            tint = if (isFavorite) BrandPink else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            // Bottom title overlay
            Column(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = template.generationType.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD8D2F0)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${template.creditCost}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFDE68A)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Smooth cubic Bezier area/line chart matching Reference Images 1 & 2 Admin Revenue Overview.
 */
@Composable
fun SmoothAreaLineChart(
    points: List<DailyTrendPoint>,
    valueSelector: (DailyTrendPoint) -> Float,
    modifier: Modifier = Modifier,
    lineColor: Color = Color.Unspecified,
    peakFormatter: (Float) -> String = { it.toInt().toString() },
    chartHeight: Dp = 160.dp
) {
    val c = StyleoTheme.colors
    val strokeColor = if (lineColor == Color.Unspecified) c.primary else lineColor

    if (points.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().height(chartHeight), contentAlignment = Alignment.Center) {
            Text("No activity in this range yet", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
        }
        return
    }

    val values = points.map { valueSelector(it).coerceAtLeast(0f) }
    val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    val peakIdx = values.indexOfFirst { it == values.maxOrNull() }.coerceAtLeast(0)
    val peakValue = values[peakIdx]

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.fillMaxWidth().height(chartHeight)) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 24.dp, bottom = 6.dp, start = 6.dp, end = 6.dp)
            ) {
                val w = size.width
                val h = size.height
                val gridLines = 3
                for (g in 0..gridLines) {
                    val y = h * (g / gridLines.toFloat())
                    drawLine(
                        color = c.border.copy(alpha = 0.85f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                }

                val coords = values.mapIndexed { idx, v ->
                    val x = if (values.size == 1) w / 2f else (idx.toFloat() / (values.size - 1)) * w
                    val y = h - (v / maxVal) * (h * 0.88f)
                    Offset(x, y)
                }

                if (coords.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.size - 1) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val ctrlX = (p0.x + p1.x) / 2f
                            cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, h)
                        lineTo(coords.first().x, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(strokeColor.copy(alpha = if (c.isDark) 0.42f else 0.28f), strokeColor.copy(alpha = 0.02f))
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = strokeColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                coords.forEachIndexed { idx, pt ->
                    drawCircle(color = c.card, radius = if (idx == peakIdx) 6.dp.toPx() else 4.dp.toPx(), center = pt)
                    drawCircle(
                        color = strokeColor,
                        radius = if (idx == peakIdx) 4.dp.toPx() else 2.5.dp.toPx(),
                        center = pt
                    )
                }
            }

            // Peak callout pill in top right
            Surface(
                modifier = Modifier.align(Alignment.TopEnd),
                shape = RoundedCornerShape(999.dp),
                color = c.primaryContainer,
                border = BorderStroke(1.dp, c.borderStrong)
            ) {
                Text(
                    text = "Peak: ${peakFormatter(peakValue)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = c.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TrendBarChart(
    points: List<DailyTrendPoint>,
    valueSelector: (DailyTrendPoint) -> Float,
    barColor: Color = Color.Unspecified,
    secondaryColor: Color? = null,
    secondarySelector: ((DailyTrendPoint) -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    val primaryBar = if (barColor == Color.Unspecified) c.primary else barColor

    if (points.isEmpty()) {
        Box(modifier = modifier.height(140.dp), contentAlignment = Alignment.Center) {
            Text("No activity in this range yet", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
        }
        return
    }
    val maxVal = maxOf(
        points.maxOfOrNull { valueSelector(it) } ?: 1f,
        secondarySelector?.let { sel -> points.maxOfOrNull { sel(it) } ?: 0f } ?: 0f,
        1f
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(top = 8.dp)
        ) {
            val gridLines = 3
            for (g in 0..gridLines) {
                val y = size.height * (g / gridLines.toFloat())
                drawLine(
                    color = c.border.copy(alpha = 0.7f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }
            val slotWidth = size.width / points.size.toFloat()
            points.forEachIndexed { idx, pt ->
                val v1 = valueSelector(pt).coerceAtLeast(0f)
                val barWidth = if (secondarySelector != null) slotWidth * 0.28f else slotWidth * 0.46f
                val centerX = slotWidth * idx + slotWidth / 2f
                val h1 = (v1 / maxVal) * (size.height - 6.dp.toPx())
                drawRoundRect(
                    color = primaryBar,
                    topLeft = Offset(
                        x = if (secondarySelector != null) centerX - barWidth - 2.dp.toPx() else centerX - barWidth / 2f,
                        y = size.height - h1
                    ),
                    size = Size(barWidth, h1.coerceAtLeast(3.dp.toPx())),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                if (secondarySelector != null && secondaryColor != null) {
                    val v2 = secondarySelector(pt).coerceAtLeast(0f)
                    val h2 = (v2 / maxVal) * (size.height - 6.dp.toPx())
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(x = centerX + 2.dp.toPx(), y = size.height - h2),
                        size = Size(barWidth, h2.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun RatioDonutChart(
    slices: List<Triple<String, Float, Color>>,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    val total = slices.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(1f)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(stroke / 2f, stroke / 2f)
                if (slices.all { it.second <= 0f }) {
                    drawArc(
                        color = c.border,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                } else {
                    var start = -90f
                    slices.forEach { (_, value, color) ->
                        val sweep = (value / total) * 360f
                        if (sweep > 0f) {
                            drawArc(
                                color = color,
                                startAngle = start,
                                sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                            start += sweep
                        }
                    }
                }
            }
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = c.textPrimary,
                textAlign = TextAlign.Center
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            slices.forEach { (label, value, color) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = value.toInt().toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = c.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(c.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = c.primary, modifier = Modifier.size(28.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, textAlign = TextAlign.Center)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, textAlign = TextAlign.Center)
            if (actionText != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                GradientButton(text = actionText, onClick = onAction)
            }
        }
    }
}

@Composable
fun PulsingStudioLoader(label: String, modifier: Modifier = Modifier) {
    val c = StyleoTheme.colors
    val transition = rememberInfiniteTransition(label = "studio_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(BrandGradient)
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.fillMaxSize().clip(CircleShape).background(c.card),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Generating",
                    tint = c.primary.copy(alpha = alpha),
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            textAlign = TextAlign.Center
        )
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(0.75f).clip(CircleShape),
            color = c.primary,
            trackColor = c.primaryContainer
        )
    }
}

fun formatTimestamp(ms: Long): String {
    if (ms <= 0L) return "—"
    return SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(ms))
}

fun formatDateOnly(ms: Long?): String {
    if (ms == null || ms <= 0L) return "—"
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(ms))
}

fun formatInr(amount: Double): String = "₹${String.format(Locale.US, "%.2f", amount)}"

fun formatInrShort(amount: Double): String =
    when {
        amount >= 100000.0 -> "₹${String.format(Locale.US, "%.2fL", amount / 100000.0)}"
        amount >= 1000.0 -> "₹${String.format(Locale.US, "%.1fk", amount / 1000.0)}"
        else -> "₹${amount.toInt()}"
    }

fun shareGeneratedImage(context: Context, uriString: String?, title: String) {
    try {
        val shareUri: Uri? = when {
            resolveDrawableRes(uriString) != null -> {
                val resId = resolveDrawableRes(uriString)!!
                val bmp = BitmapFactory.decodeResource(context.resources, resId)
                val dir = File(context.cacheDir, "images").apply { mkdirs() }
                val file = File(dir, "styleoai_share_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            !uriString.isNullOrBlank() -> Uri.parse(uriString)
            else -> null
        }
        if (shareUri == null) {
            Toast.makeText(context, "No image available to share.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_TEXT, "$title — Created with StyleoAI")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Creation"))
    } catch (e: Exception) {
        Toast.makeText(context, "Unable to share image: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

fun saveImageToCacheWithFeedback(context: Context, uriString: String?, title: String) {
    try {
        val resId = resolveDrawableRes(uriString)
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "styleoai_${title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "_")}_${System.currentTimeMillis()}.jpg")
        if (resId != null) {
            val bmp = BitmapFactory.decodeResource(context.resources, resId)
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            Toast.makeText(context, "Saved snapshot (${file.name})", Toast.LENGTH_SHORT).show()
        } else if (!uriString.isNullOrBlank()) {
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            }
            Toast.makeText(context, "Saved snapshot (${file.name})", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "No image to save.", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Save failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

fun shareReportFile(context: Context, file: File, mimeType: String) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Report"))
    } catch (e: Exception) {
        Toast.makeText(context, "Export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}
