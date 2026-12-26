package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import com.chaquo.python.Python
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistInfo
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import com.sxsbsxs.biliandyt.security.NetscapeCookieCodec
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Flat, fast playlist/channel fetch used by Observe Sources (never enriches each item). */
class ObserveSourceChecker(private val context: Context) {
    private val appContext = context.applicationContext
    private val cookieVault = CookieVault(appContext)
    private val youtubeCookieProfiles = YoutubeCookieProfileStore(appContext)

    suspend fun fetchLatest(url: String, limit: Int = 30): YtDlpPlaylistInfo = withContext(Dispatchers.IO) {
        require(YtDlpProbeOptions.isSafeHttpUrl(url)) { "链接必须是有效的 HTTP 或 HTTPS 地址。" }
        check(Python.isStarted()) {
            com.sxsbsxs.biliandyt.BiliAndYtApplication.ytDlpInitializationError
                ?: "yt-dlp Python 运行时尚未启动，请稍后重试。"
        }
        val settings = AppSettingsStore(appContext).youtubeSettings.first()
        val pluginDirectories = YtDlpPluginInstaller.install(appContext).map { it.absolutePath }
        val quickJsPath = if (YtDlpProbeOptions.isYoutubeUrl(url)) {
            YtDlpJavaScriptRuntime.quickJsPath(appContext)
        } else null
        val options = YtDlpProbeOptions.build(
            settings = settings,
            pluginDirectories = pluginDirectories,
            url = url,
            playlist = true,
            quickJsPath = quickJsPath
        )
        options["extract_flat"] = true
        options["playlistend"] = limit.coerceIn(1, 100)
        options["skip_download"] = true

        var cookieFile: File? = null
        try {
            if (settings.useCookies && YtDlpProbeOptions.isYoutubeUrl(url)) {
                val cookieText = youtubeCookieProfiles.readEnabledCookieText() ?: cookieVault.read(CookieAccount.YOUTUBE)
                if (!cookieText.isNullOrBlank() && NetscapeCookieCodec.parse(cookieText).isNotEmpty()) {
                    cookieFile = File(appContext.cacheDir, "observe-${UUID.randomUUID()}.cookies.txt").apply {
                        writeText(cookieText.trimEnd() + "\n", Charsets.UTF_8)
                        setReadable(false, false)
                        setReadable(true, true)
                    }
                    options["cookiefile"] = cookieFile!!.absolutePath
                }
            }
            val python = Python.getInstance()
            val ydl = python.getModule("yt_dlp").get("YoutubeDL")!!.call(YtDlpPythonOptions.toPythonDict(python, options))
            val raw = ydl.callAttr("extract_info", url, false)
                ?: throw IllegalStateException("没有获取到该来源的内容，请确认链接是公开频道或播放列表。")
            val safeInfo = ydl.callAttr("sanitize_info", raw)
            val json = python.getModule("json").callAttr("dumps", safeInfo).toString()
            val root = JSONObject(json)
            val parsed = try {
                YtDlpPlaylistParser.parse(root, url)
            } catch (_: YtDlpNotPlaylistException) {
                null
            }
            if (parsed != null && parsed.entries.isNotEmpty()) return@withContext parsed
            if (parsed != null && root.optJSONArray("entries") != null) return@withContext parsed
            // A single video URL instead of a playlist/channel.
            val singleUrl = root.optString("webpage_url").ifBlank { url }
            val singleId = root.optString("id").ifBlank { singleUrl }
            return@withContext (parsed ?: com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistInfo(
                id = root.optString("id").takeIf(String::isNotBlank),
                title = root.optString("title").ifBlank { url },
                uploader = root.optString("uploader").takeIf(String::isNotBlank),
                totalEntries = 1,
                entries = emptyList(),
                sourceUrl = url
            )).copy(
                entries = listOf(
                    com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistEntry(
                        id = singleId,
                        webpageUrl = singleUrl,
                        title = root.optString("title").ifBlank { singleUrl },
                        thumbnailUrl = root.optString("thumbnail").takeIf(String::isNotBlank),
                        durationSeconds = null,
                        uploader = root.optString("uploader").takeIf(String::isNotBlank)
                    )
                ),
                totalEntries = 1
            )
        } finally {
            cookieFile?.delete()
        }
    }
}
