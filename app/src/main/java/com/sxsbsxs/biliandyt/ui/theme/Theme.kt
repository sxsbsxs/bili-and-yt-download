package com.sxsbsxs.biliandyt.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

enum class AppThemeMode { SYSTEM, LIGHT, DARK, OLED }
private val LightColors = lightColorScheme(
    primary = PrimaryLight, onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight, onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight, onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight, onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight, onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight, onTertiaryContainer = OnTertiaryContainerLight,
    background = BackgroundLight, onBackground = OnSurfaceLight,
    surface = SurfaceLight, onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight, onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight, outlineVariant = OutlineVariantLight,
    error = ErrorLight, errorContainer = ErrorContainerLight
)
private val DarkColors = darkColorScheme(
    primary = PrimaryDark, onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark, onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark, onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark, onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark, onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark, onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark, onBackground = OnSurfaceDark,
    surface = SurfaceDark, onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark, onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark, outlineVariant = OutlineVariantDark,
    error = ErrorDark, errorContainer = ErrorContainerDark
)
val LocalDownloadColors = staticCompositionLocalOf { LightDownloadColors }

@Composable
fun BiliAndYtTheme(
    mode: AppThemeMode = AppThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    accentOverride: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (mode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.OLED -> true
    }
    val dynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && mode != AppThemeMode.OLED
    val base = when {
        dynamic && dark -> dynamicDarkColorScheme(context)
        dynamic -> dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    val oled = mode == AppThemeMode.OLED
    val surface = if (oled) OledSurface else base.surface
    val background = if (oled) OledBackground else base.background
    val surfaceVariant = if (oled) OledSurfaceVariant else base.surfaceVariant
    // Wallpaper-based dynamic color owns the palette, so a saved accent must not override it.
    val accent = accentOverride?.takeUnless { dynamic }
    val primary = accent?.let { readableAccent(it, surface, dark) } ?: base.primary
    val onPrimary = accent?.let { bestOnColor(primary) } ?: base.onPrimary
    val primaryContainer = accent?.let { lerp(surface, primary, if (dark) .34f else .16f) } ?: base.primaryContainer
    val onPrimaryContainer = accent?.let { if (dark) Color(0xFFEAF2FF) else Color(0xFF0B1F33) } ?: base.onPrimaryContainer
    val scheme = base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        background = background,
        onBackground = if (oled) OnSurfaceDark else base.onBackground,
        surface = surface,
        onSurface = if (oled) OnSurfaceDark else base.onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = if (oled) OnSurfaceVariantDark else base.onSurfaceVariant
    )
    CompositionLocalProvider(LocalDownloadColors provides if (dark) DarkDownloadColors else LightDownloadColors) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

private fun readableAccent(accent: Color, surface: Color, dark: Boolean): Color {
    var color = accent
    repeat(8) {
        if (contrastRatio(color, surface) >= 3f) return color
        color = if (dark) lerp(color, Color.White, .2f) else lerp(color, Color.Black, .2f)
    }
    return color
}

private fun bestOnColor(background: Color): Color {
    val light = Color.White
    val dark = Color(0xFF0B1F33)
    return if (contrastRatio(light, background) >= contrastRatio(dark, background)) light else dark
}

private fun contrastRatio(first: Color, second: Color): Float {
    val a = first.luminance() + .05f
    val b = second.luminance() + .05f
    return if (a > b) a / b else b / a
}
