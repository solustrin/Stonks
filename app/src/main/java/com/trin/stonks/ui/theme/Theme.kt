package com.trin.stonks.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private fun buildLightColorScheme(accent: StonksAccentTheme): ColorScheme = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.lightPrimaryContainer,
    onPrimaryContainer = accent.lightOnPrimaryContainer,
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightOnSurface,
    tertiary = Color(0xFF2563EB),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B)
)

private fun buildDarkColorScheme(accent: StonksAccentTheme): ColorScheme = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = accent.darkOnPrimary,
    primaryContainer = accent.darkPrimaryContainer,
    onPrimaryContainer = accent.darkOnPrimaryContainer,
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    tertiary = Color(0xFF60A5FA),
    onTertiary = Color(0xFF0C1A36),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF2B0A0A),
    errorContainer = Color(0xFF3B181B),
    onErrorContainer = Color(0xFFFCA5A5)
)

private val StonksShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

val LocalCurrencySymbol = staticCompositionLocalOf { "RM" }
val LocalAccentTheme = staticCompositionLocalOf { StonksAccentTheme.EMERALD }

object StonksThemeTokens {
    val colors: StonksSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalStonksColors.current

    val currencySymbol: String
        @Composable
        @ReadOnlyComposable
        get() = LocalCurrencySymbol.current

    val accentTheme: StonksAccentTheme
        @Composable
        @ReadOnlyComposable
        get() = LocalAccentTheme.current
}

@Composable
fun StonksTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    currencySymbol: String = "RM",
    accentTheme: StonksAccentTheme = StonksAccentTheme.EMERALD,
    content: @Composable () -> Unit
) {
    val targetScheme = if (darkTheme) buildDarkColorScheme(accentTheme) else buildLightColorScheme(accentTheme)
    val semanticColors = if (darkTheme) DarkStonksColors else LightStonksColors

    val animSpec = tween<Color>(durationMillis = 280)
    val bg by animateColorAsState(targetScheme.background, animSpec, label = "theme_bg")
    val surface by animateColorAsState(targetScheme.surface, animSpec, label = "theme_surface")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, animSpec, label = "theme_surface_var")
    val onBg by animateColorAsState(targetScheme.onBackground, animSpec, label = "theme_on_bg")
    val onSurface by animateColorAsState(targetScheme.onSurface, animSpec, label = "theme_on_surface")
    val primary by animateColorAsState(targetScheme.primary, animSpec, label = "theme_primary")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, animSpec, label = "theme_primary_container")
    val onPrimaryContainer by animateColorAsState(targetScheme.onPrimaryContainer, animSpec, label = "theme_on_primary_container")

    val colorScheme = targetScheme.copy(
        primary = primary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        background = bg,
        surface = surface,
        surfaceVariant = surfaceVariant,
        onBackground = onBg,
        onSurface = onSurface
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = targetScheme.surface.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = targetScheme.background.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalStonksColors provides semanticColors,
        LocalCurrencySymbol provides currencySymbol,
        LocalAccentTheme provides accentTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StonksTypography,
            shapes = StonksShapes,
            content = content
        )
    }
}
