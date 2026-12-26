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
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

private val Context.appSettingsDataStore by preferencesDataStore(name = "app_settings")
private val ACCENT_KEYS = setOf("bilibili-pink", "bilibili-blue", "indigo", "violet", "teal", "forest", "amber", "coral")

enum class ThemePreference { SYSTEM, LIGHT, DARK, OLED }

/**
 * Persisted download preferences shared by the settings UI and both engines.
 * Values are normalized at the storage boundary so malformed preferences cannot
 * become arbitrary yt-dlp arguments.
 */
data class YoutubeCommandTemplate(
    val id: String,
    val name: String,
    val arguments: String
)

data class YoutubePoTokenEntry(
    val context: String,
    val token: String
)

data class YoutubePlayerClientProfile(
    val id: String = java.util.UUID.randomUUID().toString(),
    val playerClient: String,
    val poTokens: List<YoutubePoTokenEntry> = emptyList(),
    val enabled: Boolean = true,
    val useOnlyPoToken: Boolean = false,
    val urlRegex: List<String> = emptyList()
)

data class YoutubeDownloadSettings(
    val maxConcurrentDownloads: Int = 7,
    val maxConcurrentConnections: Int = 64,
    val wifiOnly: Boolean = true,
    val downloadMode: String = VIDEO,
    val container: String = "mp4",
    val audioFormat: String = "mp3",
    val audioQuality: String = "192",
    /** Seal-style optional audio remux/transcode; false keeps the source audio container. */
    val convertAudioFormat: Boolean = true,
    /** YTDLnis-style preferred format IDs are selectors, not hard-coded format numbers. */
    val preferredVideoFormatId: String = "",
    val preferredAudioFormatId: String = "",
    val preferredYoutubeVideoCodec: String = "any",
    val preferredYoutubeAudioCodec: String = "any",
    val formatSortingEnabled: Boolean = false,
    val videoFormatSort: String = "",
    val audioFormatSort: String = "",
    val audioMultiStreams: Boolean = false,
    val splitByChapters: Boolean = false,
    val forceKeyframesAtCuts: Boolean = false,
    val videoClipStart: String = "",
    val videoClipEnd: String = "",
    val writeSubtitles: Boolean = false,
    val subtitleLanguages: String = "all",
    val subtitleFormat: String = "",
    val keepSubtitleFiles: Boolean = false,
    val proxy: String = "",
    val useCookies: Boolean = true,
    val customUserAgent: String = "",
    val downloadDelaySeconds: Int = 0,
    val restrictFilenames: Boolean = false,
    val retries: Int = 10,
    val fragmentRetries: Int = 10,
    val socketTimeoutSeconds: Int = 30,
    val rateLimit: String = "",
    val bufferSize: String = "",
    val forceIpv4: Boolean = false,
    val noCheckCertificates: Boolean = false,
    val embedMetadata: Boolean = true,
    val writeDescription: Boolean = false,
    val writeInfoJson: Boolean = false,
    val embedThumbnail: Boolean = true,
    val embedSubtitles: Boolean = true,
    val writeThumbnail: Boolean = false,
    val embedChapters: Boolean = true,
    val mtime: Boolean = true,
    val writeAutoSubtitles: Boolean = false,
    val subtitleAutoLanguages: String = "all",
    val sponsorBlock: Boolean = false,
    val sponsorBlockCategories: String = "sponsor,selfpromo,interaction,intro,outro",
    val playerClient: String = "default",
    val playerClientProfiles: List<YoutubePlayerClientProfile> = emptyList(),
    /** Ask the local BotGuard WebView provider for PO Tokens when yt-dlp requests them. */
    val autoPoTokenProvider: Boolean = true,
    val extractorArgs: String = "",
    val formatSort: String = "",
    val downloadArchive: Boolean = false,
    val fetchPotPolicy: String = "auto",
    val youtubeOutputTemplate: String = "{title}",
    val youtubeAudioOutputTemplate: String = "{title}",
    val splitOutputByExtractor: Boolean = false,
    val splitOutputByPlaylist: Boolean = false,
    val downloadArchiveFileName: String = "yt-dlp-download-archive.txt",
    val duplicatePolicy: String = "overwrite",
    val useAria2c: Boolean = false,
    /** 使用随 APK 打包的 Go 多连接下载器（gdl），与 aria2c 二选一。 */
    val useGoDownloader: Boolean = false,
    val deArrowEnabled: Boolean = false,
    val lyricsEnabled: Boolean = false,
    val lyricsLevel: String = "line",
    val lyricsEmbed: Boolean = true,
    val lyricsSaveLrc: Boolean = false,
    val lyricsProviderOrder: String = "lrclib|lrcred|youtube_music|kugou|netease",
    val burnSubtitles: Boolean = false,
    val burnSubtitlePreset: String = "fast",
    val commandTemplates: List<YoutubeCommandTemplate> = emptyList(),
    val selectedCommandTemplateId: String = "",
    val preferredVideoCodec: String = "avc",
    val autoRefreshExpiredUrls: Boolean = true,
    val biliRetryCount: Int = 3,
    val biliVideoNameTemplate: String = "{title}",
    val biliAudioNameTemplate: String = "{title}",
    val biliMixedNameTemplate: String = "{title}",
    /** Actual output muxer for Bilibili DASH and DURL streams. */
    val biliOutputContainer: String = "mp4",
    val biliDownloadCover: Boolean = false,
    val biliDownloadDanmaku: Boolean = false,
    val biliDownloadSubtitles: Boolean = false,
    val biliDanmakuFormat: String = "xml",
    val biliSubtitleFormat: String = "json",
    val biliBurnDanmaku: Boolean = false,
    val biliMp4Extension: String = "mp4",
    val biliFlvExtension: String = "flv",
    val meteredNetworks: Boolean = true,
    val cleanupPartialFiles: Boolean = false,
    val notifyOnCompletion: Boolean = true,
    val extraDownloadArgs: String = "",
    val recodeVideoFormat: String = "",
    val remuxVideoFormat: String = "",
    val thumbnailFormat: String = "",
    val incognito: Boolean = false,
    val dontFetchData: Boolean = false,
    val disableFlatPlaylist: Boolean = false,
    val sponsorBlockApiUrl: String = ""
) {
    companion object {
        const val VIDEO = "VIDEO"
        const val AUDIO_ONLY = "AUDIO_ONLY"
        val containers = setOf("mp4", "mkv")
        val biliOutputContainers = setOf("mp4", "mkv", "flv", "ts", "mov", "avi", "m4v", "webm", "wmv", "mpg")
        val biliDanmakuFormats = setOf("xml", "ass")
        val biliSubtitleFormats = setOf("json", "srt", "ass")
        val audioFormats = setOf("mp3", "m4a", "opus", "wav", "flac")
        val audioQualities = setOf("96", "128", "160", "192", "256", "320")
        val playerClients = setOf("default", "android", "web", "web_safari", "mweb", "ios")
        val youtubeVideoCodecs = setOf("any", "avc", "vp9", "av1", "hevc")
        val youtubeAudioCodecs = setOf("any", "aac", "opus", "vorbis", "mp3", "flac")
        val subtitleFormats = setOf("", "ass", "srt", "vtt")
        val codecs = setOf("avc", "hevc", "av1", "any")
        val duplicatePolicies = setOf("overwrite", "skip")
        val fetchPotPolicies = setOf("auto", "always", "never")
        val lyricsLevels = setOf("plain", "line", "word")
        val lyricsProviders = setOf("lrclib", "lrcred", "youtube_music", "kugou", "netease")
        val burnSubtitlePresets = setOf("ultrafast", "superfast", "veryfast", "faster", "fast", "medium", "slow")
    }
}

object YoutubeSettingsValidation {

    private val commandFlags = setOf(
        "--force-ipv4", "--no-check-certificates", "--write-subs",
        "--write-auto-subs", "--embed-metadata", "--embed-thumbnail",
        "--write-thumbnail", "--embed-subs", "--embed-chapters",
        "--no-embed-chapters", "--mtime", "--restrict-filenames",
        "--write-info-json", "--no-write-info-json"
    )
    private val commandValueOptions = setOf(
        "--retries", "--fragment-retries", "--socket-timeout",
        "--concurrent-fragments", "--limit-rate", "--buffer-size",
        "--format-sort", "--sub-langs", "--audio-format",
        "--audio-quality", "--sponsorblock-mark"
    )

    /** Parses a restricted yt-dlp option list. No shell or executable is invoked. */
    fun parseCommandTemplateArguments(value: String): List<String> {
        val normalized = value.trim()
        require(normalized.length <= 600 && normalized.none { it.isISOControl() }) {
            "命令模板过长或包含控制字符。"
        }
        if (normalized.isEmpty()) return emptyList()
        val tokens = normalized.split(Regex("\\s+"))
        require(tokens.size <= 40) { "命令模板参数数量过多。" }
        val result = mutableListOf<String>()
        var index = 0
        while (index < tokens.size) {
            val option = tokens[index]
            require(option in commandFlags || option in commandValueOptions) {
                "模板含有不支持的 yt-dlp 参数：" + option
            }
            result += option
            index++
            if (option in commandValueOptions) {
                val argument = tokens.getOrNull(index)
                    ?: throw IllegalArgumentException(option + " 缺少参数值。")
                require(argument.isNotBlank() && !argument.startsWith("-") &&
                    argument.matches(Regex("[A-Za-z0-9+.,_:%-]+"))) {
                    option + " 的参数值无效。"
                }
                when (option) {
                    "--retries", "--fragment-retries" ->
                        require(argument.toIntOrNull() in 0..100) { option + " 范围为 0 到 100。" }
                    "--socket-timeout" ->
                        require(argument.toIntOrNull() in 5..300) { option + " 范围为 5 到 300。" }
                    "--concurrent-fragments" ->
                        require(argument.toIntOrNull() in 1..256) { option + " 范围为 1 到 256。" }
                    "--limit-rate" -> normalizeRate(argument)
                    "--buffer-size" -> normalizeBuffer(argument)
                    "--format-sort" ->
                        require(argument.length <= 160) { "格式排序表达式过长。" }
                    "--sub-langs" -> normalizeSubtitleLanguages(argument)
                    "--audio-format" ->
                        require(argument.lowercase() in YoutubeDownloadSettings.audioFormats) { "音频格式不支持。" }
                    "--audio-quality" ->
                        require(argument in YoutubeDownloadSettings.audioQualities) { "音频码率不支持。" }
                    "--sponsorblock-mark" ->
                        require(argument.split(",").all {
                            it in setOf("sponsor", "selfpromo", "interaction", "intro", "outro", "music_offtopic", "preview", "filler")
                        }) { "SponsorBlock 类别无效。" }
                }
                result += argument
                index++
            }
        }
        return result
    }

