package com.sxsbsxs.biliandyt.ui.theme

import androidx.compose.ui.graphics.Color

// One unified rose palette drives every screen, card, pill and button.
// Surfaces are softly pink-tinted neutrals; the accent is a single rose that
// also serves as the default "brand" colour. Source-brand colours never become
// page backgrounds or primary actions.

// ---------- Light ----------
val PrimaryLight = Color(0xFFCC3366)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFFFD9E3)
val OnPrimaryContainerLight = Color(0xFF3E0018)
val SecondaryLight = Color(0xFF7A5660)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFF9DDE4)
val OnSecondaryContainerLight = Color(0xFF2E141B)
val TertiaryLight = Color(0xFF7A5A8E)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFEFDDF7)
val OnTertiaryContainerLight = Color(0xFF2C1138)
val BackgroundLight = Color(0xFFFFF5F7)
val SurfaceLight = Color(0xFFFFFBFB)
val SurfaceVariantLight = Color(0xFFF4E2E7)
val OnSurfaceLight = Color(0xFF1F1A1C)
val OnSurfaceVariantLight = Color(0xFF6F6267)
val OutlineLight = Color(0xFF8C7A80)
val OutlineVariantLight = Color(0xFFE8D5DA)
val ErrorLight = Color(0xFFBA1A1A)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFFDAD6)
val OnErrorContainerLight = Color(0xFF410002)
val SurfaceDimLight = Color(0xFFEEDADE)
val SurfaceBrightLight = Color(0xFFFFFBFB)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFFFFAFA)
val SurfaceContainerLight = Color(0xFFFCEEF1)
val SurfaceContainerHighLight = Color(0xFFF7E5E9)
val SurfaceContainerHighestLight = Color(0xFFF2DCE1)

// ---------- Dark ----------
val PrimaryDark = Color(0xFFFFB1C8)
val OnPrimaryDark = Color(0xFF66002C)
val PrimaryContainerDark = Color(0xFF8A2549)
val OnPrimaryContainerDark = Color(0xFFFFD9E3)
val SecondaryDark = Color(0xFFE6BDC6)
val OnSecondaryDark = Color(0xFF442931)
val SecondaryContainerDark = Color(0xFF5D3F48)
val OnSecondaryContainerDark = Color(0xFFFFD9E3)
val TertiaryDark = Color(0xFFD9BEEB)
val OnTertiaryDark = Color(0xFF3F294D)
val TertiaryContainerDark = Color(0xFF573F65)
val OnTertiaryContainerDark = Color(0xFFF3DBFF)
val BackgroundDark = Color(0xFF161114)
val SurfaceDark = Color(0xFF1D1619)
val SurfaceVariantDark = Color(0xFF352930)
val OnSurfaceDark = Color(0xFFF7E9ED)
val OnSurfaceVariantDark = Color(0xFFD6C2C8)
val OutlineDark = Color(0xFF9E858C)
val OutlineVariantDark = Color(0xFF4A363D)
val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF93000A)
val OnErrorContainerDark = Color(0xFFFFDAD6)
val SurfaceDimDark = Color(0xFF161114)
val SurfaceBrightDark = Color(0xFF3E3036)
val SurfaceContainerLowestDark = Color(0xFF110C0F)
val SurfaceContainerLowDark = Color(0xFF20181C)
val SurfaceContainerDark = Color(0xFF261E22)
val SurfaceContainerHighDark = Color(0xFF31272C)
val SurfaceContainerHighestDark = Color(0xFF3C3137)

// ---------- Semantic state colours ----------
val SuccessLight = Color(0xFF1E7A52)
val SuccessContainerLight = Color(0xFFD3F2E1)
val WarningLight = Color(0xFF935B00)
val WarningContainerLight = Color(0xFFFFE3BA)
val InfoLight = Color(0xFFCC3366)
val InfoContainerLight = Color(0xFFFFD9E3)

val SuccessDark = Color(0xFF7FD8AC)
val SuccessContainerDark = Color(0xFF11402E)
val WarningDark = Color(0xFFFFC278)
val WarningContainerDark = Color(0xFF55370A)
val InfoDark = Color(0xFFFFB1C8)
val InfoContainerDark = Color(0xFF8A2549)

val OledBackground = Color(0xFF000000)
val OledSurface = Color(0xFF0B0809)
val OledSurfaceVariant = Color(0xFF1E1519)

// Neutral "ink" tokens kept for API compatibility; screens now use the theme scheme.
val Ink = SurfaceDark
val InkRaised = SurfaceContainerDark
val InkLine = OutlineVariantDark
val InkText = OnSurfaceDark
val InkMuted = OnSurfaceVariantDark
val InkBlue = PrimaryDark
val InkBlueDeep = PrimaryDark

data class DownloadSemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val info: Color,
    val infoContainer: Color
)

val LightDownloadColors = DownloadSemanticColors(
    SuccessLight, SuccessContainerLight,
    WarningLight, WarningContainerLight,
    ErrorLight, ErrorContainerLight,
    InfoLight, InfoContainerLight
)

val DarkDownloadColors = DownloadSemanticColors(
    SuccessDark, SuccessContainerDark,
    WarningDark, WarningContainerDark,
    ErrorDark, ErrorContainerDark,
    InfoDark, InfoContainerDark
)

// ---------- Selectable accent overrides ----------
// The default (no override) is the rose primary above.
val AccentRose = Color(0xFFCC3366)
val AccentSakura = Color(0xFFEC5F8E)
val AccentCoral = Color(0xFFE05252)
val AccentAmber = Color(0xFFE68A00)
val AccentForest = Color(0xFF2E7D32)
val AccentTeal = Color(0xFF0F9D8A)
val AccentSky = Color(0xFF3B8EDB)
val AccentIndigo = Color(0xFF4F5FA8)
val AccentViolet = Color(0xFF8B5CF6)

// Legacy aliases retained for older stored preferences.
val BrandCyan = PrimaryLight
val BilibiliPink = AccentRose
val BilibiliBlue = AccentSky
val YouTubeRed = AccentCoral