package com.styleoai.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Shared Brand Accents (consistent purple/violet identity across Light & Dark)
val BrandViolet = Color(0xFF7C3AED)
val BrandPurple = Color(0xFF6D28D9)
val BrandVioletLight = Color(0xFF9333EA)
val BrandIndigo = Color(0xFF6366F1)
val BrandCyan = Color(0xFF0EA5E9)
val BrandPink = Color(0xFFEC4899)
val BrandFlame = Color(0xFFF97316)

// Semantic Status Colors
val SuccessEmerald = Color(0xFF10B981)
val WarningAmber = Color(0xFFF59E0B)
val ErrorCoral = Color(0xFFEF4444)
val InfoSky = Color(0xFF0284C7)

// Shared Gradients
val BrandGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF6D28D9), Color(0xFF7C3AED), Color(0xFF9333EA))
)
val BrandGradientHorizontal = Brush.horizontalGradient(
    colors = listOf(Color(0xFF6D28D9), Color(0xFF7C3AED), Color(0xFFA855F7))
)
val BrandHeroGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF5B21B6), Color(0xFF7C3AED), Color(0xFFC026D3))
)
val CreditCardGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF6D28D9), Color(0xFF7C3AED), Color(0xFF9333EA))
)

@Immutable
data class StyleoColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val primary: Color,
    val primarySoft: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val navBarBg: Color,
    val sidebarBg: Color,
    val wavePrimary: Color,
    val waveSecondary: Color,
    val shadowColor: Color
)

/**
 * Intentionally crafted Light Theme — crisp white & soft lavender surfaces,
 * subtle violet borders, dark ink typography, matching Reference Images 1 & 2.
 */
val LightStyleoColors = StyleoColors(
    isDark = false,
    background = Color(0xFFF6F4FD),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEEAFD),
    card = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFFAF8FF),
    border = Color(0xFFE6DFFA),
    borderStrong = Color(0xFFCDBDF7),
    textPrimary = Color(0xFF15122B),
    textSecondary = Color(0xFF5A5378),
    textTertiary = Color(0xFF8A83A8),
    primary = Color(0xFF6D28D9),
    primarySoft = Color(0xFF7C3AED),
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF4C1D95),
    secondary = Color(0xFF2563EB),
    secondaryContainer = Color(0xFFE0ECFF),
    success = Color(0xFF059669),
    successContainer = Color(0xFFDFF7EE),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
    info = Color(0xFF0284C7),
    infoContainer = Color(0xFFE0F2FE),
    navBarBg = Color(0xFFFFFFFF),
    sidebarBg = Color(0xFF161329),
    wavePrimary = Color(0xFFB794F4),
    waveSecondary = Color(0xFFD8CBFF),
    shadowColor = Color(0x185B21B6)
)

/**
 * Intentionally crafted Dark Theme — deep obsidian-navy surfaces,
 * elevated dark violet cards, vivid purple accents, high-contrast typography.
 */
val DarkStyleoColors = StyleoColors(
    isDark = true,
    background = Color(0xFF0B0A18),
    surface = Color(0xFF121024),
    surfaceVariant = Color(0xFF1C1836),
    card = Color(0xFF16132B),
    cardElevated = Color(0xFF201B3D),
    border = Color(0xFF2B254D),
    borderStrong = Color(0xFF493D82),
    textPrimary = Color(0xFFF7F5FF),
    textSecondary = Color(0xFFB5AFD4),
    textTertiary = Color(0xFF7C759E),
    primary = Color(0xFF8B5CF6),
    primarySoft = Color(0xFFA78BFA),
    primaryContainer = Color(0xFF2C1D59),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFF38BDF8),
    secondaryContainer = Color(0xFF0D2D42),
    success = Color(0xFF10B981),
    successContainer = Color(0xFF0B2E24),
    warning = Color(0xFFF59E0B),
    warningContainer = Color(0xFF2F2309),
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF3A1419),
    info = Color(0xFF38BDF8),
    infoContainer = Color(0xFF0D2538),
    navBarBg = Color(0xFF121024),
    sidebarBg = Color(0xFF0F0D20),
    wavePrimary = Color(0xFF4C1D95),
    waveSecondary = Color(0xFF2E1065),
    shadowColor = Color(0x40000000)
)

val LocalStyleoColors = staticCompositionLocalOf { LightStyleoColors }
