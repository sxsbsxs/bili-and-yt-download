package com.sxsbsxs.biliandyt.ui.theme

import androidx.compose.ui.graphics.Color

// Warm paper neutrals and one restrained technical blue. No source-brand colors
// are allowed to become the page or primary-action color.
val PrimaryLight = Color(0xFF2355D8)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFE5ECFD)
val OnPrimaryContainerLight = Color(0xFF0E2A6E)
val SecondaryLight = Color(0xFF565F6D)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFEBE8E0)
val OnSecondaryContainerLight = Color(0xFF20242B)
val TertiaryLight = Color(0xFF3F6377)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFDCEBF2)
val OnTertiaryContainerLight = Color(0xFF102B38)
val BackgroundLight = Color(0xFFF4F2EC)
val SurfaceLight = Color(0xFFFCFBF8)
val SurfaceVariantLight = Color(0xFFEDEAE2)
val OnSurfaceLight = Color(0xFF17181B)
val OnSurfaceVariantLight = Color(0xFF5C6068)
val OutlineLight = Color(0xFF85878D)
val OutlineVariantLight = Color(0xFFDDD9CF)
val ErrorLight = Color(0xFFB3261E)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFF9DEDC)
val OnErrorContainerLight = Color(0xFF410E0B)
val SurfaceDimLight = Color(0xFFE6E2D9)
val SurfaceBrightLight = Color(0xFFFCFBF8)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFF8F6F1)
val SurfaceContainerLight = Color(0xFFF2EFE8)
val SurfaceContainerHighLight = Color(0xFFEBE7DF)
val SurfaceContainerHighestLight = Color(0xFFE3DFD6)

// Graphite ink with warm, paper-white text — never pure blue-black.
val PrimaryDark = Color(0xFFA9C3FF)
val OnPrimaryDark = Color(0xFF0D2A68)
val PrimaryContainerDark = Color(0xFF1F3976)
val OnPrimaryContainerDark = Color(0xFFDCE7FF)
val SecondaryDark = Color(0xFFC2C7D0)
val OnSecondaryDark = Color(0xFF2A2F37)
val SecondaryContainerDark = Color(0xFF33373F)
val OnSecondaryContainerDark = Color(0xFFE0E2E7)
val TertiaryDark = Color(0xFFA9C9DA)
val OnTertiaryDark = Color(0xFF14313F)
val TertiaryContainerDark = Color(0xFF294A5C)
val OnTertiaryContainerDark = Color(0xFFCDE8F5)
val BackgroundDark = Color(0xFF0C0D0F)
val SurfaceDark = Color(0xFF141518)
val SurfaceVariantDark = Color(0xFF1D1F23)
val OnSurfaceDark = Color(0xFFF2EFE7)
val OnSurfaceVariantDark = Color(0xFFAEACA5)
val OutlineDark = Color(0xFF898780)
val OutlineVariantDark = Color(0xFF2F3137)
val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF8C1D18)
val OnErrorContainerDark = Color(0xFFFFDAD6)
val SurfaceDimDark = Color(0xFF0C0D0F)
val SurfaceBrightDark = Color(0xFF2D2F34)
val SurfaceContainerLowestDark = Color(0xFF090A0C)
val SurfaceContainerLowDark = Color(0xFF111214)
val SurfaceContainerDark = Color(0xFF17181B)
val SurfaceContainerHighDark = Color(0xFF1E2024)
val SurfaceContainerHighestDark = Color(0xFF26282D)

// Semantic state colors.
val SuccessLight = Color(0xFF246B4A)
val SuccessContainerLight = Color(0xFFD8EFE2)
val WarningLight = Color(0xFF8A560A)
val WarningContainerLight = Color(0xFFFBE7C6)
val InfoLight = Color(0xFF2355D8)
val InfoContainerLight = Color(0xFFE5ECFD)

val SuccessDark = Color(0xFF89D5AE)
val SuccessContainerDark = Color(0xFF1B4835)
val WarningDark = Color(0xFFFFC77D)
val WarningContainerDark = Color(0xFF553911)
val InfoDark = Color(0xFFA9C3FF)
val InfoContainerDark = Color(0xFF1F3976)

val OledBackground = Color(0xFF000000)
val OledSurface = Color(0xFF08090B)
val OledSurfaceVariant = Color(0xFF15171A)

// Fixed "ink" hero surfaces shared by both themes. These are product surfaces,
// not source-brand backgrounds: a quiet graphite stage for the primary task.
val Ink = Color(0xFF0D1117)
val InkRaised = Color(0xFF19212D)
val InkLine = Color(0xFF2B3545)
val InkText = Color(0xFFF6F3EB)
val InkMuted = Color(0xFFA7AEBC)
val InkBlue = Color(0xFF8FB2FF)
val InkBlueDeep = Color(0xFF2F5ED8)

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
val BrandCyan = Color(0xFF2355D8)
val AccentTeal = Color(0xFF0F7C78)
val AccentIndigo = Color(0xFF4F5FA8)
val BilibiliPink = Color(0xFFD45A82)
val BilibiliBlue = Color(0xFF3B8EDB)
val YouTubeRed = Color(0xFFC84B45)