    fun commandTemplateOptions(arguments: String): List<Pair<String, String?>> {
        val tokens = parseCommandTemplateArguments(arguments)
        val result = mutableListOf<Pair<String, String?>>()
        var index = 0
        while (index < tokens.size) {
            val option = tokens[index++]
            if (option in commandValueOptions) result += option to tokens[index++]
            else result += option to null
        }
        return result
    }

    fun normalizeCommandTemplates(value: List<YoutubeCommandTemplate>): List<YoutubeCommandTemplate> {
        require(value.size <= 12) { "最多保存 12 个命令模板。" }
        val names = mutableSetOf<String>()
        return value.map { template ->
            val id = template.id.trim()
            val name = template.name.trim()
            require(id.matches(Regex("[A-Za-z0-9_-]{8,64}"))) { "命令模板 ID 无效。" }
            require(name.isNotBlank() && name.length <= 32) { "模板名称必须为 1 到 32 个字符。" }
            require(names.add(name.lowercase())) { "命令模板名称不能重复。" }
            val arguments = parseCommandTemplateArguments(template.arguments)
            require(arguments.isNotEmpty()) { "请至少添加一个模板参数。" }
            template.copy(name = name, arguments = arguments.joinToString(" "))
        }
    }

    fun parseStoredCommandTemplates(value: String?): List<YoutubeCommandTemplate> =
        runCatching {
            val array = JSONArray(value ?: "[]")
            buildList {
                for (index in 0 until array.length().coerceAtMost(12)) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        YoutubeCommandTemplate(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            arguments = item.optString("arguments")
                        )
                    )
                }
            }.let(::normalizeCommandTemplates)
        }.getOrDefault(emptyList())

    fun normalizePlayerClientProfiles(
        value: List<YoutubePlayerClientProfile>
    ): List<YoutubePlayerClientProfile> {
        require(value.size <= 30) { "最多保存 30 个 YouTube Player Client 配置。" }
        val ids = mutableSetOf<String>()
        return value.map { profile ->
            val id = profile.id.trim()
            val client = profile.playerClient.trim()
            require(id.matches(Regex("[A-Za-z0-9_-]{8,64}"))) { "Player Client 配置 ID 无效。" }
            require(ids.add(id)) { "Player Client 配置 ID 不能重复。" }
            require(client.matches(Regex("[A-Za-z0-9_-]{1,48}"))) { "Player Client 名称无效。" }

            val patterns = profile.urlRegex.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            require(patterns.size <= 10) { "每个 Player Client 最多设置 10 条 URL 匹配规则。" }
            patterns.forEach { pattern ->
                require(pattern.length <= 160 && pattern.none { it.isISOControl() }) {
                    "URL 匹配规则过长或包含控制字符。"
                }
                require(!pattern.contains("(?") &&
                    !Regex("""\([^)]*[+*][^)]*\)[+*{]""").containsMatchIn(pattern)) {
                    "URL 匹配规则不支持前瞻、后顾或嵌套重复表达式。"
                }
                runCatching { Regex(pattern) }.getOrElse {
                    throw IllegalArgumentException("URL 匹配规则无效：$pattern")
                }
            }

            val tokens = profile.poTokens.map { entry ->
                val context = entry.context.trim().lowercase()
                val token = entry.token.trim()
                require(context in setOf("gvs", "player", "subs")) {
                    "PO Token 上下文仅支持 gvs、player、subs。"
                }
                require(token.length in 8..4096 &&
                    token.matches(Regex("[A-Za-z0-9_+./=-]+"))) {
                    "PO Token 内容无效或长度超出范围。"
                }
                YoutubePoTokenEntry(context, token)
            }.distinctBy { it.context to it.token }
            require(tokens.size <= 12) { "每个 Player Client 最多保存 12 个 PO Token。" }
            require(!profile.useOnlyPoToken || tokens.isNotEmpty()) {
                "仅使用 PO Token 的配置至少需要一个 Token。"
            }
            profile.copy(
                id = id,
                playerClient = client,
                poTokens = tokens,
                urlRegex = patterns
            )
        }
    }

    fun parseStoredPlayerClientProfiles(value: String?): List<YoutubePlayerClientProfile> =
        runCatching {
            val array = JSONArray(value ?: "[]")
            buildList {
                for (index in 0 until array.length().coerceAtMost(30)) {
                    val item = array.optJSONObject(index) ?: continue
                    val poTokens = item.optJSONArray("poTokens")
                    val tokens = buildList {
                        for (tokenIndex in 0 until (poTokens?.length() ?: 0).coerceAtMost(12)) {
                            val token = poTokens?.optJSONObject(tokenIndex) ?: continue
                            add(
                                YoutubePoTokenEntry(
                                    context = token.optString("context"),
                                    token = token.optString("token")
                                )
                            )
                        }
                    }
                    val regexArray = item.optJSONArray("urlRegex")
                    val regexes = buildList {
                        for (regexIndex in 0 until (regexArray?.length() ?: 0).coerceAtMost(10)) {
                            regexArray?.optString(regexIndex)?.let(::add)
                        }
                    }
                    add(
                        YoutubePlayerClientProfile(
                            id = item.optString("id"),
                            playerClient = item.optString("playerClient"),
                            poTokens = tokens,
                            enabled = item.optBoolean("enabled", true),
                            useOnlyPoToken = item.optBoolean("useOnlyPoToken", false),
                            urlRegex = regexes
                        )
                    )
                }
            }.let(::normalizePlayerClientProfiles)
        }.getOrDefault(emptyList())

    fun serializePlayerClientProfiles(value: List<YoutubePlayerClientProfile>): String =
        JSONArray().apply {
            normalizePlayerClientProfiles(value).forEach { profile ->
                put(
                    JSONObject()
                        .put("id", profile.id)
                        .put("playerClient", profile.playerClient)
                        .put("enabled", profile.enabled)
                        .put("useOnlyPoToken", profile.useOnlyPoToken)
                        .put("urlRegex", JSONArray(profile.urlRegex))
                        .put(
                            "poTokens",
                            JSONArray().apply {
                                profile.poTokens.forEach { token ->
                                    put(
                                        JSONObject()
                                            .put("context", token.context)
                                            .put("token", token.token)
                                    )
                                }
                            }
                        )
                )
            }
        }.toString()

    fun serializeCommandTemplates(value: List<YoutubeCommandTemplate>): String =
        JSONArray().apply {
            normalizeCommandTemplates(value).forEach { template ->
                put(
                    JSONObject()
                        .put("id", template.id)
                        .put("name", template.name)
                        .put("arguments", template.arguments)
                )
            }
        }.toString()

    fun normalizeFormatId(value: String): String {
        val normalized = value.trim()
        require(normalized.length <= 200 && normalized.none { it.isISOControl() } &&
            normalized.matches(Regex("[A-Za-z0-9_,./+\\[\\]()<>!=:&| -]*"))) {
            "格式 ID 只能包含 yt-dlp 格式选择器字符，且不能超过 200 个字符。"
        }
        return normalized
    }

    fun normalizeFormatSort(value: String): String {
        val normalized = value.trim()
        require(normalized.length <= 160 && normalized.matches(Regex("[A-Za-z0-9_+.,~:-]*"))) {
            "格式排序表达式无效。"
        }
        return normalized
    }

    fun normalizeUserAgent(value: String): String {
        val normalized = value.trim()
        require(normalized.length <= 256 && normalized.none { it.isISOControl() }) {
            "User-Agent 最多 256 个字符，不能包含换行或控制字符。"
        }
        return normalized
    }

    fun normalizeArchiveFileName(value: String): String {
        val normalized = value.trim().ifBlank { "yt-dlp-download-archive.txt" }
        require(normalized.length <= 100 && normalized.matches(Regex("[A-Za-z0-9._-]+")) &&
            normalized != "." && normalized != "..") {
            "归档文件名只能使用字母、数字、点、下划线和连字符。"
        }
        return normalized
    }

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
        val normalized = value.trim().ifBlank { "all" }
        require(normalized.length <= 128 && normalized.matches(Regex("[A-Za-z0-9,._-]+"))) {
            "字幕语言格式无效，请使用 all 或逗号分隔的语言代码。"
        }
        return normalized
    }

    fun normalizeClipTime(value: String): String {
        val normalized = value.trim()
        if (normalized.isEmpty()) return ""
        require(normalized.length <= 16 && normalized.matches(Regex("""[0-9]+(?::[0-5]?[0-9]){0,2}(?:\.[0-9]{1,3})?"""))) {
            "裁剪时间格式无效，请使用秒数、MM:SS 或 HH:MM:SS。"
        }
        val seconds = clipTimeSeconds(normalized)
        require(seconds in 0.0..86400.0) { "裁剪时间必须在 24 小时以内。" }
        return normalized
    }

    fun normalizeClipRange(start: String, end: String): Pair<String, String> {
        val normalizedStart = normalizeClipTime(start)
        val normalizedEnd = normalizeClipTime(end)
        if (normalizedStart.isNotBlank() && normalizedEnd.isNotBlank()) {
            require(clipTimeSeconds(normalizedEnd) > clipTimeSeconds(normalizedStart)) {
                "裁剪终点必须晚于起点。"
            }
        }
        return normalizedStart to normalizedEnd
    }

    private fun clipTimeSeconds(value: String): Double {
        val pieces = value.split(':')
        return when (pieces.size) {
            1 -> pieces[0].toDouble()
            2 -> pieces[0].toDouble() * 60.0 + pieces[1].toDouble()
            else -> pieces[0].toDouble() * 3600.0 + pieces[1].toDouble() * 60.0 + pieces[2].toDouble()
        }
    }

    fun normalizeTemplate(value: String, fallback: String): String {
        val normalized = value.trim().ifBlank { fallback }
        require(normalized.length <= 180 && '\u0000' !in normalized) { "文件名模板无效" }
        return normalized
    }

    fun normalizeRate(value: String): String {
        val normalized = value.trim()
        require(normalized.isEmpty() || normalized.matches(Regex("[0-9]+(?:\\.[0-9]+)?[KMGkmg]?"))) {
            "限速格式无效，例如 2M、512K；留空表示不限速。"
        }
        return normalized
    }

    fun normalizeBuffer(value: String): String {
        val normalized = value.trim()
        require(normalized.isEmpty() || normalized.matches(Regex("[0-9]+(?:[KMGkmg])?"))) {
            "缓冲区格式无效，例如 16M；留空使用 yt-dlp 默认值。"
        }
        return normalized
    }

    fun normalizeLyricsOrder(value: String): String {
        val selected = value.split('|').map { it.trim().lowercase() }
            .filter { it in YoutubeDownloadSettings.lyricsProviders }.distinct()
        return selected.joinToString("|").ifBlank { "lrclib|lrcred|youtube_music|kugou|netease" }
    }

    fun normalizeLyricsLevel(value: String): String =
        value.trim().lowercase().takeIf { it in YoutubeDownloadSettings.lyricsLevels } ?: "line"

    fun normalizeBurnSubtitlePreset(value: String): String =
        value.trim().lowercase().takeIf { it in YoutubeDownloadSettings.burnSubtitlePresets } ?: "fast"

    fun normalizeFetchPotPolicy(value: String): String {
        val normalized = value.trim().lowercase()
        require(normalized in YoutubeDownloadSettings.fetchPotPolicies) { "PO Token 获取策略无效" }
        return normalized
    }

    fun normalizeYoutubeOutputTemplate(value: String): String {
        val normalized = value.trim().ifBlank { "{title}" }
        require(normalized.length <= 180 && normalized.none { it < ' ' } &&
            '/' !in normalized && '\\' !in normalized && !normalized.contains("..")) {
            "文件名模板不能包含路径或目录跳转字符，且长度不能超过 180。"
        }
        return normalized
    }

    fun normalizeExtractorArgs(value: String): String {
        val normalized = value.trim()
        require(normalized.length <= 512 && '\u0000' !in normalized) { "Extractor 参数过长或包含非法字符" }
        require(!normalized.contains("--exec", ignoreCase = true) &&
            !normalized.contains("plugin_dirs", ignoreCase = true)) { "不允许在 Extractor 参数中注入命令或插件目录" }
        return normalized
    }
}

