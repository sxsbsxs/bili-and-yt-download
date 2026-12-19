package com.sxsbsxs.biliandyt.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.net.URI

private val Context.appSettingsDataStore by preferencesDataStore(name = "app_settings")

enum class ThemePreference { SYSTEM, LIGHT, DARK, OLED }

data class YoutubeDownloadSettings(
    val maxConcurrentDownloads: Int = 3,
    val maxConcurrentConnections: Int = 64,
    val wifiOnly: Boolean = false,
    val downloadMode: String = VIDEO,
    val container: String = "mp4",
    val audioFormat: String = "mp3",
    val audioQuality: String = "192",
    val writeSubtitles: Boolean = false,
    val subtitleLanguages: String = "all",
    val proxy: String = "",
    val restrictFilenames: Boolean = false
) {
    companion object {
        const val VIDEO = "VIDEO"
        const val AUDIO_ONLY = "AUDIO_ONLY"
        val containers = setOf("mp4", "mkv", "webm")
        val audioFormats = setOf("mp3", "m4a", "opus", "wav", "flac")
        val audioQualities = setOf("96", "128", "160", "192", "256", "320")
    }

    private companion object {
        val ACCENT_KEYS = setOf("bilibili-pink", "bilibili-blue", "indigo")
    }
}

object YoutubeSettingsValidation {
    fun normalizeProxy(value: String): String {
        val proxy = value.trim()
        if (proxy.isEmpty()) return ""
        require(proxy.length <= 512) { "代理地址过长" }
        val uri = runCatching { URI(proxy) }.getOrNull()
            ?: throw IllegalArgumentException("代理地址格式无效")
        val scheme = uri.scheme?.lowercase()
        require(scheme in setOf("http", "https", "socks5", "socks5h")) {
            "代理仅支持 http、https、socks5 或 socks5h"
        }
        require(!uri.host.isNullOrBlank() && uri.userInfo == null) {
            "请填写主机和端口；代理凭据暂不支持保存在普通设置中"
        }
        require(uri.port == -1 || uri.port in 1..65535) { "代理端口无效" }
        return proxy
    }

    fun normalizeSubtitleLanguages(value: String): String {
        require(value.trim().equals("all", ignoreCase = true)) {
            "当前 Android yt-dlp 封装只可靠支持“全部手动字幕”，单独语言筛选尚未接通。"
        }
        return "all"
    }
}

class AppSettingsStore(private val context: Context) {
    val theme: Flow<ThemePreference> = context.appSettingsDataStore.data.map { preferences ->
        runCatching {
            ThemePreference.valueOf(preferences[Keys.THEME] ?: ThemePreference.SYSTEM.name)
        }.getOrDefault(ThemePreference.SYSTEM)
    }

    val dynamicColor: Flow<Boolean> =
        context.appSettingsDataStore.data.map { it[Keys.DYNAMIC_COLOR] ?: true }

    val accent: Flow<String?> = context.appSettingsDataStore.data.map { preferences ->
        preferences[Keys.ACCENT]?.takeIf { it in ACCENT_KEYS }
    }

    val defaultQuality: Flow<String> = context.appSettingsDataStore.data.map {
        it[Keys.DEFAULT_QUALITY] ?: "1080P"
    }

    val youtubeSettings: Flow<YoutubeDownloadSettings> =
        context.appSettingsDataStore.data.map { preferences ->
            YoutubeDownloadSettings(
                maxConcurrentDownloads = (preferences[Keys.YT_MAX_CONCURRENT] ?: 3).coerceIn(1, 8),
                maxConcurrentConnections = (preferences[Keys.YT_MAX_CONNECTIONS] ?: 64).coerceIn(1, 256),
                wifiOnly = preferences[Keys.YT_WIFI_ONLY] ?: false,
                downloadMode = preferences[Keys.YT_DOWNLOAD_MODE]
                    ?.takeIf { it in setOf(YoutubeDownloadSettings.VIDEO, YoutubeDownloadSettings.AUDIO_ONLY) }
                    ?: YoutubeDownloadSettings.VIDEO,
                container = preferences[Keys.YT_CONTAINER]
                    ?.takeIf { it in YoutubeDownloadSettings.containers } ?: "mp4",
                audioFormat = preferences[Keys.YT_AUDIO_FORMAT]
                    ?.takeIf { it in YoutubeDownloadSettings.audioFormats } ?: "mp3",
                audioQuality = preferences[Keys.YT_AUDIO_QUALITY]
                    ?.takeIf { it in YoutubeDownloadSettings.audioQualities } ?: "192",
                writeSubtitles = preferences[Keys.YT_WRITE_SUBTITLES] ?: false,
                subtitleLanguages = preferences[Keys.YT_SUBTITLE_LANGUAGES]
                    ?.takeIf { it.equals("all", ignoreCase = true) } ?: "all",
                proxy = preferences[Keys.YT_PROXY] ?: "",
                restrictFilenames = preferences[Keys.YT_RESTRICT_FILENAMES] ?: false
            )
        }

