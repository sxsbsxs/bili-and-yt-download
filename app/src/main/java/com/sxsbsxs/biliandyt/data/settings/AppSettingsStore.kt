package com.sxsbsxs.biliandyt.data.settings
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
private val Context.appSettingsDataStore by preferencesDataStore(name="app_settings")
enum class ThemePreference{SYSTEM,LIGHT,DARK,OLED}
class AppSettingsStore(private val context:Context){
 val theme:Flow<ThemePreference> = context.appSettingsDataStore.data.map{p->runCatching{ThemePreference.valueOf(p[Keys.THEME]?:ThemePreference.SYSTEM.name)}.getOrDefault(ThemePreference.SYSTEM)}
 val dynamicColor:Flow<Boolean> = context.appSettingsDataStore.data.map{it[Keys.DYNAMIC_COLOR]?:true}
 val defaultQuality:Flow<String> = context.appSettingsDataStore.data.map{it[Keys.DEFAULT_QUALITY]?:"1080P"}
 suspend fun setTheme(value:ThemePreference){context.appSettingsDataStore.edit{it[Keys.THEME]=value.name}}
 suspend fun setDynamicColor(value:Boolean){context.appSettingsDataStore.edit{it[Keys.DYNAMIC_COLOR]=value}}
 suspend fun setDefaultQuality(value:String){val allowed=setOf("自动","8K · 4320P","4K · 2160P","1080P","720P","480P","360P");context.appSettingsDataStore.edit{it[Keys.DEFAULT_QUALITY]=value.takeIf{it in allowed}?: "1080P"}}
 private object Keys{val THEME=stringPreferencesKey("theme");val DYNAMIC_COLOR=booleanPreferencesKey("dynamic_color");val DEFAULT_QUALITY=stringPreferencesKey("default_quality")}
}