class AppSettingsStore(private val context: Context) {
    val theme: Flow<ThemePreference> = context.appSettingsDataStore.data.map { preferences ->
        runCatching { ThemePreference.valueOf(preferences[Keys.THEME] ?: ThemePreference.SYSTEM.name) }
            .getOrDefault(ThemePreference.SYSTEM)
    }
    val dynamicColor: Flow<Boolean> = context.appSettingsDataStore.data.map { it[Keys.DYNAMIC_COLOR] ?: false }
    val accent: Flow<String?> = context.appSettingsDataStore.data.map { it[Keys.ACCENT]?.takeIf { key -> key in ACCENT_KEYS } }
    val downloadTreeUri: Flow<String?> = context.appSettingsDataStore.data.map { it[Keys.DOWNLOAD_TREE_URI]?.takeIf(String::isNotBlank) }

    suspend fun setDownloadTreeUri(value: String?) {
        context.appSettingsDataStore.edit { preferences ->
            val normalized = value?.trim()?.takeIf { it.startsWith("content://") && it.length <= 4096 }
            if (normalized == null) preferences.remove(Keys.DOWNLOAD_TREE_URI)
            else preferences[Keys.DOWNLOAD_TREE_URI] = normalized
        }
    }
    val defaultQuality: Flow<String> = context.appSettingsDataStore.data.map {
        it[Keys.DEFAULT_QUALITY] ?: "BEST"
    }

    val youtubeSettings: Flow<YoutubeDownloadSettings> = context.appSettingsDataStore.data.map { p ->
        YoutubeDownloadSettings(
            maxConcurrentDownloads = (p[Keys.YT_MAX_CONCURRENT] ?: 7).coerceIn(1, 10),
            maxConcurrentConnections = (p[Keys.YT_MAX_CONNECTIONS] ?: 64).coerceIn(1, 256),
            wifiOnly = p[Keys.YT_WIFI_ONLY] ?: true,
            downloadMode = p[Keys.YT_DOWNLOAD_MODE]?.takeIf { it in setOf(YoutubeDownloadSettings.VIDEO, YoutubeDownloadSettings.AUDIO_ONLY) } ?: YoutubeDownloadSettings.VIDEO,
            container = p[Keys.YT_CONTAINER]?.takeIf { it in YoutubeDownloadSettings.containers } ?: (p[Keys.BILI_MP4_EXT]?.takeIf { it in setOf("mp4", "mkv") } ?: "mp4"),
            audioFormat = p[Keys.YT_AUDIO_FORMAT]?.takeIf { it in YoutubeDownloadSettings.audioFormats } ?: "mp3",
            audioQuality = p[Keys.YT_AUDIO_QUALITY]?.takeIf { it in YoutubeDownloadSettings.audioQualities } ?: "192",
            convertAudioFormat = p[Keys.CONVERT_AUDIO_FORMAT] ?: true,
            preferredVideoFormatId = runCatching { YoutubeSettingsValidation.normalizeFormatId(p[Keys.PREFERRED_VIDEO_FORMAT_ID] ?: "") }.getOrDefault(""),
            preferredAudioFormatId = runCatching { YoutubeSettingsValidation.normalizeFormatId(p[Keys.PREFERRED_AUDIO_FORMAT_ID] ?: "") }.getOrDefault(""),
            preferredYoutubeVideoCodec = p[Keys.YOUTUBE_VIDEO_CODEC]?.takeIf { it in YoutubeDownloadSettings.youtubeVideoCodecs } ?: "any",
            preferredYoutubeAudioCodec = p[Keys.YOUTUBE_AUDIO_CODEC]?.takeIf { it in YoutubeDownloadSettings.youtubeAudioCodecs } ?: "any",
            formatSortingEnabled = p[Keys.FORMAT_SORTING_ENABLED] ?: false,
            videoFormatSort = runCatching { YoutubeSettingsValidation.normalizeFormatSort(p[Keys.VIDEO_FORMAT_SORT] ?: "") }.getOrDefault(""),
            audioFormatSort = runCatching { YoutubeSettingsValidation.normalizeFormatSort(p[Keys.AUDIO_FORMAT_SORT] ?: "") }.getOrDefault(""),
            audioMultiStreams = p[Keys.AUDIO_MULTI_STREAMS] ?: false,
            splitByChapters = p[Keys.SPLIT_BY_CHAPTERS] ?: false,
            forceKeyframesAtCuts = p[Keys.FORCE_KEYFRAMES] ?: false,
            videoClipStart = runCatching { YoutubeSettingsValidation.normalizeClipTime(p[Keys.VIDEO_CLIP_START].orEmpty()) }.getOrDefault(""),
            videoClipEnd = runCatching { YoutubeSettingsValidation.normalizeClipTime(p[Keys.VIDEO_CLIP_END].orEmpty()) }.getOrDefault(""),
            writeSubtitles = p[Keys.YT_WRITE_SUBTITLES] ?: false,
            subtitleLanguages = runCatching { YoutubeSettingsValidation.normalizeSubtitleLanguages(p[Keys.YT_SUBTITLE_LANGUAGES] ?: "all") }.getOrDefault("all"),
            subtitleFormat = p[Keys.SUBTITLE_FORMAT]?.takeIf { it in YoutubeDownloadSettings.subtitleFormats } ?: "",
            keepSubtitleFiles = p[Keys.KEEP_SUBTITLE_FILES] ?: false,
            proxy = p[Keys.YT_PROXY] ?: "",
            useCookies = p[Keys.USE_COOKIES] ?: true,
            customUserAgent = runCatching { YoutubeSettingsValidation.normalizeUserAgent(p[Keys.CUSTOM_USER_AGENT] ?: "") }.getOrDefault(""),
            downloadDelaySeconds = (p[Keys.DOWNLOAD_DELAY_SECONDS] ?: 0).coerceIn(0, 300),
            restrictFilenames = p[Keys.YT_RESTRICT_FILENAMES] ?: false,
            retries = (p[Keys.RETRIES] ?: 10).coerceIn(0, 100),
            fragmentRetries = (p[Keys.FRAGMENT_RETRIES] ?: 10).coerceIn(0, 100),
            socketTimeoutSeconds = (p[Keys.SOCKET_TIMEOUT] ?: 30).coerceIn(5, 300),
            rateLimit = runCatching { YoutubeSettingsValidation.normalizeRate(p[Keys.RATE_LIMIT] ?: "") }.getOrDefault(""),
            bufferSize = runCatching { YoutubeSettingsValidation.normalizeBuffer(p[Keys.BUFFER_SIZE] ?: "") }.getOrDefault(""),
            forceIpv4 = p[Keys.FORCE_IPV4] ?: false,
            noCheckCertificates = p[Keys.NO_CHECK_CERTIFICATES] ?: false,
            embedMetadata = p[Keys.EMBED_METADATA] ?: true,
            writeDescription = p[Keys.WRITE_DESCRIPTION] ?: false,
            writeInfoJson = p[Keys.WRITE_INFO_JSON] ?: false,
            embedThumbnail = p[Keys.EMBED_THUMBNAIL] ?: true,
            embedSubtitles = p[Keys.EMBED_SUBTITLES] ?: true,
            writeThumbnail = p[Keys.WRITE_THUMBNAIL] ?: false,
            embedChapters = p[Keys.EMBED_CHAPTERS] ?: true,
            mtime = p[Keys.MTIME] ?: true,
            writeAutoSubtitles = p[Keys.WRITE_AUTO_SUBTITLES] ?: false,
            subtitleAutoLanguages = runCatching { YoutubeSettingsValidation.normalizeSubtitleLanguages(p[Keys.SUBTITLE_AUTO_LANGUAGES] ?: "all") }.getOrDefault("all"),
            sponsorBlock = p[Keys.SPONSOR_BLOCK] ?: false,
            sponsorBlockCategories = p[Keys.SPONSOR_BLOCK_CATEGORIES] ?: "sponsor,selfpromo,interaction,intro,outro",
            playerClient = p[Keys.PLAYER_CLIENT]?.takeIf { it in YoutubeDownloadSettings.playerClients } ?: "default",
            playerClientProfiles = YoutubeSettingsValidation.parseStoredPlayerClientProfiles(p[Keys.PLAYER_CLIENT_PROFILES]),
            autoPoTokenProvider = p[Keys.AUTO_PO_TOKEN_PROVIDER] ?: true,
            extractorArgs = runCatching { YoutubeSettingsValidation.normalizeExtractorArgs(p[Keys.EXTRACTOR_ARGS] ?: "") }.getOrDefault(""),
            formatSort = (p[Keys.FORMAT_SORT] ?: "").take(160),
            downloadArchive = p[Keys.DOWNLOAD_ARCHIVE] ?: false,
            fetchPotPolicy = runCatching { YoutubeSettingsValidation.normalizeFetchPotPolicy(p[Keys.FETCH_POT_POLICY] ?: "auto") }.getOrDefault("auto"),
            youtubeOutputTemplate = runCatching { YoutubeSettingsValidation.normalizeYoutubeOutputTemplate(p[Keys.YOUTUBE_OUTPUT_TEMPLATE] ?: "{title}") }.getOrDefault("{title}"),
            youtubeAudioOutputTemplate = runCatching { YoutubeSettingsValidation.normalizeYoutubeOutputTemplate(p[Keys.YOUTUBE_AUDIO_OUTPUT_TEMPLATE] ?: "{title}") }.getOrDefault("%(title).150B"),
            splitOutputByExtractor = p[Keys.SPLIT_OUTPUT_BY_EXTRACTOR] ?: false,
            splitOutputByPlaylist = p[Keys.SPLIT_OUTPUT_BY_PLAYLIST] ?: false,
            downloadArchiveFileName = runCatching { YoutubeSettingsValidation.normalizeArchiveFileName(p[Keys.DOWNLOAD_ARCHIVE_FILE_NAME] ?: "yt-dlp-download-archive.txt") }.getOrDefault("yt-dlp-download-archive.txt"),
            duplicatePolicy = p[Keys.DUPLICATE_POLICY]?.takeIf { it in YoutubeDownloadSettings.duplicatePolicies } ?: "overwrite",
            useAria2c = p[Keys.USE_ARIA2C] ?: false,
            useGoDownloader = p[Keys.USE_GO_DOWNLOADER] ?: false,
            deArrowEnabled = p[Keys.DEARROW_ENABLED] ?: false,
            lyricsEnabled = p[Keys.LYRICS_ENABLED] ?: false,
            lyricsLevel = YoutubeSettingsValidation.normalizeLyricsLevel(p[Keys.LYRICS_LEVEL] ?: "line"),
            lyricsEmbed = p[Keys.LYRICS_EMBED] ?: true,
            lyricsSaveLrc = p[Keys.LYRICS_SAVE_LRC] ?: false,
            lyricsProviderOrder = YoutubeSettingsValidation.normalizeLyricsOrder(p[Keys.LYRICS_PROVIDER_ORDER] ?: "lrclib|lrcred|youtube_music|kugou|netease"),
            burnSubtitles = p[Keys.BURN_SUBTITLES] ?: false,
            burnSubtitlePreset = YoutubeSettingsValidation.normalizeBurnSubtitlePreset(p[Keys.BURN_SUBTITLE_PRESET] ?: "fast"),
            commandTemplates = YoutubeSettingsValidation.parseStoredCommandTemplates(p[Keys.COMMAND_TEMPLATES]),
            selectedCommandTemplateId = p[Keys.SELECTED_COMMAND_TEMPLATE].orEmpty(),
            preferredVideoCodec = (p[Keys.PREFERRED_CODEC] ?: p[Keys.YOUTUBE_VIDEO_CODEC]?.let { legacy -> if (legacy == "vp9") "any" else legacy })?.takeIf { it in YoutubeDownloadSettings.codecs } ?: "avc",
            autoRefreshExpiredUrls = p[Keys.AUTO_REFRESH_URLS] ?: true,
            biliRetryCount = (p[Keys.BILI_RETRIES] ?: 3).coerceIn(0, 20),
            biliVideoNameTemplate = p[Keys.BILI_VIDEO_TEMPLATE] ?: "{title}",
            biliAudioNameTemplate = p[Keys.BILI_AUDIO_TEMPLATE] ?: "{title}",
            biliMixedNameTemplate = p[Keys.BILI_MIXED_TEMPLATE] ?: "{title}",
            biliOutputContainer = (p[Keys.BILI_OUTPUT_CONTAINER] ?: p[Keys.YT_CONTAINER])
                ?.takeIf { it in YoutubeDownloadSettings.biliOutputContainers } ?: "mp4",
            biliDownloadCover = p[Keys.BILI_COVER] ?: false,
            biliDownloadDanmaku = p[Keys.BILI_DANMAKU] ?: false,
            biliDownloadSubtitles = p[Keys.BILI_SUBTITLES] ?: false,
            biliDanmakuFormat = p[Keys.BILI_DANMAKU_FORMAT]?.takeIf { it in YoutubeDownloadSettings.biliDanmakuFormats } ?: "xml",
            biliSubtitleFormat = p[Keys.BILI_SUBTITLE_FORMAT]?.takeIf { it in YoutubeDownloadSettings.biliSubtitleFormats } ?: "json",
            biliBurnDanmaku = p[Keys.BILI_BURN_DANMAKU] ?: false,
            biliMp4Extension = p[Keys.BILI_MP4_EXT]?.takeIf { it in setOf("mp4", "mkv") } ?: "mp4",
            biliFlvExtension = p[Keys.BILI_FLV_EXT]?.takeIf { it in setOf("flv", "mp4") } ?: "flv",
            meteredNetworks = p[Keys.METERED_NETWORKS] ?: true,
            cleanupPartialFiles = p[Keys.CLEANUP_PARTIAL] ?: false,
            notifyOnCompletion = p[Keys.NOTIFY_COMPLETION] ?: true,
            extraDownloadArgs = p[Keys.EXTRA_DOWNLOAD_ARGS].orEmpty(),
            recodeVideoFormat = p[Keys.RECODE_VIDEO_FORMAT].orEmpty(),
            remuxVideoFormat = p[Keys.REMUX_VIDEO_FORMAT].orEmpty(),
            thumbnailFormat = p[Keys.THUMBNAIL_FORMAT].orEmpty(),
            incognito = p[Keys.INCOGNITO] ?: false,
            dontFetchData = p[Keys.DONT_FETCH_DATA] ?: false,
            disableFlatPlaylist = p[Keys.DISABLE_FLAT_PLAYLIST] ?: false,
            sponsorBlockApiUrl = p[Keys.SPONSOR_BLOCK_API_URL].orEmpty()
        )
    }