    // Compatibility flows are also consumed by settings and queue code.
    val maxConcurrentDownloads: Flow<Int> = youtubeSettings.map { it.maxConcurrentDownloads }
    val wifiOnly: Flow<Boolean> = youtubeSettings.map { it.wifiOnly }

    suspend fun setTheme(value: ThemePreference) {
        context.appSettingsDataStore.edit { it[Keys.THEME] = value.name }
    }

    suspend fun setDynamicColor(value: Boolean) {
        context.appSettingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = value }
    }

    suspend fun setAccent(value: String?) {
        context.appSettingsDataStore.edit { preferences ->
            val normalized = value?.takeIf { it in ACCENT_KEYS }
            if (normalized == null) preferences.remove(Keys.ACCENT)
            else preferences[Keys.ACCENT] = normalized
        }
    }

    suspend fun setDefaultQuality(value: String) {
        val allowed = setOf("2160P", "1080P", "720P", "480P", "360P")
        context.appSettingsDataStore.edit {
            it[Keys.DEFAULT_QUALITY] = value.takeIf { it in allowed } ?: "1080P"
        }
    }

    suspend fun setMaxConcurrentDownloads(value: Int) {
        val current = youtubeSettings.first()
        setYoutubeSettings(current.copy(maxConcurrentDownloads = value))
    }

    suspend fun setWifiOnly(value: Boolean) {
        val current = youtubeSettings.first()
        setYoutubeSettings(current.copy(wifiOnly = value))
    }

    suspend fun setYoutubeSettings(value: YoutubeDownloadSettings) {
        val normalized = value.copy(
            maxConcurrentDownloads = value.maxConcurrentDownloads.coerceIn(1, 8),
            maxConcurrentConnections = value.maxConcurrentConnections.coerceIn(1, 256),
            downloadMode = value.downloadMode.takeIf {
                it in setOf(YoutubeDownloadSettings.VIDEO, YoutubeDownloadSettings.AUDIO_ONLY)
            } ?: YoutubeDownloadSettings.VIDEO,
            container = value.container.takeIf { it in YoutubeDownloadSettings.containers } ?: "mp4",
            audioFormat = value.audioFormat.takeIf { it in YoutubeDownloadSettings.audioFormats } ?: "mp3",
            audioQuality = value.audioQuality.takeIf { it in YoutubeDownloadSettings.audioQualities } ?: "192",
            subtitleLanguages = YoutubeSettingsValidation.normalizeSubtitleLanguages(value.subtitleLanguages),
            proxy = YoutubeSettingsValidation.normalizeProxy(value.proxy)
        )
        context.appSettingsDataStore.edit { preferences ->
            preferences[Keys.YT_MAX_CONCURRENT] = normalized.maxConcurrentDownloads
            preferences[Keys.YT_MAX_CONNECTIONS] = normalized.maxConcurrentConnections
            preferences[Keys.YT_WIFI_ONLY] = normalized.wifiOnly
            preferences[Keys.YT_DOWNLOAD_MODE] = normalized.downloadMode
            preferences[Keys.YT_CONTAINER] = normalized.container
            preferences[Keys.YT_AUDIO_FORMAT] = normalized.audioFormat
            preferences[Keys.YT_AUDIO_QUALITY] = normalized.audioQuality
            preferences[Keys.YT_WRITE_SUBTITLES] = normalized.writeSubtitles
            preferences[Keys.YT_SUBTITLE_LANGUAGES] = normalized.subtitleLanguages
            preferences[Keys.YT_PROXY] = normalized.proxy
            preferences[Keys.YT_RESTRICT_FILENAMES] = normalized.restrictFilenames
        }
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val ACCENT = stringPreferencesKey("accent")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val YT_MAX_CONCURRENT = intPreferencesKey("youtube_max_concurrent")
        val YT_MAX_CONNECTIONS = intPreferencesKey("youtube_max_connections")
        val YT_WIFI_ONLY = booleanPreferencesKey("youtube_wifi_only")
        val YT_DOWNLOAD_MODE = stringPreferencesKey("youtube_download_mode")
        val YT_CONTAINER = stringPreferencesKey("youtube_container")
        val YT_AUDIO_FORMAT = stringPreferencesKey("youtube_audio_format")
        val YT_AUDIO_QUALITY = stringPreferencesKey("youtube_audio_quality")
        val YT_WRITE_SUBTITLES = booleanPreferencesKey("youtube_write_subtitles")
        val YT_SUBTITLE_LANGUAGES = stringPreferencesKey("youtube_subtitle_languages")
        val YT_PROXY = stringPreferencesKey("youtube_proxy")
        val YT_RESTRICT_FILENAMES = booleanPreferencesKey("youtube_restrict_filenames")
    }
}
