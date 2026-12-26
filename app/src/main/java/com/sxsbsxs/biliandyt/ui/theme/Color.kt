package com.sxsbsxs.biliandyt.ui.theme

import androidx.compose.ui.graphics.Color

// Light palette: cool neutral paper with a restrained technical blue.
val PrimaryLight = Color(0xFF145E9E)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFD9EAFB)
val OnPrimaryContainerLight = Color(0xFF0A2E4D)
val SecondaryLight = Color(0xFF4F5F70)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFE4EBF2)
val OnSecondaryContainerLight = Color(0xFF17232F)
val TertiaryLight = Color(0xFF3D6478)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFD8EBF5)
val OnTertiaryContainerLight = Color(0xFF102A37)
val BackgroundLight = Color(0xFFF4F6F9)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFEEF2F6)
val OnSurfaceLight = Color(0xFF171C22)
val OnSurfaceVariantLight = Color(0xFF47535F)
val OutlineLight = Color(0xFF73808D)
val OutlineVariantLight = Color(0xFFD6DEE7)
val ErrorLight = Color(0xFFB3261E)
val ErrorContainerLight = Color(0xFFF9DEDC)

// Dark palette: ink surfaces with soft blue highlights.
val PrimaryDark = Color(0xFF9FC8FF)
val OnPrimaryDark = Color(0xFF003258)
val PrimaryContainerDark = Color(0xFF15486F)
val OnPrimaryContainerDark = Color(0xFFD3E6FF)
val SecondaryDark = Color(0xFFBCC8D6)
val OnSecondaryDark = Color(0xFF27323D)
val SecondaryContainerDark = Color(0xFF35424F)
val OnSecondaryContainerDark = Color(0xFFDDE6F0)
val TertiaryDark = Color(0xFFA8CEDF)
val OnTertiaryDark = Color(0xFF103543)
val TertiaryContainerDark = Color(0xFF274C5C)
val OnTertiaryContainerDark = Color(0xFFCDE9F5)
val BackgroundDark = Color(0xFF0F1318)
val SurfaceDark = Color(0xFF151A20)
val SurfaceVariantDark = Color(0xFF1F262E)
val OnSurfaceDark = Color(0xFFE2E7ED)
val OnSurfaceVariantDark = Color(0xFFB8C3CF)
val OutlineDark = Color(0xFF8793A1)
val OutlineVariantDark = Color(0xFF34404D)
val ErrorDark = Color(0xFFFFB4AB)
val ErrorContainerDark = Color(0xFF690005)

val SuccessLight = Color(0xFF26734A)
val SuccessContainerLight = Color(0xFFD5F0E0)
val WarningLight = Color(0xFF9A5B00)
val WarningContainerLight = Color(0xFFFFE3BF)
val InfoLight = Color(0xFF145E9E)
val InfoContainerLight = Color(0xFFD9EAFB)

val SuccessDark = Color(0xFF8BD6AC)
val SuccessContainerDark = Color(0xFF1B4833)
val WarningDark = Color(0xFFFFC078)
val WarningContainerDark = Color(0xFF573A12)
val InfoDark = Color(0xFF9FC8FF)
val InfoContainerDark = Color(0xFF15486F)

val OledBackground = Color(0xFF050607)
val OledSurface = Color(0xFF0B0E12)
val OledSurfaceVariant = Color(0xFF151A20)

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

// Accent identifiers remain available for user-selectable overrides.
val BrandCyan = Color(0xFF145E9E)
val AccentTeal = Color(0xFF0F7C78)
val AccentIndigo = Color(0xFF4F5FA8)
val BilibiliPink = Color(0xFFD45A82)
val BilibiliBlue = Color(0xFF3B8EDB)
val YouTubeRed = Color(0xFFC84B45)
