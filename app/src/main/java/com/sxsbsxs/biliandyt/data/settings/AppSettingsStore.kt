package com.sxsbsxs.biliandyt.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsDataStore by preferencesDataStore(name = "app_settings")

enum class ThemePreference { SYSTEM, LIGHT, DARK, OLED }

/** Non-secret application preferences. Authentication material must stay in CookieVault. */
class AppSettingsStore(private val context: Context) {
    val theme: Flow<ThemePreference> = context.appSettingsDataStore.data.map { prefs ->
        runCatching { ThemePreference.valueOf(prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name) }
            .getOrDefault(ThemePreference.SYSTEM)
    }

    val maxConcurrentDownloads: Flow<Int> =
        context.appSettingsDataStore.data.map { (it[Keys.MAX_CONCURRENT] ?: 3).coerceIn(1, 8) }

    val wifiOnly: Flow<Boolean> =
        context.appSettingsDataStore.data.map { it[Keys.WIFI_ONLY] ?: false }

    val dynamicColor: Flow<Boolean> =
        context.appSettingsDataStore.data.map { it[Keys.DYNAMIC_COLOR] ?: true }

    suspend fun setTheme(value: ThemePreference) {
        context.appSettingsDataStore.edit { it[Keys.THEME] = value.name }
    }

    suspend fun setMaxConcurrentDownloads(value: Int) {
        context.appSettingsDataStore.edit { it[Keys.MAX_CONCURRENT] = value.coerceIn(1, 8) }
    }

    suspend fun setWifiOnly(value: Boolean) {
        context.appSettingsDataStore.edit { it[Keys.WIFI_ONLY] = value }
    }

    suspend fun setDynamicColor(value: Boolean) {
        context.appSettingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = value }
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent_downloads")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    }
}
