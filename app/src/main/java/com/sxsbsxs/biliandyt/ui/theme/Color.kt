package com.sxsbsxs.biliandyt.ui.theme

import androidx.compose.ui.graphics.Color

// Brand and Material color tokens.
val PrimaryLight = Color(0xFF0061A4)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFD7E8FF)
val OnPrimaryContainerLight = Color(0xFF001D33)
val SecondaryLight = Color(0xFF535B64)
val OnSecondaryLight = Color(0xFFFFFFFF)
val TertiaryLight = Color(0xFF4A5C6E)
val SecondaryContainerLight = Color(0xFFE4EAF0)
val OnSecondaryContainerLight = Color(0xFF1E252C)
val OnTertiaryContainerLight = Color(0xFF142330)
val TertiaryContainerLight = Color(0xFFE1E8F0)
val OnSurfaceLight = Color(0xFF191C20)
val OnSurfaceVariantLight = Color(0xFF434A52)
val BackgroundLight = Color(0xFFF5F7FA)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFF0F3F7)
val OutlineLight = Color(0xFF687482)
val OutlineVariantLight = Color(0xFFDCE3EB)

val PrimaryDark = Color(0xFF9CCAFF)
val OnPrimaryDark = Color(0xFF003258)
val PrimaryContainerDark = Color(0xFF1F4A70)
val OnPrimaryContainerDark = Color(0xFFD6E8FF)
val SecondaryDark = Color(0xFFC1C7CE)
val OnSecondaryDark = Color(0xFF2B3137)
val TertiaryDark = Color(0xFFB9C8DA)
val OnTertiaryDark = Color(0xFF243240)
val SecondaryContainerDark = Color(0xFF333A40)
val OnSecondaryContainerDark = Color(0xFFDDE3EA)
val OnTertiaryContainerDark = Color(0xFFD5E3F5)
val TertiaryContainerDark = Color(0xFF3A4857)
val OnSurfaceDark = Color(0xFFE2E6EC)
val OnSurfaceVariantDark = Color(0xFFBEC6CF)
val BackgroundDark = Color(0xFF111418)
val SurfaceDark = Color(0xFF191C20)
val SurfaceVariantDark = Color(0xFF252A30)
val OutlineDark = Color(0xFF89929C)
val OutlineVariantDark = Color(0xFF3A424A)

val SuccessLight = Color(0xFF2E7D32)
val SuccessContainerLight = Color(0xFFC8E6C9)
val WarningLight = Color(0xFFED6C02)
val WarningContainerLight = Color(0xFFFFE0B2)
val ErrorLight = Color(0xFFBA1A1A)
val ErrorContainerLight = Color(0xFFFFDAD6)
val InfoLight = Color(0xFF0288D1)
val InfoContainerLight = Color(0xFFB3E5FC)

val SuccessDark = Color(0xFF81C784)
val SuccessContainerDark = Color(0xFF1B5E20)
val WarningDark = Color(0xFFFFB74D)
val WarningContainerDark = Color(0xFF663C00)
val ErrorDark = Color(0xFFFFB4AB)
val ErrorContainerDark = Color(0xFF93000A)
val InfoDark = Color(0xFF4FC3F7)
val InfoContainerDark = Color(0xFF01579B)

val OledBackground = Color(0xFF000000)
val OledSurface = Color(0xFF0A0A0A)
val OledSurfaceVariant = Color(0xFF161616)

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

// Brand-only site identifiers; never use these as large surface fills.
val BrandCyan = Color(0xFF0061A4)
val AccentTeal = Color(0xFF007C91)
val AccentIndigo = Color(0xFF6750A4)
val BilibiliPink = Color(0xFF0061A4)
val BilibiliBlue = Color(0xFF8FCBFF)
val YouTubeRed = Color(0xFF0061A4)
