package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import com.chaquo.python.Python
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistInfo
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistEntry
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

/** Parses URL playlists and YTDLnis-style YouTube search results with the same yt-dlp path. */
class YtDlpPlaylistProbe(
    context: Context,
    private val cookieVault: CookieVault
) {
    private val appContext = context.applicationContext
    private val settingsStore = AppSettingsStore(appContext)
    private val youtubeCookieProfiles = YoutubeCookieProfileStore(appContext)

    suspend fun probe(url: String): YtDlpPlaylistInfo {
        require(YtDlpProbeOptions.isSafeHttpUrl(url)) {
            "链接必须是有效的 HTTP 或 HTTPS 地址。"
        }
        return extractCollection(
            target = url,
            policyUrl = url,
            fallbackUrl = url,
            searchQuery = null
        )
    }

    suspend fun search(query: String): YtDlpPlaylistInfo {
        val normalizedQuery = YtDlpSearchQuery.normalize(query)
        val searchTarget = YtDlpSearchQuery.toYoutubeSearchTarget(normalizedQuery)
        val resultsUrl = YtDlpSearchQuery.toYoutubeResultsUrl(normalizedQuery)
        return extractCollection(
            target = searchTarget,
            policyUrl = "https://www.youtube.com/",
            fallbackUrl = resultsUrl,
            searchQuery = normalizedQuery
        )
    }

    private suspend fun extractCollection(
        target: String,
        policyUrl: String,
        fallbackUrl: String,
        searchQuery: String?
    ): YtDlpPlaylistInfo = withContext(Dispatchers.IO) {
        require(YtDlpProbeOptions.isSafeHttpUrl(policyUrl)) {
            "解析来源必须是有效的 HTTP 或 HTTPS 地址。"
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
        val quickJsPath = if (YtDlpProbeOptions.isYoutubeUrl(policyUrl)) {
            YtDlpJavaScriptRuntime.quickJsPath(appContext)
        } else {
            null
        }
        val options = YtDlpProbeOptions.build(
            settings = settings,
            pluginDirectories = pluginDirectories.map { it.absolutePath },
            url = policyUrl,
            playlist = true,
            quickJsPath = quickJsPath
        )

        val poTokenLease = if (settings.autoPoTokenProvider && YtDlpProbeOptions.isYoutubeUrl(policyUrl)) {
            YtdlpPoTokenServer.acquire(appContext, Python.getInstance())
        } else null
        var cookieFile: File? = null
        try {
            if (settings.useCookies && YtDlpProbeOptions.isYoutubeUrl(policyUrl)) {
                val profileCookies = youtubeCookieProfiles.readEnabledCookieText()
                val cookieText = profileCookies ?: cookieVault.read(CookieAccount.YOUTUBE)
                cookieText?.takeIf(String::isNotBlank)?.let { cookie ->
                    if (NetscapeCookieCodec.parse(cookie).isNotEmpty()) {
                        cookieFile = File(
                            appContext.cacheDir,
                            "youtube-playlist-" + UUID.randomUUID() + ".cookies.txt"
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
            val youtubeDlClass = ytDlpModule.get("YoutubeDL")
                ?: throw IllegalStateException("yt-dlp Python 模块缺少 YoutubeDL 类")
            val ydl = youtubeDlClass.call(YtDlpPythonOptions.toPythonDict(python, options))
            val rawInfo = ydl.callAttr("extract_info", target, false)
                ?: throw IllegalStateException(
                    if (searchQuery == null) "yt-dlp 没有返回播放列表信息" else "YouTube 搜索没有返回结果"
                )
            val safeInfo = ydl.callAttr("sanitize_info", rawInfo)
            val json = python.getModule("json").callAttr("dumps", safeInfo).toString()
            val result = YtDlpPlaylistParser.parse(JSONObject(json), fallbackUrl)
            // Flat playlist entries do not contain format IDs. Probe each item independently
            // before queueing so one unavailable quality on one video cannot break the batch.
            val enrichedEntries = mutableListOf<YtDlpPlaylistEntry>()
            for ((_, entry) in result.entries.withIndex()) {
                currentCoroutineContext().ensureActive()
                val enrichedEntry = try {
                    val rawEntry = ydl.callAttr("extract_info", entry.webpageUrl, false)
                    if (rawEntry == null) {
                        entry
                    } else {
                        val safeEntry = ydl.callAttr("sanitize_info", rawEntry)
                        val entryJson = python.getModule("json").callAttr("dumps", safeEntry).toString()
                        val formats = YtDlpFormatParser.parse(JSONObject(entryJson))
                        val choices = YtDlpFormatChoices.from(formats)
                        val choice = if (settings.downloadMode == com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings.AUDIO_ONLY) {
                            choices.firstOrNull {
                                it.kind == com.sxsbsxs.biliandyt.domain.media.MediaKind.AUDIO_ONLY
                            }
                        } else {
                            choices.firstOrNull {
                                it.kind != com.sxsbsxs.biliandyt.domain.media.MediaKind.AUDIO_ONLY
                            } ?: choices.firstOrNull()
                        }
                        if (choice == null) entry else entry.copy(
                            formatSelector = choice.selector,
                            formatSummary = choice.displayName,
                            formatOptions = choices.map {
                                com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistFormatOption(
                                    selector = it.selector,
                                    label = it.displayName,
                                    detail = it.detail
                                )
                            }
                        )
                    }
                } catch (failure: Exception) {
                    if (failure is java.util.concurrent.CancellationException) throw failure
                    entry
                }
                enrichedEntries += enrichedEntry
            }
            val enriched = result.copy(entries = enrichedEntries)
            if (searchQuery != null) {
                enriched.copy(
                    title = "搜索结果：$searchQuery",
                    sourceUrl = fallbackUrl
                )
            } else {
                enriched
            }
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (error is YtDlpNotPlaylistException && searchQuery == null) throw error
            val fallback = if (searchQuery == null) "播放列表解析失败" else "YouTube 搜索失败"
            throw IllegalStateException(
                error.message?.takeIf(String::isNotBlank) ?: fallback,
                error
            )
        } finally {
            cookieFile?.delete()
            poTokenLease?.close()
        }
    }
}
