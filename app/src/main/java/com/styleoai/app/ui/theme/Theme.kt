package com.styleoai.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.styleoai.app.model.AppThemeMode

private val StyleoLightColorScheme = lightColorScheme(
    primary = LightStyleoColors.primary,
    onPrimary = Color.White,
    primaryContainer = LightStyleoColors.primaryContainer,
    onPrimaryContainer = LightStyleoColors.onPrimaryContainer,
    secondary = LightStyleoColors.secondary,
    onSecondary = Color.White,
    secondaryContainer = LightStyleoColors.secondaryContainer,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = BrandPink,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCE7F3),
    onTertiaryContainer = Color(0xFF831843),
    background = LightStyleoColors.background,
    onBackground = LightStyleoColors.textPrimary,
    surface = LightStyleoColors.surface,
    onSurface = LightStyleoColors.textPrimary,
    surfaceVariant = LightStyleoColors.surfaceVariant,
    onSurfaceVariant = LightStyleoColors.textSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCFBFF),
    surfaceContainer = LightStyleoColors.card,
    surfaceContainerHigh = LightStyleoColors.cardElevated,
    surfaceContainerHighest = LightStyleoColors.surfaceVariant,
    outline = LightStyleoColors.border,
    outlineVariant = Color(0xFFEEEAF9),
    error = LightStyleoColors.error,
    onError = Color.White,
    errorContainer = LightStyleoColors.errorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val StyleoDarkColorScheme = darkColorScheme(
    primary = DarkStyleoColors.primary,
    onPrimary = Color.White,
    primaryContainer = DarkStyleoColors.primaryContainer,
    onPrimaryContainer = DarkStyleoColors.onPrimaryContainer,
    secondary = DarkStyleoColors.secondary,
    onSecondary = Color(0xFF042030),
    secondaryContainer = DarkStyleoColors.secondaryContainer,
    onSecondaryContainer = Color(0xFFCCF0FF),
    tertiary = BrandPink,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF42122B),
    onTertiaryContainer = Color(0xFFFCE7F3),
    background = DarkStyleoColors.background,
    onBackground = DarkStyleoColors.textPrimary,
    surface = DarkStyleoColors.surface,
    onSurface = DarkStyleoColors.textPrimary,
    surfaceVariant = DarkStyleoColors.surfaceVariant,
    onSurfaceVariant = DarkStyleoColors.textSecondary,
    surfaceContainerLowest = Color(0xFF080712),
    surfaceContainerLow = DarkStyleoColors.surface,
    surfaceContainer = DarkStyleoColors.card,
    surfaceContainerHigh = DarkStyleoColors.cardElevated,
    surfaceContainerHighest = Color(0xFF28224A),
    outline = DarkStyleoColors.border,
    outlineVariant = Color(0xFF211C3B),
    error = DarkStyleoColors.error,
    onError = Color.White,
    errorContainer = DarkStyleoColors.errorContainer,
    onErrorContainer = Color(0xFFFECACA)
)

val StyleoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Centralized accessor for adaptive StyleoAI design tokens in every Composable. */
object StyleoTheme {
    val colors: StyleoColors
        @Composable
        @ReadOnlyComposable
        get() = LocalStyleoColors.current
}

@Composable
fun StyleoAITheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (isDark) DarkStyleoColors else LightStyleoColors
    val colorScheme = if (isDark) StyleoDarkColorScheme else StyleoLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalStyleoColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StyleoTypography,
            shapes = StyleoShapes,
            content = content
        )
    }
}
