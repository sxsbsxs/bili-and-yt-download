package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import com.chaquo.python.Python
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.domain.media.MediaChapter
import com.sxsbsxs.biliandyt.domain.media.MediaMetadata
import com.sxsbsxs.biliandyt.domain.media.SubtitleTrack
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import com.sxsbsxs.biliandyt.security.NetscapeCookieCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Reads source metadata through the same embedded yt-dlp Python runtime used by downloads.
 * No download is started: extract_info is explicitly called with download=false.
 */
class YtDlpMetadataProbe(
    context: Context,
    private val cookieVault: CookieVault
) {
    private val appContext = context.applicationContext
    private val settingsStore = AppSettingsStore(appContext)

    suspend fun probe(url: String): MediaMetadata = withContext(Dispatchers.IO) {
        require(url.startsWith("https://") || url.startsWith("http://")) {
            "YouTube 链接格式无效"
        }
        if (!Python.isStarted()) {
            val detail = com.sxsbsxs.biliandyt.BiliAndYtApplication.ytDlpInitializationError
            throw IllegalStateException(
                detail?.let { "yt-dlp 初始化失败：$it" }
                    ?: "yt-dlp Python 运行时尚未启动。请检查安装包是否完整，然后重新打开应用。"
            )
        }

        val settings = settingsStore.youtubeSettings.first()
        val pluginDirectories = YtDlpPluginInstaller.install(appContext)
        val options = linkedMapOf<String, Any>(
            "quiet" to true,
            "no_warnings" to true,
            "skip_download" to true,
            "noplaylist" to true,
            "extract_flat" to false,
            "ignoreerrors" to false
        )
        options["plugin_dirs"] = pluginDirectories.map { it.absolutePath }
        options["retries"] = settings.retries
        options["fragment_retries"] = settings.fragmentRetries
        options["socket_timeout"] = settings.socketTimeoutSeconds
        if (settings.forceIpv4) options["force_ipv4"] = true
        if (settings.noCheckCertificates) options["nocheckcertificate"] = true
        if (settings.proxy.isNotBlank()) options["proxy"] = settings.proxy
        val extractorOptions = linkedMapOf<String, Any>()
        val youtubeExtractorOptions = linkedMapOf<String, Any>()
        if (settings.playerClient != "default") {
            youtubeExtractorOptions["player_client"] = listOf(settings.playerClient)
        }
        if (settings.fetchPotPolicy != "auto") {
            youtubeExtractorOptions["fetch_pot"] = listOf(settings.fetchPotPolicy)
        }
        if (settings.extractorArgs.isNotBlank()) {
            settings.extractorArgs.split(';').forEach { entry ->
                val extractor = entry.substringBefore(':').trim()
                val assignments = entry.substringAfter(':', "").split(',')
                if (extractor.isNotBlank()) {
                    val values = linkedMapOf<String, Any>()
                    assignments.forEach { assignment ->
                        val key = assignment.substringBefore('=').trim()
                        val value = assignment.substringAfter('=', "").trim()
                        if (key.matches(Regex("[A-Za-z0-9_-]+")) && value.isNotBlank()) {
                            values[key] = value.split(',').filter(String::isNotBlank)
                        }
                    }
                    if (values.isNotEmpty()) {
                        if (extractor == "youtube") youtubeExtractorOptions.putAll(values)
                        else extractorOptions[extractor] = values
                    }
                }
            }
        }
        if (youtubeExtractorOptions.isNotEmpty()) extractorOptions["youtube"] = youtubeExtractorOptions
        if (extractorOptions.isNotEmpty()) options["extractor_args"] = extractorOptions

        var cookieFile: File? = null
        try {
            cookieVault.read(CookieAccount.YOUTUBE)
                ?.takeIf(String::isNotBlank)
                ?.let { cookie ->
                    if (NetscapeCookieCodec.parse(cookie).isNotEmpty()) {
                        cookieFile = File(
                            appContext.cacheDir,
                            "youtube-probe-${UUID.randomUUID()}.cookies.txt"
                        ).apply {
                            writeText(cookie.trimEnd() + "\n", Charsets.UTF_8)
                            setReadable(false, false)
                            setReadable(true, true)
                        }
                        options["cookiefile"] = cookieFile!!.absolutePath
                    } else {
                        options["http_headers"] = mapOf("Cookie" to cookie)
                    }
                }

            val python = Python.getInstance()
            val ytDlpModule = python.getModule("yt_dlp")
            val optionsDict = YtDlpPythonOptions.toPythonDict(python, options)
            val youtubeDlClass = ytDlpModule.get("YoutubeDL")
                ?: throw IllegalStateException("yt-dlp Python 模块缺少 YoutubeDL 类")
            val ydl = youtubeDlClass.call(optionsDict)
            val rawInfo = ydl.callAttr("extract_info", url, false)
                ?: throw IllegalStateException("yt-dlp 没有返回媒体信息")
            val safeInfo = ydl.callAttr("sanitize_info", rawInfo)
            val json = python.getModule("json").callAttr("dumps", safeInfo).toString()
            parseInfo(JSONObject(json), url)
        } catch (error: Exception) {
            throw IllegalStateException(
                error.message?.takeIf(String::isNotBlank) ?: "YouTube 媒体解析失败",
                error
            )
        } finally {
            cookieFile?.delete()
        }
    }

    private fun parseInfo(info: JSONObject, fallbackUrl: String): MediaMetadata {
        val title = info.optString("title").takeIf(String::isNotBlank)
            ?: throw IllegalStateException("解析结果缺少视频标题")
        val formats = YtDlpFormatParser.parse(info)
        if (formats.isEmpty()) {
            throw IllegalStateException("已取得视频信息，但源站没有返回可用格式")
        }

        val subtitles = linkedMapOf<String, List<SubtitleTrack>>()
        val subtitleObject = info.optJSONObject("subtitles")
        if (subtitleObject != null) {
            for (language in subtitleObject.keys()) {
                val entries = subtitleObject.optJSONArray(language) ?: continue
                val tracks = buildList {
                    for (index in 0 until entries.length()) {
                        val item = entries.optJSONObject(index) ?: continue
                        val trackUrl = item.optString("url").takeIf(String::isNotBlank) ?: continue
                        add(
                            SubtitleTrack(
                                language = language,
                                name = item.optString("name").takeIf(String::isNotBlank),
                                url = trackUrl,
                                extension = item.optString("ext").takeIf(String::isNotBlank)
                            )
                        )
                    }
                }
                if (tracks.isNotEmpty()) subtitles[language] = tracks
            }
        }

        val chapters = info.optJSONArray("chapters")?.let { values ->
            buildList {
                for (index in 0 until values.length()) {
                    val item = values.optJSONObject(index) ?: continue
                    val start = item.optDouble("start_time", Double.NaN)
                    val end = item.optDouble("end_time", Double.NaN)
                    if (start.isNaN() || end.isNaN() || start < 0 || end < start) continue
                    add(
                        MediaChapter(
                            title = item.optString("title").ifBlank { "章节 ${index + 1}" },
                            startSeconds = start,
                            endSeconds = end
                        )
                    )
                }
            }
        }.orEmpty()

        return MediaMetadata(
            id = info.optString("id").takeIf(String::isNotBlank),
            webpageUrl = info.optString("webpage_url").takeIf(String::isNotBlank) ?: fallbackUrl,
            title = title,
            description = info.optString("description").takeIf(String::isNotBlank),
            uploader = info.optString("uploader").takeIf(String::isNotBlank)
                ?: info.optString("channel").takeIf(String::isNotBlank),
            uploaderUrl = info.optString("uploader_url").takeIf(String::isNotBlank)
                ?: info.optString("channel_url").takeIf(String::isNotBlank),
            thumbnailUrl = info.optString("thumbnail").takeIf(String::isNotBlank),
            durationSeconds = info.optDouble("duration", Double.NaN)
                .takeIf { it.isFinite() && it >= 0 }?.toLong(),
            liveStatus = info.optString("live_status").takeIf(String::isNotBlank),
            extractor = info.optString("extractor").takeIf(String::isNotBlank) ?: "yt-dlp",
            formats = formats,
            subtitles = subtitles,
            chapters = chapters
        )
    }
}
