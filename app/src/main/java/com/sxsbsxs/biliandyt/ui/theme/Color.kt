package com.sxsbsxs.biliandyt.ui.theme

import androidx.compose.ui.graphics.Color

// Brand and Material color tokens.
val PrimaryLight = Color(0xFF0061A4)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFD7E8FF)
val SecondaryLight = Color(0xFF55545A)
val TertiaryLight = Color(0xFF62545A)
val SecondaryContainerLight = Color(0xFFF1E8EB)
val OnSecondaryContainerLight = Color(0xFF21191C)
val OnTertiaryContainerLight = Color(0xFF2B1D22)
val TertiaryContainerLight = Color(0xFFF7E5EA)
val BackgroundLight = Color(0xFFF5F7FA)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFF0F3F7)
val OutlineLight = Color(0xFF687482)
val OutlineVariantLight = Color(0xFFDCE3EB)

val PrimaryDark = Color(0xFF8FCBFF)
val OnPrimaryDark = Color(0xFF003258)
val PrimaryContainerDark = Color(0xFF004A77)
val SecondaryDark = Color(0xFFBBC7DB)
val TertiaryDark = Color(0xFFD7BDE4)
val SecondaryContainerDark = Color(0xFF34485A)
val OnSecondaryContainerDark = Color(0xFFD7E8F8)
val OnTertiaryContainerDark = Color(0xFFF0DDF8)
val TertiaryContainerDark = Color(0xFF4B3D55)
val BackgroundDark = Color(0xFF0B1016)
val SurfaceDark = Color(0xFF111820)
val SurfaceVariantDark = Color(0xFF1B2631)
val OutlineDark = Color(0xFF8996A4)
val OutlineVariantDark = Color(0xFF34414E)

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
