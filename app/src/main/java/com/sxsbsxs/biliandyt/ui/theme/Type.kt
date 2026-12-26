package com.sxsbsxs.biliandyt.ui.theme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val EditorialSerif = FontFamily.Serif
private val InterfaceSans = FontFamily.SansSerif

val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = EditorialSerif, fontWeight = FontWeight.Bold,
        fontSize = 40.sp, lineHeight = 47.sp, letterSpacing = (-0.6).sp),
    displayMedium = TextStyle(fontFamily = EditorialSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 33.sp, lineHeight = 40.sp, letterSpacing = (-0.4).sp),
    displaySmall = TextStyle(fontFamily = EditorialSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 29.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
    headlineLarge = TextStyle(fontFamily = EditorialSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp, lineHeight = 37.sp, letterSpacing = (-0.35).sp),
    headlineMedium = TextStyle(fontFamily = EditorialSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp, lineHeight = 33.sp, letterSpacing = (-0.25).sp),
    headlineSmall = TextStyle(fontFamily = EditorialSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 29.sp, letterSpacing = (-0.15).sp),
    titleLarge = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp, lineHeight = 25.sp, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = (0.1).sp),
    labelSmall = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = (0.25).sp)
)
val EditorialEyebrowStyle = TextStyle(fontFamily = InterfaceSans, fontWeight = FontWeight.SemiBold,
    fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = (1.8).sp)
val ProgressNumberStyle = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp, lineHeight = 15.sp, fontFeatureSettings = "tnum")
