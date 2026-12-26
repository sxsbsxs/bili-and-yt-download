package com.sxsbsxs.biliandyt.ui.theme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// One bold sans-serif voice everywhere: headings are heavy, body copy stays
// medium weight so nothing reads as thin or hairline on a phone screen.
private val InterfaceSans = FontFamily.SansSerif

val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-0.6).sp),
    displayMedium = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.4).sp),
    displaySmall = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 29.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
    headlineLarge = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 29.sp, lineHeight = 35.sp, letterSpacing = (-0.35).sp),
    headlineMedium = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 25.sp, lineHeight = 31.sp, letterSpacing = (-0.25).sp),
    headlineSmall = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 21.sp, lineHeight = 27.sp, letterSpacing = (-0.15).sp),
    titleLarge = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 19.sp, lineHeight = 25.sp, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Medium,
        fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Medium,
        fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
        fontSize = 14.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp, lineHeight = 16.sp, letterSpacing = (0.1).sp),
    labelSmall = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp, lineHeight = 15.sp, letterSpacing = (0.1).sp)
)
val EditorialEyebrowStyle = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Bold,
    fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = (1.2).sp)
val ProgressNumberStyle = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold,
    fontSize = 11.5.sp, lineHeight = 15.sp, fontFeatureSettings = "tnum")