    val maxConcurrentDownloads: Flow<Int> = youtubeSettings.map { it.maxConcurrentDownloads }
    val wifiOnly: Flow<Boolean> = youtubeSettings.map { it.wifiOnly }

    suspend fun setTheme(value: ThemePreference) { context.appSettingsDataStore.edit { it[Keys.THEME] = value.name } }
    suspend fun setDynamicColor(value: Boolean) { context.appSettingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = value } }
    suspend fun setAccent(value: String?) {
        context.appSettingsDataStore.edit { p ->
            val normalized = value?.takeIf { it in ACCENT_KEYS }
            if (normalized == null) p.remove(Keys.ACCENT) else p[Keys.ACCENT] = normalized
        }
    }
    suspend fun setDefaultQuality(value: String) {
        val allowed = setOf("BEST", "1080P")
        context.appSettingsDataStore.edit { it[Keys.DEFAULT_QUALITY] = value.takeIf { q -> q in allowed } ?: "BEST" }
    }
    suspend fun setMaxConcurrentDownloads(value: Int) {
        setYoutubeSettings(youtubeSettings.first().copy(maxConcurrentDownloads = value))
    }
    suspend fun setWifiOnly(value: Boolean) {
        setYoutubeSettings(youtubeSettings.first().copy(wifiOnly = value))
    }

    suspend fun setYoutubeSettings(value: YoutubeDownloadSettings) {
        val normalizedExtraArgs = value.extraDownloadArgs.trim().take(512)
        if (normalizedExtraArgs.isNotEmpty()) {
            val tokens = com.sxsbsxs.biliandyt.engine.ytdlp.TerminalCommandParser.tokenize(normalizedExtraArgs)
            com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpArgumentPolicy.validate(tokens)
        }
        val clipRange = YoutubeSettingsValidation.normalizeClipRange(value.videoClipStart, value.videoClipEnd)
        val sharedFilenameTemplate = YoutubeSettingsValidation.normalizeTemplate(
            com.sxsbsxs.biliandyt.storage.FileNameTemplate.unifiedUserTemplate(
                value.biliVideoNameTemplate,
                value.youtubeOutputTemplate,
                value.biliMixedNameTemplate
            ),
            "{title}"
        )
        val sharedYoutubeTemplate = YoutubeSettingsValidation.normalizeYoutubeOutputTemplate(
            com.sxsbsxs.biliandyt.storage.FileNameTemplate.toYtDlpTemplate(sharedFilenameTemplate)
        )
        val normalizedContainer = value.container.takeIf { it in YoutubeDownloadSettings.containers } ?: "mp4"
        val normalizedBiliContainer = value.biliOutputContainer
            .lowercase()
            .takeIf { it in YoutubeDownloadSettings.biliOutputContainers } ?: "mp4"
        val n = value.copy(
            maxConcurrentDownloads = value.maxConcurrentDownloads.coerceIn(1, 10),
            maxConcurrentConnections = value.maxConcurrentConnections.coerceIn(1, 256),
            downloadMode = value.downloadMode.takeIf { it in setOf(YoutubeDownloadSettings.VIDEO, YoutubeDownloadSettings.AUDIO_ONLY) } ?: YoutubeDownloadSettings.VIDEO,
            videoClipStart = clipRange.first,
            videoClipEnd = clipRange.second,
            container = normalizedContainer,
            extraDownloadArgs = normalizedExtraArgs,
            audioFormat = value.audioFormat.takeIf { it in YoutubeDownloadSettings.audioFormats } ?: "mp3",
            audioQuality = value.audioQuality.takeIf { it in YoutubeDownloadSettings.audioQualities } ?: "192",
            preferredVideoFormatId = YoutubeSettingsValidation.normalizeFormatId(value.preferredVideoFormatId),
            preferredAudioFormatId = YoutubeSettingsValidation.normalizeFormatId(value.preferredAudioFormatId),
            preferredYoutubeVideoCodec = value.preferredYoutubeVideoCodec.takeIf { it in YoutubeDownloadSettings.youtubeVideoCodecs } ?: "any",
            preferredYoutubeAudioCodec = value.preferredYoutubeAudioCodec.takeIf { it in YoutubeDownloadSettings.youtubeAudioCodecs } ?: "any",
            videoFormatSort = YoutubeSettingsValidation.normalizeFormatSort(value.videoFormatSort),
            audioFormatSort = YoutubeSettingsValidation.normalizeFormatSort(value.audioFormatSort),
            subtitleLanguages = YoutubeSettingsValidation.normalizeSubtitleLanguages(value.subtitleLanguages),
            subtitleFormat = value.subtitleFormat.takeIf { it in YoutubeDownloadSettings.subtitleFormats } ?: "",
            customUserAgent = YoutubeSettingsValidation.normalizeUserAgent(value.customUserAgent),
            downloadDelaySeconds = value.downloadDelaySeconds.coerceIn(0, 300),
            youtubeAudioOutputTemplate = sharedYoutubeTemplate,
            downloadArchiveFileName = YoutubeSettingsValidation.normalizeArchiveFileName(value.downloadArchiveFileName),
            subtitleAutoLanguages = YoutubeSettingsValidation.normalizeSubtitleLanguages(value.subtitleAutoLanguages),
            proxy = YoutubeSettingsValidation.normalizeProxy(value.proxy),
            retries = value.retries.coerceIn(0, 100),
            fragmentRetries = value.fragmentRetries.coerceIn(0, 100),
            socketTimeoutSeconds = value.socketTimeoutSeconds.coerceIn(5, 300),
            rateLimit = YoutubeSettingsValidation.normalizeRate(value.rateLimit),
            bufferSize = YoutubeSettingsValidation.normalizeBuffer(value.bufferSize),
            playerClient = value.playerClient.takeIf { it in YoutubeDownloadSettings.playerClients } ?: "default",
            playerClientProfiles = YoutubeSettingsValidation.normalizePlayerClientProfiles(value.playerClientProfiles),
            extractorArgs = YoutubeSettingsValidation.normalizeExtractorArgs(value.extractorArgs),
            formatSort = YoutubeSettingsValidation.normalizeFormatSort(value.formatSort),
            fetchPotPolicy = YoutubeSettingsValidation.normalizeFetchPotPolicy(value.fetchPotPolicy),
            youtubeOutputTemplate = sharedYoutubeTemplate,
            duplicatePolicy = value.duplicatePolicy.takeIf { it in YoutubeDownloadSettings.duplicatePolicies } ?: "overwrite",
            lyricsLevel = YoutubeSettingsValidation.normalizeLyricsLevel(value.lyricsLevel),
            lyricsProviderOrder = YoutubeSettingsValidation.normalizeLyricsOrder(value.lyricsProviderOrder),
            burnSubtitlePreset = YoutubeSettingsValidation.normalizeBurnSubtitlePreset(value.burnSubtitlePreset),
            commandTemplates = YoutubeSettingsValidation.normalizeCommandTemplates(value.commandTemplates),
            selectedCommandTemplateId = value.selectedCommandTemplateId.takeIf { selected ->
                value.commandTemplates.any { it.id == selected }
            }.orEmpty(),
            preferredVideoCodec = value.preferredVideoCodec.takeIf { it in YoutubeDownloadSettings.codecs } ?: "avc",
            biliRetryCount = value.biliRetryCount.coerceIn(0, 20),
            biliVideoNameTemplate = sharedFilenameTemplate,
            biliAudioNameTemplate = sharedFilenameTemplate,
            biliMixedNameTemplate = sharedFilenameTemplate,
            biliOutputContainer = normalizedBiliContainer,
            biliDanmakuFormat = value.biliDanmakuFormat.takeIf { it in YoutubeDownloadSettings.biliDanmakuFormats } ?: "xml",
            biliSubtitleFormat = value.biliSubtitleFormat.takeIf { it in YoutubeDownloadSettings.biliSubtitleFormats } ?: "json",
            biliMp4Extension = value.biliMp4Extension.takeIf { it in setOf("mp4", "mkv") } ?: "mp4",
            biliFlvExtension = value.biliFlvExtension.takeIf { it in setOf("flv", "mp4") } ?: "flv",
            sponsorBlockApiUrl = value.sponsorBlockApiUrl.trim().takeIf {
                it.isBlank() || it.startsWith("https://") || it.startsWith("http://")
            } ?: "",
            sponsorBlockCategories = value.sponsorBlockCategories.split(',').map { it.trim() }
                .filter { it in setOf("sponsor", "selfpromo", "interaction", "intro", "outro", "music_offtopic", "preview", "filler") }
                .distinct().joinToString(",").ifBlank { "sponsor" }
        )
        context.appSettingsDataStore.edit { p ->
            p[Keys.YT_MAX_CONCURRENT] = n.maxConcurrentDownloads
            p[Keys.YT_MAX_CONNECTIONS] = n.maxConcurrentConnections
            p[Keys.YT_WIFI_ONLY] = n.wifiOnly
            p[Keys.YT_DOWNLOAD_MODE] = n.downloadMode
            p[Keys.YT_CONTAINER] = n.container
            p[Keys.YT_AUDIO_FORMAT] = n.audioFormat
            p[Keys.YT_AUDIO_QUALITY] = n.audioQuality
            p[Keys.CONVERT_AUDIO_FORMAT] = n.convertAudioFormat
            p[Keys.PREFERRED_VIDEO_FORMAT_ID] = n.preferredVideoFormatId
            p[Keys.PREFERRED_AUDIO_FORMAT_ID] = n.preferredAudioFormatId
            p[Keys.YOUTUBE_VIDEO_CODEC] = n.preferredYoutubeVideoCodec
            p[Keys.YOUTUBE_AUDIO_CODEC] = n.preferredYoutubeAudioCodec
            p[Keys.FORMAT_SORTING_ENABLED] = n.formatSortingEnabled
            p[Keys.VIDEO_FORMAT_SORT] = n.videoFormatSort
            p[Keys.AUDIO_FORMAT_SORT] = n.audioFormatSort
            p[Keys.AUDIO_MULTI_STREAMS] = n.audioMultiStreams
            p[Keys.SPLIT_BY_CHAPTERS] = n.splitByChapters
            p[Keys.FORCE_KEYFRAMES] = n.forceKeyframesAtCuts
            p[Keys.VIDEO_CLIP_START] = n.videoClipStart
            p[Keys.VIDEO_CLIP_END] = n.videoClipEnd
            p[Keys.YT_WRITE_SUBTITLES] = n.writeSubtitles
            p[Keys.YT_SUBTITLE_LANGUAGES] = n.subtitleLanguages
            p[Keys.SUBTITLE_FORMAT] = n.subtitleFormat
            p[Keys.KEEP_SUBTITLE_FILES] = n.keepSubtitleFiles
            p[Keys.YT_PROXY] = n.proxy
            p[Keys.USE_COOKIES] = n.useCookies
            p[Keys.CUSTOM_USER_AGENT] = n.customUserAgent
            p[Keys.DOWNLOAD_DELAY_SECONDS] = n.downloadDelaySeconds
            p[Keys.YT_RESTRICT_FILENAMES] = n.restrictFilenames
            p[Keys.RETRIES] = n.retries; p[Keys.FRAGMENT_RETRIES] = n.fragmentRetries
            p[Keys.SOCKET_TIMEOUT] = n.socketTimeoutSeconds; p[Keys.RATE_LIMIT] = n.rateLimit
            p[Keys.BUFFER_SIZE] = n.bufferSize; p[Keys.FORCE_IPV4] = n.forceIpv4
            p[Keys.NO_CHECK_CERTIFICATES] = n.noCheckCertificates
            p[Keys.EMBED_METADATA] = n.embedMetadata; p[Keys.WRITE_DESCRIPTION] = n.writeDescription
            p[Keys.WRITE_INFO_JSON] = n.writeInfoJson; p[Keys.EMBED_THUMBNAIL] = n.embedThumbnail
            p[Keys.EMBED_SUBTITLES] = n.embedSubtitles; p[Keys.WRITE_THUMBNAIL] = n.writeThumbnail
            p[Keys.EMBED_CHAPTERS] = n.embedChapters; p[Keys.MTIME] = n.mtime
            p[Keys.WRITE_AUTO_SUBTITLES] = n.writeAutoSubtitles
            p[Keys.SUBTITLE_AUTO_LANGUAGES] = n.subtitleAutoLanguages
            p[Keys.SPONSOR_BLOCK] = n.sponsorBlock; p[Keys.SPONSOR_BLOCK_CATEGORIES] = n.sponsorBlockCategories
            p[Keys.PLAYER_CLIENT] = n.playerClient
            p[Keys.PLAYER_CLIENT_PROFILES] = YoutubeSettingsValidation.serializePlayerClientProfiles(n.playerClientProfiles)
            p[Keys.AUTO_PO_TOKEN_PROVIDER] = n.autoPoTokenProvider
            p[Keys.EXTRACTOR_ARGS] = n.extractorArgs
            p[Keys.FORMAT_SORT] = n.formatSort; p[Keys.DOWNLOAD_ARCHIVE] = n.downloadArchive
            p[Keys.FETCH_POT_POLICY] = n.fetchPotPolicy
            p[Keys.YOUTUBE_OUTPUT_TEMPLATE] = n.youtubeOutputTemplate
            p[Keys.YOUTUBE_AUDIO_OUTPUT_TEMPLATE] = n.youtubeAudioOutputTemplate
            p[Keys.SPLIT_OUTPUT_BY_EXTRACTOR] = n.splitOutputByExtractor
            p[Keys.SPLIT_OUTPUT_BY_PLAYLIST] = n.splitOutputByPlaylist
            p[Keys.DOWNLOAD_ARCHIVE_FILE_NAME] = n.downloadArchiveFileName
            p[Keys.DUPLICATE_POLICY] = n.duplicatePolicy
            p[Keys.USE_ARIA2C] = n.useAria2c
            p[Keys.USE_GO_DOWNLOADER] = n.useGoDownloader
            p[Keys.DEARROW_ENABLED] = n.deArrowEnabled
            p[Keys.LYRICS_ENABLED] = n.lyricsEnabled
            p[Keys.LYRICS_LEVEL] = n.lyricsLevel
            p[Keys.LYRICS_EMBED] = n.lyricsEmbed
            p[Keys.LYRICS_SAVE_LRC] = n.lyricsSaveLrc
            p[Keys.LYRICS_PROVIDER_ORDER] = n.lyricsProviderOrder
            p[Keys.BURN_SUBTITLES] = n.burnSubtitles
            p[Keys.BURN_SUBTITLE_PRESET] = n.burnSubtitlePreset
            p[Keys.COMMAND_TEMPLATES] = YoutubeSettingsValidation.serializeCommandTemplates(n.commandTemplates)
            p[Keys.SELECTED_COMMAND_TEMPLATE] = n.selectedCommandTemplateId
            p[Keys.PREFERRED_CODEC] = n.preferredVideoCodec
            p[Keys.AUTO_REFRESH_URLS] = n.autoRefreshExpiredUrls; p[Keys.BILI_RETRIES] = n.biliRetryCount
            p[Keys.BILI_VIDEO_TEMPLATE] = n.biliVideoNameTemplate; p[Keys.BILI_AUDIO_TEMPLATE] = n.biliAudioNameTemplate
            p[Keys.BILI_MIXED_TEMPLATE] = n.biliMixedNameTemplate; p[Keys.BILI_COVER] = n.biliDownloadCover
            p[Keys.BILI_OUTPUT_CONTAINER] = n.biliOutputContainer
            p[Keys.BILI_DANMAKU_FORMAT] = n.biliDanmakuFormat
            p[Keys.BILI_SUBTITLE_FORMAT] = n.biliSubtitleFormat
            p[Keys.BILI_BURN_DANMAKU] = n.biliBurnDanmaku
            p[Keys.BILI_DANMAKU] = n.biliDownloadDanmaku; p[Keys.BILI_SUBTITLES] = n.biliDownloadSubtitles
            p[Keys.BILI_MP4_EXT] = n.biliMp4Extension; p[Keys.BILI_FLV_EXT] = n.biliFlvExtension
            p[Keys.METERED_NETWORKS] = n.meteredNetworks; p[Keys.CLEANUP_PARTIAL] = n.cleanupPartialFiles
            p[Keys.NOTIFY_COMPLETION] = n.notifyOnCompletion
            p[Keys.EXTRA_DOWNLOAD_ARGS] = n.extraDownloadArgs.trim().take(512)
            p[Keys.RECODE_VIDEO_FORMAT] = n.recodeVideoFormat.trim()
            p[Keys.REMUX_VIDEO_FORMAT] = n.remuxVideoFormat.trim()
            p[Keys.THUMBNAIL_FORMAT] = n.thumbnailFormat.trim()
            p[Keys.INCOGNITO] = n.incognito
            p[Keys.DONT_FETCH_DATA] = n.dontFetchData
            p[Keys.DISABLE_FLAT_PLAYLIST] = n.disableFlatPlaylist
            p[Keys.SPONSOR_BLOCK_API_URL] = n.sponsorBlockApiUrl
        }
    }


    private fun redactExtraDownloadArgs(value: String): String {
        if (value.isBlank()) return value
        var redacted = value.replace(
            Regex("""(?i)\b((?:https?|socks5h?|socks4a?)://)[^/\s@]+@""")
        ) { match -> match.groupValues[1] + "[REDACTED]@" }
        redacted = redacted.replace(
            Regex("""(?i)(--(?:add-header|add-headers|user-agent|referer|proxy|username|password|video-password|ap-username|ap-password|cookies|cookies-from-browser|netrc|netrc-location|netrc-cmd|client-certificate|client-certificate-key|client-certificate-password|download-archive)\b(?:\s*=\s*|\s+))(?:\"[^\"]*\"|'[^']*'|\S+)""")
        ) { match -> match.groupValues[1] + "[REDACTED]" }
        redacted = redacted.replace(
            Regex("""(?i)(po_token\s*=\s*)[^,\s;&]+""")
        ) { match -> match.groupValues[1] + "[REDACTED]" }
        return com.sxsbsxs.biliandyt.security.SafeLog.redact(redacted)
    }

    /**
     * Portable settings backup. Authentication cookies, tokens, SAF grants and
     * other credentials are deliberately excluded from this file.
     */
    suspend fun exportSettingsJson(): String {
        val original = youtubeSettings.first()
        val settings = original.copy(
            proxy = runCatching { URI(original.proxy).userInfo }.getOrNull()?.let { "" } ?: original.proxy,
            extraDownloadArgs = redactExtraDownloadArgs(original.extraDownloadArgs),
            sponsorBlockApiUrl = runCatching {
                val uri = URI(original.sponsorBlockApiUrl)
                if (uri.userInfo != null) URI(uri.scheme, null, uri.host, uri.port, uri.path, uri.query, uri.fragment).toString()
                else original.sponsorBlockApiUrl
            }.getOrDefault(original.sponsorBlockApiUrl),
            playerClientProfiles = original.playerClientProfiles.map { it.copy(poTokens = emptyList()) },
            extractorArgs = original.extractorArgs.replace(
                Regex("""(?i)(po_token\s*=\s*)[^,;]+""")
            ) { match -> match.groupValues[1] + "[REDACTED]" }
        )
        val youtube = JSONObject()
        settings.javaClass.declaredFields
            .filterNot { it.isSynthetic || it.name.startsWith("\$") }
            .forEach { field ->
                runCatching {
                    field.isAccessible = true
                    youtube.put(field.name, settingsValueToJson(field.get(settings)))
                }
            }
        val app = JSONObject()
            .put("theme", theme.first().name)
            .put("dynamicColor", dynamicColor.first())
            .put("accent", accent.first() ?: "")
            .put("defaultQuality", defaultQuality.first())
        val root = JSONObject()
            .put("format", "bili-and-yt-settings")
            .put("schemaVersion", 1)
            .put("appVersion", com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME)
            .put("app", app)
            .put("youtube", youtube)
        return root.toString(2)
    }

    /**
     * Imports this app's backup format and common Seal/YTDLnis JSON preference
     * names. Unknown keys are ignored; values still pass the normal settings
     * validation boundary before they are persisted.
     */
    suspend fun importSettingsJson(jsonText: String): Int {
        require(jsonText.length <= 1_000_000) { "设置文件过大，无法导入。" }
        val root = JSONObject(jsonText)
        val source = root.optJSONObject("youtube")
            ?: root.optJSONObject("youtubeSettings")
            ?: root.optJSONObject("downloadSettings")
            ?: root.optJSONObject("settings")
            ?: root.optJSONObject("preferences")
            ?: root.optJSONArray("settings")?.let { entries ->
                // YTDLnis backups store preferences as [{key,value,type}], not
                // as a flat JSON object. Convert only scalar preference values.
                JSONObject().apply {
                    for (index in 0 until entries.length()) {
                        val item = entries.optJSONObject(index) ?: continue
                        val key = item.optString("key").takeIf { it.isNotBlank() } ?: continue
                        val raw = item.optString("value")
                        val typed: Any = when (item.optString("type").lowercase()) {
                            "boolean" -> raw.equals("true", true) || raw == "1"
                            "integer", "int" -> raw.toIntOrNull() ?: raw
                            "long" -> raw.toLongOrNull() ?: raw
                            "float" -> raw.toFloatOrNull() ?: raw
                            "double" -> raw.toDoubleOrNull() ?: raw
                            else -> raw
                        }
                        put(key, typed)
                    }
                }
            }
            ?: root
        val current = youtubeSettings.first()
        val recognizedKeys = linkedSetOf<String>()
        fun value(vararg names: String): Any? {
            for (name in names) {
                if (source.has(name) && !source.isNull(name)) {
                    recognizedKeys += name
                    return source.opt(name)
                }
                val match = source.keys().asSequence().firstOrNull { it.equals(name, true) }
                if (match != null && !source.isNull(match)) {
                    recognizedKeys += match
                    return source.opt(match)
                }
            }
            return null
        }
        fun int(old: Int, vararg names: String) = value(*names)?.let {
            when (it) { is Number -> it.toInt(); is String -> it.toIntOrNull(); else -> null }
        } ?: old
        fun bool(old: Boolean, vararg names: String) = value(*names)?.let {
            when (it) { is Boolean -> it; is Number -> it.toInt() != 0; is String -> it.equals("true", true) || it == "1"; else -> null }
        } ?: old
        fun string(old: String, vararg names: String) = value(*names)?.let {
            when (it) { is String -> it; is Number, is Boolean -> it.toString(); else -> null }
        } ?: old
        fun hasAny(vararg names: String): Boolean = source.keys().asSequence().any { key ->
            names.any { it.equals(key, ignoreCase = true) }
        }
        val importsYoutubeFilenameTemplate = hasAny(
            "youtubeOutputTemplate", "outputTemplate", "filenameTemplate", "file_name_template", "output_template"
        )
        val importsBilibiliFilenameTemplate = hasAny(
            "biliVideoNameTemplate", "bilibiliVideoTemplate", "biliMixedNameTemplate", "bilibiliMixedTemplate"
        )

        root.optJSONObject("app")?.let { app ->
            runCatching { ThemePreference.valueOf(app.optString("theme", ThemePreference.SYSTEM.name)) }
                .getOrNull()?.let { setTheme(it); recognizedKeys += "app.theme" }
            if (app.has("dynamicColor")) { setDynamicColor(app.optBoolean("dynamicColor", false)); recognizedKeys += "app.dynamicColor" }
            if (app.has("accent")) { setAccent(app.optString("accent").takeIf { it.isNotBlank() }); recognizedKeys += "app.accent" }
            if (app.has("defaultQuality")) { setDefaultQuality(app.optString("defaultQuality")); recognizedKeys += "app.defaultQuality" }
        }
        if (source.has("video_quality") || source.has("quality")) {
            val quality = string("best", "video_quality", "quality").lowercase()
            setDefaultQuality(if (quality.contains("1080") || quality == "3") "1080P" else "BEST")
        }
        val imported = current.copy(
            maxConcurrentDownloads = int(current.maxConcurrentDownloads, "maxConcurrentDownloads", "concurrentDownloads", "maxConcurrentTasks", "maxConcurrent", "concurrent_downloads"),
            maxConcurrentConnections = int(current.maxConcurrentConnections, "maxConcurrentConnections", "concurrentFragments", "concurrentFragmentsCount", "fragmentConcurrency", "concurrent_fragments"),
            wifiOnly = when {
                source.has("wifiOnly") || source.has("onlyOnWifi") || source.has("wifi_only") ->
                    bool(current.wifiOnly, "wifiOnly", "onlyOnWifi", "wifi_only")
                source.has("metered_networks") || source.has("cellular_download") ->
                    !bool(false, "metered_networks", "cellular_download")
                else -> current.wifiOnly
            },
            meteredNetworks = bool(current.meteredNetworks, "meteredNetworks", "allowMeteredNetworks", "metered_networks", "cellular_download"),
            downloadMode = when {
                hasAny("downloadMode", "mediaMode", "preferred_download_type", "download_type") -> {
                    when (string(current.downloadMode, "downloadMode", "mediaMode", "preferred_download_type", "download_type").uppercase()) {
                        "AUDIO", "AUDIO_ONLY" -> YoutubeDownloadSettings.AUDIO_ONLY
                        "VIDEO", "AUTO" -> YoutubeDownloadSettings.VIDEO
                        else -> current.downloadMode
                    }
                }
                hasAny("extractAudio", "extract_audio") ->
                    if (bool(false, "extractAudio", "extract_audio")) YoutubeDownloadSettings.AUDIO_ONLY
                    else YoutubeDownloadSettings.VIDEO
                else -> current.downloadMode
            },
            container = when {
                bool(false, "merge_to_mkv") -> "mkv"
                value("video_format") is String -> string(current.container, "video_format").lowercase()
                else -> string(current.container, "container", "videoContainer", "mergeOutputFormat").lowercase()
            },
            audioFormat = when (val converted = value("audio_convert_format")) {
                is Number -> if (converted.toInt() == 1) "m4a" else "mp3"
                is String -> if (converted == "1") "m4a" else if (converted == "0") "mp3" else string(current.audioFormat, "audioFormat", "audio_format")
                else -> string(current.audioFormat, "audioFormat", "audio_format")
            }.lowercase(),
            audioQuality = string(current.audioQuality, "audioQuality", "audioBitrate", "audio_quality"),
            convertAudioFormat = bool(current.convertAudioFormat, "convertAudioFormat", "convertAudio", "extractAudio", "audio_convert"),
            preferredVideoFormatId = string(current.preferredVideoFormatId, "preferredVideoFormatId", "videoFormatId", "video_format_id", "format_id"),
            preferredAudioFormatId = string(current.preferredAudioFormatId, "preferredAudioFormatId", "audioFormatId", "audio_format_id", "format_id_audio"),
            preferredYoutubeVideoCodec = string(current.preferredYoutubeVideoCodec, "preferredYoutubeVideoCodec", "videoCodec", "video_codec").lowercase(),
            preferredYoutubeAudioCodec = when (val preferred = value("audio_format_preferred")) {
                is Number -> if (preferred.toInt() == 1) "opus" else if (preferred.toInt() == 2) "aac" else current.preferredYoutubeAudioCodec
                is String -> when (preferred.lowercase()) {
                    "1" -> "opus"
                    "2", "m4a" -> "aac"
                    else -> string(current.preferredYoutubeAudioCodec, "preferredYoutubeAudioCodec", "audioCodec", "audio_codec").lowercase()
                }
                else -> string(current.preferredYoutubeAudioCodec, "preferredYoutubeAudioCodec", "audioCodec", "audio_codec").lowercase().let {
                    if (it == "m4a") "aac" else it
                }
            },
            formatSortingEnabled = bool(current.formatSortingEnabled, "formatSortingEnabled", "sortFormats", "format_sorting", "use_format_sorting"),
            videoFormatSort = string(current.videoFormatSort, "videoFormatSort", "videoFormatSortOrder"),
            audioFormatSort = string(current.audioFormatSort, "audioFormatSort", "audioFormatSortOrder"),
            splitByChapters = bool(current.splitByChapters, "splitByChapters", "splitChapters", "split_chapters"),
            forceKeyframesAtCuts = bool(current.forceKeyframesAtCuts, "forceKeyframesAtCuts", "forceKeyframes", "force_keyframes_at_cuts"),
            videoClipStart = string(current.videoClipStart, "videoClipStart", "clipStart", "clip_start"),
            videoClipEnd = string(current.videoClipEnd, "videoClipEnd", "clipEnd", "clip_end"),
            writeSubtitles = bool(current.writeSubtitles, "writeSubtitles", "downloadSubtitles", "subtitles", "write_subtitles", "subtitle"),
            subtitleLanguages = string(current.subtitleLanguages, "subtitleLanguages", "subtitleLangs", "subtitlesLanguages", "subs_lang", "sub_lang", "subtitle_language"),
            proxy = when (val proxyValue = value("proxy")) {
                is String -> proxyValue
                is Boolean -> if (proxyValue) string(current.proxy, "proxy_url", "proxyUrl") else ""
                else -> string(current.proxy, "proxyUrl", "proxy_url")
            },
            useCookies = bool(current.useCookies, "useCookies", "useCookie", "cookiesEnabled", "use_cookies", "cookies"),
            customUserAgent = string(current.customUserAgent, "customUserAgent", "userAgent", "user_agent_string"),
            downloadDelaySeconds = int(current.downloadDelaySeconds, "downloadDelaySeconds", "sleepInterval"),
            restrictFilenames = bool(current.restrictFilenames, "restrictFilenames", "restrict_filenames"),
            retries = int(current.retries, "retries", "retryCount"),
            fragmentRetries = int(current.fragmentRetries, "fragmentRetries", "fragmentRetryCount", "fragment_retries"),
            socketTimeoutSeconds = int(current.socketTimeoutSeconds, "socketTimeoutSeconds", "socketTimeout", "socket_timeout"),
            rateLimit = when {
                value("limit_rate") is String -> string(current.rateLimit, "limit_rate")
                bool(false, "rate_limit") -> string(current.rateLimit, "max_rate")
                else -> string(current.rateLimit, "rateLimit", "limitRate", "max_rate")
            },
            bufferSize = string(current.bufferSize, "bufferSize", "buffer_size"),
            forceIpv4 = bool(current.forceIpv4, "forceIpv4", "force_ipv4"),
            embedMetadata = bool(current.embedMetadata, "embedMetadata", "addMetadata", "embed_metadata"),
            writeDescription = bool(current.writeDescription, "writeDescription", "write_description"),
            writeInfoJson = bool(current.writeInfoJson, "writeInfoJson", "writeJson", "disable_write_info_json").let { if (source.has("disable_write_info_json")) !it else it },
            embedThumbnail = bool(current.embedThumbnail, "embedThumbnail", "embedCover", "embed_thumbnail", "video_embed_thumbnail"),
            embedSubtitles = bool(current.embedSubtitles, "embedSubtitles", "embed_subtitle", "embed_subtitles"),
            keepSubtitleFiles = when {
                source.has("keep_subtitle") -> bool(current.keepSubtitleFiles, "keep_subtitle")
                source.has("no_keep_subs") -> !bool(false, "no_keep_subs")
                else -> current.keepSubtitleFiles
            },
            writeThumbnail = bool(current.writeThumbnail, "writeThumbnail", "downloadThumbnail", "write_thumbnail", "create_thumbnail"),
            embedChapters = bool(current.embedChapters, "embedChapters", "add_chapters"),
            writeAutoSubtitles = bool(current.writeAutoSubtitles, "writeAutoSubtitles", "autoSubtitles", "write_auto_subtitles", "auto_subtitle"),
            subtitleAutoLanguages = string(current.subtitleAutoLanguages, "subtitleAutoLanguages", "autoSubtitleLanguages"),
            sponsorBlock = bool(current.sponsorBlock, "sponsorBlock", "sponsorBlockEnabled", "use_sponsorblock", "sponsorblock"),
            sponsorBlockCategories = string(current.sponsorBlockCategories, "sponsorBlockCategories", "sponsorBlockSegments", "sponsorblock_filters", "sponsorblock_categories"),
            incognito = bool(current.incognito, "incognito", "incognitoMode"),
            dontFetchData = bool(current.dontFetchData, "dontFetchData", "dont_fetch_data", "noFetchData"),
            disableFlatPlaylist = bool(current.disableFlatPlaylist, "disableFlatPlaylist", "disable_flat_playlist"),
            sponsorBlockApiUrl = string(current.sponsorBlockApiUrl, "sponsorBlockApiUrl", "sponsorblock_api_url"),
            playerClient = string(current.playerClient, "playerClient", "youtubePlayerClient", "yt_player_client").lowercase(),
            autoPoTokenProvider = bool(current.autoPoTokenProvider, "autoPoTokenProvider", "poTokenProviderEnabled"),
            extractorArgs = string(current.extractorArgs, "extractorArgs", "extractorArguments"),
            formatSort = string(current.formatSort, "formatSort", "formatSortOrder"),
            downloadArchive = bool(current.downloadArchive, "downloadArchive", "useDownloadArchive", "download_archive"),
            fetchPotPolicy = string(current.fetchPotPolicy, "fetchPotPolicy", "poTokenPolicy").lowercase(),
            youtubeOutputTemplate = string(current.youtubeOutputTemplate, "youtubeOutputTemplate", "outputTemplate", "filenameTemplate", "file_name_template", "output_template"),
            youtubeAudioOutputTemplate = string(current.youtubeAudioOutputTemplate, "youtubeAudioOutputTemplate", "audioOutputTemplate", "file_name_template_audio"),
            splitOutputByExtractor = bool(current.splitOutputByExtractor, "splitOutputByExtractor", "outputByExtractor"),
            splitOutputByPlaylist = bool(current.splitOutputByPlaylist, "splitOutputByPlaylist", "outputByPlaylist"),
            duplicatePolicy = string(current.duplicatePolicy, "duplicatePolicy", "fileExistsPolicy").lowercase(),
            useAria2c = bool(current.useAria2c, "useAria2c", "aria2cEnabled", "aria2c", "aria2"),
            useGoDownloader = bool(current.useGoDownloader, "useGoDownloader", "goDownloader", "gdlEnabled", "gdl"),
            deArrowEnabled = bool(current.deArrowEnabled, "deArrowEnabled", "deArrow", "use_dearrow"),
            lyricsEnabled = bool(current.lyricsEnabled, "lyricsEnabled", "downloadLyrics"),
            lyricsLevel = string(current.lyricsLevel, "lyricsLevel", "lyrics_level").lowercase(),
            lyricsEmbed = bool(current.lyricsEmbed, "lyricsEmbed", "embedLyrics", "embed_lyrics"),
            lyricsSaveLrc = bool(current.lyricsSaveLrc, "lyricsSaveLrc", "saveLrc", "save_lrc"),
            burnSubtitles = bool(current.burnSubtitles, "burnSubtitles", "burnSubs"),
            burnSubtitlePreset = string(current.burnSubtitlePreset, "burnSubtitlePreset").lowercase(),
            preferredVideoCodec = string(current.preferredVideoCodec, "preferredVideoCodec", "biliVideoCodec").lowercase(),
            autoRefreshExpiredUrls = bool(current.autoRefreshExpiredUrls, "autoRefreshExpiredUrls", "refreshExpiredUrls"),
            biliRetryCount = int(current.biliRetryCount, "biliRetryCount", "bilibiliRetries"),
            // A Seal/YTDLnis filename template is the imported shared/YouTube
            // template. Do not let a previously persisted Bilibili template win
            // the shared-template migration unless the backup explicitly includes
            // a Bilibili-specific filename template too.
            biliVideoNameTemplate = if (importsYoutubeFilenameTemplate && !importsBilibiliFilenameTemplate) {
                "{title}"
            } else string(current.biliVideoNameTemplate, "biliVideoNameTemplate", "bilibiliVideoTemplate"),
            biliAudioNameTemplate = string(current.biliAudioNameTemplate, "biliAudioNameTemplate", "bilibiliAudioTemplate"),
            biliMixedNameTemplate = if (importsYoutubeFilenameTemplate && !importsBilibiliFilenameTemplate) {
                "{title}"
            } else string(current.biliMixedNameTemplate, "biliMixedNameTemplate", "bilibiliMixedTemplate"),
            biliOutputContainer = string(current.biliOutputContainer, "biliOutputContainer", "biliOutputFormat", "bilibiliOutputContainer").lowercase(),
            biliDownloadCover = bool(current.biliDownloadCover, "biliDownloadCover", "downloadCover"),
            biliDownloadDanmaku = bool(current.biliDownloadDanmaku, "biliDownloadDanmaku", "downloadDanmaku"),
            biliDanmakuFormat = string(current.biliDanmakuFormat, "biliDanmakuFormat", "danmakuFormat").lowercase(),
            biliSubtitleFormat = string(current.biliSubtitleFormat, "biliSubtitleFormat", "biliSubtitleOutputFormat").lowercase(),
            biliBurnDanmaku = bool(current.biliBurnDanmaku, "biliBurnDanmaku", "burnDanmaku"),
            biliDownloadSubtitles = bool(current.biliDownloadSubtitles, "biliDownloadSubtitles", "biliSubtitles")
        )
        setYoutubeSettings(imported)
        return recognizedKeys.size
    }

    private fun settingsValueToJson(value: Any?): Any = when (value) {
        null -> org.json.JSONObject.NULL
        is String, is Number, is Boolean -> value
        is Iterable<*> -> org.json.JSONArray().also { array ->
            value.forEach { array.put(settingsValueToJson(it)) }
        }
        else -> org.json.JSONObject().also { objectValue ->
            value.javaClass.declaredFields.filterNot { it.isSynthetic || it.name.startsWith("\$") }.forEach { field ->
                runCatching {
                    field.isAccessible = true
                    objectValue.put(field.name, settingsValueToJson(field.get(value)))
                }
            }
        }
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme"); val ACCENT = stringPreferencesKey("accent")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color"); val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val DOWNLOAD_TREE_URI = stringPreferencesKey("download_tree_uri")
        val YT_MAX_CONCURRENT = intPreferencesKey("youtube_max_concurrent"); val YT_MAX_CONNECTIONS = intPreferencesKey("youtube_max_connections")
        val YT_WIFI_ONLY = booleanPreferencesKey("youtube_wifi_only"); val YT_DOWNLOAD_MODE = stringPreferencesKey("youtube_download_mode")
        val YT_CONTAINER = stringPreferencesKey("youtube_container"); val YT_AUDIO_FORMAT = stringPreferencesKey("youtube_audio_format")
        val YT_AUDIO_QUALITY = stringPreferencesKey("youtube_audio_quality")
        val CONVERT_AUDIO_FORMAT = booleanPreferencesKey("youtube_convert_audio_format")
        val PREFERRED_VIDEO_FORMAT_ID = stringPreferencesKey("youtube_preferred_video_format_id")
        val PREFERRED_AUDIO_FORMAT_ID = stringPreferencesKey("youtube_preferred_audio_format_id")
        val YOUTUBE_VIDEO_CODEC = stringPreferencesKey("youtube_video_codec")
        val YOUTUBE_AUDIO_CODEC = stringPreferencesKey("youtube_audio_codec")
        val FORMAT_SORTING_ENABLED = booleanPreferencesKey("youtube_format_sorting_enabled")
        val VIDEO_FORMAT_SORT = stringPreferencesKey("youtube_video_format_sort")
        val AUDIO_FORMAT_SORT = stringPreferencesKey("youtube_audio_format_sort")
        val AUDIO_MULTI_STREAMS = booleanPreferencesKey("youtube_audio_multi_streams")
        val SPLIT_BY_CHAPTERS = booleanPreferencesKey("youtube_split_by_chapters")
        val FORCE_KEYFRAMES = booleanPreferencesKey("youtube_force_keyframes")
        val VIDEO_CLIP_START = stringPreferencesKey("youtube_video_clip_start")
        val VIDEO_CLIP_END = stringPreferencesKey("youtube_video_clip_end")
        val YT_WRITE_SUBTITLES = booleanPreferencesKey("youtube_write_subtitles")
        val YT_SUBTITLE_LANGUAGES = stringPreferencesKey("youtube_subtitle_languages")
        val SUBTITLE_FORMAT = stringPreferencesKey("youtube_subtitle_format")
        val KEEP_SUBTITLE_FILES = booleanPreferencesKey("youtube_keep_subtitle_files")
        val YT_PROXY = stringPreferencesKey("youtube_proxy")
        val USE_COOKIES = booleanPreferencesKey("youtube_use_cookies")
        val CUSTOM_USER_AGENT = stringPreferencesKey("youtube_custom_user_agent")
        val DOWNLOAD_DELAY_SECONDS = intPreferencesKey("youtube_download_delay_seconds")
        val YT_RESTRICT_FILENAMES = booleanPreferencesKey("youtube_restrict_filenames")
        val RETRIES = intPreferencesKey("ytdlp_retries"); val FRAGMENT_RETRIES = intPreferencesKey("ytdlp_fragment_retries")
        val SOCKET_TIMEOUT = intPreferencesKey("ytdlp_socket_timeout"); val RATE_LIMIT = stringPreferencesKey("ytdlp_rate_limit")
        val BUFFER_SIZE = stringPreferencesKey("ytdlp_buffer_size"); val FORCE_IPV4 = booleanPreferencesKey("ytdlp_force_ipv4")
        val NO_CHECK_CERTIFICATES = booleanPreferencesKey("ytdlp_no_check_certificates")
        val EMBED_METADATA = booleanPreferencesKey("ytdlp_embed_metadata"); val WRITE_DESCRIPTION = booleanPreferencesKey("ytdlp_write_description")
        val WRITE_INFO_JSON = booleanPreferencesKey("ytdlp_write_info_json"); val EMBED_THUMBNAIL = booleanPreferencesKey("ytdlp_embed_thumbnail")
        val EMBED_SUBTITLES = booleanPreferencesKey("ytdlp_embed_subtitles"); val WRITE_THUMBNAIL = booleanPreferencesKey("ytdlp_write_thumbnail")
        val EMBED_CHAPTERS = booleanPreferencesKey("ytdlp_embed_chapters"); val MTIME = booleanPreferencesKey("ytdlp_mtime")
        val WRITE_AUTO_SUBTITLES = booleanPreferencesKey("ytdlp_write_auto_subtitles"); val SUBTITLE_AUTO_LANGUAGES = stringPreferencesKey("ytdlp_subtitle_auto_languages")
        val SPONSOR_BLOCK = booleanPreferencesKey("ytdlp_sponsorblock"); val SPONSOR_BLOCK_CATEGORIES = stringPreferencesKey("ytdlp_sponsorblock_categories")
        val PLAYER_CLIENT = stringPreferencesKey("ytdlp_player_client")
        val PLAYER_CLIENT_PROFILES = stringPreferencesKey("ytdlp_player_client_profiles")
        val AUTO_PO_TOKEN_PROVIDER = booleanPreferencesKey("ytdlp_auto_po_token_provider")
        val EXTRACTOR_ARGS = stringPreferencesKey("ytdlp_extractor_args")
        val FORMAT_SORT = stringPreferencesKey("ytdlp_format_sort"); val DOWNLOAD_ARCHIVE = booleanPreferencesKey("ytdlp_download_archive")
        val FETCH_POT_POLICY = stringPreferencesKey("ytdlp_fetch_pot_policy")
        val YOUTUBE_OUTPUT_TEMPLATE = stringPreferencesKey("youtube_output_template")
        val YOUTUBE_AUDIO_OUTPUT_TEMPLATE = stringPreferencesKey("youtube_audio_output_template")
        val SPLIT_OUTPUT_BY_EXTRACTOR = booleanPreferencesKey("youtube_split_output_by_extractor")
        val SPLIT_OUTPUT_BY_PLAYLIST = booleanPreferencesKey("youtube_split_output_by_playlist")
        val DOWNLOAD_ARCHIVE_FILE_NAME = stringPreferencesKey("youtube_download_archive_file_name")
        val USE_ARIA2C = booleanPreferencesKey("youtube_use_aria2c")
        val USE_GO_DOWNLOADER = booleanPreferencesKey("youtube_use_go_downloader")
        val DEARROW_ENABLED = booleanPreferencesKey("youtube_dearrow_enabled")
        val LYRICS_ENABLED = booleanPreferencesKey("youtube_lyrics_enabled")
        val LYRICS_LEVEL = stringPreferencesKey("youtube_lyrics_level")
        val LYRICS_EMBED = booleanPreferencesKey("youtube_lyrics_embed")
        val LYRICS_SAVE_LRC = booleanPreferencesKey("youtube_lyrics_save_lrc")
        val LYRICS_PROVIDER_ORDER = stringPreferencesKey("youtube_lyrics_provider_order")
        val BURN_SUBTITLES = booleanPreferencesKey("youtube_burn_subtitles")
        val BURN_SUBTITLE_PRESET = stringPreferencesKey("youtube_burn_subtitle_preset")
        val COMMAND_TEMPLATES = stringPreferencesKey("youtube_command_templates")
        val SELECTED_COMMAND_TEMPLATE = stringPreferencesKey("youtube_selected_command_template")
        val DUPLICATE_POLICY = stringPreferencesKey("download_duplicate_policy"); val PREFERRED_CODEC = stringPreferencesKey("bili_preferred_codec")
        val AUTO_REFRESH_URLS = booleanPreferencesKey("bili_auto_refresh_urls"); val BILI_RETRIES = intPreferencesKey("bili_retry_count")
        val BILI_VIDEO_TEMPLATE = stringPreferencesKey("bili_video_name_template"); val BILI_AUDIO_TEMPLATE = stringPreferencesKey("bili_audio_name_template")
        val BILI_MIXED_TEMPLATE = stringPreferencesKey("bili_mixed_name_template"); val BILI_COVER = booleanPreferencesKey("bili_default_cover")
        val BILI_OUTPUT_CONTAINER = stringPreferencesKey("bili_output_container")
        val BILI_DANMAKU_FORMAT = stringPreferencesKey("bili_danmaku_format")
        val BILI_SUBTITLE_FORMAT = stringPreferencesKey("bili_subtitle_format")
        val BILI_BURN_DANMAKU = booleanPreferencesKey("bili_burn_danmaku")
        val BILI_DANMAKU = booleanPreferencesKey("bili_default_danmaku"); val BILI_SUBTITLES = booleanPreferencesKey("bili_default_subtitles")
        val BILI_MP4_EXT = stringPreferencesKey("bili_mp4_extension"); val BILI_FLV_EXT = stringPreferencesKey("bili_flv_extension")
        val METERED_NETWORKS = booleanPreferencesKey("download_metered_networks"); val CLEANUP_PARTIAL = booleanPreferencesKey("cleanup_partial_files")
        val NOTIFY_COMPLETION = booleanPreferencesKey("download_notify_completion")
        val EXTRA_DOWNLOAD_ARGS = stringPreferencesKey("extra_download_args")
        val RECODE_VIDEO_FORMAT = stringPreferencesKey("recode_video_format")
        val REMUX_VIDEO_FORMAT = stringPreferencesKey("remux_video_format")
        val THUMBNAIL_FORMAT = stringPreferencesKey("thumbnail_format")
        val INCOGNITO = booleanPreferencesKey("download_incognito")
        val DONT_FETCH_DATA = booleanPreferencesKey("download_dont_fetch_data")
        val DISABLE_FLAT_PLAYLIST = booleanPreferencesKey("disable_flat_playlist")
        val SPONSOR_BLOCK_API_URL = stringPreferencesKey("sponsorblock_api_url")
    }
}
