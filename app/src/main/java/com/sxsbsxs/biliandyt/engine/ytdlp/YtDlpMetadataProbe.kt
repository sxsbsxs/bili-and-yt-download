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
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
    private val youtubeCookieProfiles = YoutubeCookieProfileStore(appContext)

    suspend fun probe(url: String): MediaMetadata = withContext(Dispatchers.IO) {
        require(YtDlpProbeOptions.isSafeHttpUrl(url)) {
            "链接必须是有效的 HTTP 或 HTTPS 地址。"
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
        val quickJsPath = if (YtDlpProbeOptions.isYoutubeUrl(url)) {
            YtDlpJavaScriptRuntime.quickJsPath(appContext)
        } else {
            null
        }
        val options = YtDlpProbeOptions.build(
            settings = settings,
            pluginDirectories = pluginDirectories.map { it.absolutePath },
            url = url,
            playlist = false,
            quickJsPath = quickJsPath
        )

        val poTokenLease = if (settings.autoPoTokenProvider && YtDlpProbeOptions.isYoutubeUrl(url)) {
            YtdlpPoTokenServer.acquire(appContext, Python.getInstance())
        } else null
        var cookieFile: File? = null
        try {
            if (settings.useCookies && YtDlpProbeOptions.isYoutubeUrl(url)) {
                val profileCookies = youtubeCookieProfiles.readEnabledCookieText()
                val cookieText = profileCookies ?: cookieVault.read(CookieAccount.YOUTUBE)
                cookieText?.takeIf(String::isNotBlank)?.let { cookie ->
                    if (NetscapeCookieCodec.parse(cookie).isNotEmpty()) {
                        cookieFile = File(
                            appContext.cacheDir,
                            "youtube-probe-" + UUID.randomUUID() + ".cookies.txt"
                        ).apply {
                            writeText(cookie.trimEnd() + "\n", Charsets.UTF_8)
                            setReadable(false, false)
                            setReadable(true, true)
                        }
                        options["cookiefile"] = cookieFile!!.absolutePath
                    } else {
                        val headers = (options["http_headers"] as? Map<String, String>).orEmpty()
                        options["http_headers"] = headers + ("Cookie" to cookie)
                    }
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
            if (error is kotlinx.coroutines.CancellationException) throw error
            throw IllegalStateException(
                error.message?.takeIf(String::isNotBlank) ?: "YouTube 媒体解析失败",
                error
            )
        } finally {
            cookieFile?.delete()
            poTokenLease?.close()
        }
    }

    suspend fun probeBatch(
        urls: List<String>,
        onResult: suspend (YtDlpBatchProbeResult) -> Unit = {}
    ): List<YtDlpBatchProbeResult> {
        val distinctUrls = urls.distinct()
        require(distinctUrls.size <= 100) {
            "一次最多逐条解析 100 个链接，请分批处理。"
        }
        val results = ArrayList<YtDlpBatchProbeResult>(distinctUrls.size)
        for (sourceUrl in distinctUrls) {
            currentCoroutineContext().ensureActive()
            val result = try {
                YtDlpBatchProbeResult(
                    sourceUrl = sourceUrl,
                    media = probe(sourceUrl),
                    error = null
                )
            } catch (failure: Exception) {
                if (failure is java.util.concurrent.CancellationException) throw failure
                YtDlpBatchProbeResult(
                    sourceUrl = sourceUrl,
                    media = null,
                    error = failure.message?.takeIf(String::isNotBlank) ?: "解析失败"
                )
            }
            results += result
            onResult(result)
        }
        return results
    }

    private fun parseInfo(info: JSONObject, fallbackUrl: String): MediaMetadata {
        val title = firstNonBlank(
            info.optString("alt_title"),
            info.optString("title"),
            info.optString("webpage_url_basename")
        ) ?: throw IllegalStateException("解析结果缺少媒体标题")

        val formats = YtDlpFormatParser.parse(info)
        val subtitles = parseSubtitleTracks(info.optJSONObject("subtitles"), automatic = false)
        val automaticCaptions = parseSubtitleTracks(info.optJSONObject("automatic_captions"), automatic = true)
        val chapters = info.optJSONArray("chapters")?.let { values ->
            buildList {
                for (index in 0 until values.length()) {
                    val item = values.optJSONObject(index) ?: continue
                    val start = item.optDouble("start_time", Double.NaN)
                    val end = item.optDouble("end_time", Double.NaN)
                    if (!start.isFinite() || !end.isFinite() || start < 0 || end < start) continue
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

        val artists = info.optJSONArray("artists").toStringList()
            .ifEmpty { listOfNotNull(info.optString("artist").takeIf(String::isNotBlank)) }
        val thumbnail = firstNonBlank(
            info.optString("thumbnail"),
            info.optJSONArray("thumbnails")?.let { thumbs ->
                thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
            }.orEmpty()
        )
        val uploader = firstNonBlank(
            artists.firstOrNull().orEmpty(),
            info.optString("creators"),
            info.optString("uploader"),
            info.optString("channel"),
            info.optString("playlist_uploader"),
            info.optString("uploader_id")
        )?.removeSuffix(" - Topic")

        return MediaMetadata(
            id = info.optString("id").takeIf(String::isNotBlank),
            webpageUrl = firstNonBlank(info.optString("webpage_url"), fallbackUrl) ?: fallbackUrl,
            title = title,
            description = info.optString("description").takeIf(String::isNotBlank),
            uploader = uploader,
            uploaderUrl = firstNonBlank(
                info.optString("uploader_url"),
                info.optString("channel_url"),
                info.optString("creator_url")
            ),
            thumbnailUrl = thumbnail,
            durationSeconds = info.optDouble("duration", Double.NaN)
                .takeIf { it.isFinite() && it >= 0 }?.toLong(),
            liveStatus = info.optString("live_status").takeIf(String::isNotBlank),
            extractor = firstNonBlank(info.optString("extractor"), info.optString("extractor_key")) ?: "yt-dlp",
            formats = formats,
            subtitles = (subtitles.keys + automaticCaptions.keys).associateWith { language ->
                (subtitles[language].orEmpty() + automaticCaptions[language].orEmpty())
                    .distinctBy { it.url }
            },
            chapters = chapters,
            extractorKey = info.optString("extractor_key").takeIf(String::isNotBlank),
            webpageUrlDomain = info.optString("webpage_url_domain").takeIf(String::isNotBlank),
            artists = artists,
            categories = info.optJSONArray("categories").toStringList(),
            tags = info.optJSONArray("tags").toStringList(),
            uploadDate = info.optString("upload_date").takeIf(String::isNotBlank),
            viewCount = info.optLong("view_count", -1L).takeIf { it >= 0 },
            likeCount = info.optLong("like_count", -1L).takeIf { it >= 0 },
            ageLimit = info.optInt("age_limit", -1).takeIf { it >= 0 },
            availability = info.optString("availability").takeIf(String::isNotBlank),
            isLive = info.optBoolean("is_live") || info.optString("live_status") in setOf("is_live", "was_live")
        )
    }

    private fun parseSubtitleTracks(
        subtitleObject: JSONObject?,
        automatic: Boolean
    ): Map<String, List<SubtitleTrack>> {
        if (subtitleObject == null) return emptyMap()
        return buildMap {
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
                                extension = item.optString("ext").takeIf(String::isNotBlank),
                                isAutomatic = automatic
                            )
                        )
                    }
                }
                if (tracks.isNotEmpty()) put(language, tracks)
            }
        }
    }

    private fun firstNonBlank(vararg values: String): String? =
        values.firstOrNull { it.isNotBlank() && it != "null" }

    private fun org.json.JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                optString(index).takeIf { it.isNotBlank() && it != "null" }?.let(::add)
            }
        }
    }

}
