package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import com.chaquo.python.Python
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistInfo
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import com.sxsbsxs.biliandyt.security.NetscapeCookieCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Expands a playlist from any yt-dlp-supported extractor into selectable flat entries. */
class YtDlpPlaylistProbe(
    context: Context,
    private val cookieVault: CookieVault
) {
    private val appContext = context.applicationContext
    private val settingsStore = AppSettingsStore(appContext)

    suspend fun probe(url: String): YtDlpPlaylistInfo = withContext(Dispatchers.IO) {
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
        val options = YtDlpProbeOptions.build(
            settings = settings,
            pluginDirectories = pluginDirectories.map { it.absolutePath },
            url = url,
            playlist = true
        )

        var cookieFile: File? = null
        try {
            if (YtDlpProbeOptions.isYoutubeUrl(url)) {
                cookieVault.read(CookieAccount.YOUTUBE)
                    ?.takeIf(String::isNotBlank)
                    ?.let { cookie ->
                        if (NetscapeCookieCodec.parse(cookie).isNotEmpty()) {
                            cookieFile = File(
                                appContext.cacheDir,
                                "youtube-playlist-${UUID.randomUUID()}.cookies.txt"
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
            }

            val python = Python.getInstance()
            val ytDlpModule = python.getModule("yt_dlp")
            val youtubeDlClass = ytDlpModule.get("YoutubeDL")
                ?: throw IllegalStateException("yt-dlp Python 模块缺少 YoutubeDL 类")
            val ydl = youtubeDlClass.call(YtDlpPythonOptions.toPythonDict(python, options))
            val rawInfo = ydl.callAttr("extract_info", url, false)
                ?: throw IllegalStateException("yt-dlp 没有返回播放列表信息")
            val safeInfo = ydl.callAttr("sanitize_info", rawInfo)
            val json = python.getModule("json").callAttr("dumps", safeInfo).toString()
            YtDlpPlaylistParser.parse(JSONObject(json), url)
        } catch (error: Exception) {
            if (error is YtDlpNotPlaylistException) throw error
            throw IllegalStateException(
                error.message?.takeIf(String::isNotBlank) ?: "播放列表解析失败",
                error
            )
        } finally {
            cookieFile?.delete()
        }
    }
}
