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
import androidx.compose.ui.platform.LocalContext

enum class AppThemeMode { SYSTEM, LIGHT, DARK, OLED }
private val LightColors = lightColorScheme(primary=PrimaryLight,onPrimary=OnPrimaryLight,primaryContainer=PrimaryContainerLight,secondary=SecondaryLight,tertiary=TertiaryLight,background=SurfaceLight,surface=SurfaceLight,surfaceVariant=SurfaceVariantLight,outline=OutlineLight,outlineVariant=OutlineVariantLight,error=ErrorLight,errorContainer=ErrorContainerLight,secondaryContainer=Color(0xFFDCE3F0),onSecondaryContainer=Color(0xFF151C25),onTertiaryContainer=Color(0xFF24152F))
private val DarkColors = darkColorScheme(primary=PrimaryDark,onPrimary=OnPrimaryDark,primaryContainer=PrimaryContainerDark,secondary=SecondaryDark,tertiary=TertiaryDark,background=SurfaceDark,surface=SurfaceDark,surfaceVariant=SurfaceVariantDark,outline=OutlineDark,outlineVariant=OutlineVariantDark,error=ErrorDark,errorContainer=ErrorContainerDark,secondaryContainer=Color(0xFF34485A),onSecondaryContainer=Color(0xFFD7E8F8),onTertiaryContainer=Color(0xFFF0DDF8))
val LocalDownloadColors = staticCompositionLocalOf { LightDownloadColors }

@Composable
fun BiliAndYtTheme(mode:AppThemeMode=AppThemeMode.SYSTEM,dynamicColor:Boolean=true,accentOverride:Color?=null,content:@Composable ()->Unit) {
 val context=LocalContext.current
 val systemDark=isSystemInDarkTheme()
 val dark=when(mode){AppThemeMode.SYSTEM->systemDark;AppThemeMode.LIGHT->false;AppThemeMode.DARK,AppThemeMode.OLED->true}
 val dynamic=dynamicColor && Build.VERSION.SDK_INT>=Build.VERSION_CODES.S && mode!=AppThemeMode.OLED
 val base=when {dynamic && dark->dynamicDarkColorScheme(context);dynamic->dynamicLightColorScheme(context);dark->DarkColors;else->LightColors}
 val primary=accentOverride?:base.primary
 val scheme=base.copy(primary=primary,primaryContainer=if(accentOverride!=null) primary.copy(alpha=.18f) else base.primaryContainer,background=if(mode==AppThemeMode.OLED) OledBackground else base.background,surface=if(mode==AppThemeMode.OLED) OledSurface else base.surface,surfaceVariant=if(mode==AppThemeMode.OLED) OledSurfaceVariant else base.surfaceVariant)
 CompositionLocalProvider(LocalDownloadColors provides if(dark) DarkDownloadColors else LightDownloadColors) { MaterialTheme(colorScheme=scheme,typography=AppTypography,shapes=AppShapes,content=content) }
}
