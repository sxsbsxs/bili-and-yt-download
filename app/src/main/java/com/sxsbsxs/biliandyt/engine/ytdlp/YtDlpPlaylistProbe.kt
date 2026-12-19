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

/** Expands a YouTube playlist into selectable, flat video entries without downloading media. */
class YtDlpPlaylistProbe(
    context: Context,
    private val cookieVault: CookieVault
) {
    private val appContext = context.applicationContext
    private val settingsStore = AppSettingsStore(appContext)

    suspend fun probe(url: String): YtDlpPlaylistInfo = withContext(Dispatchers.IO) {
        val parsedUrl = runCatching { java.net.URI(url) }.getOrNull()
            ?: throw IllegalArgumentException("YouTube 播放列表链接无效")
        val host = parsedUrl.host.orEmpty().lowercase()
        val scheme = parsedUrl.scheme?.lowercase()
        require((scheme == "http" || scheme == "https") &&
            (host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be") &&
            parsedUrl.rawQuery.orEmpty().split("&").any {
                it.substringBefore("=") == "list" && it.substringAfter("=", "").isNotBlank()
            }
        ) { "YouTube 播放列表链接无效" }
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
            "noplaylist" to false,
            "extract_flat" to true,
            "ignoreerrors" to true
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

            val python = Python.getInstance()
            val ytDlpModule = python.getModule("yt_dlp")
            val youtubeDlClass = ytDlpModule.get("YoutubeDL")
                ?: throw IllegalStateException("yt-dlp Python 模块缺少 YoutubeDL 类")
            val ydl = youtubeDlClass.call(YtDlpPythonOptions.toPythonDict(python, options))
            val rawInfo = ydl.callAttr("extract_info", url, false)
                ?: throw IllegalStateException("yt-dlp 没有返回播放列表信息")
            val safeInfo = ydl.callAttr("sanitize_info", rawInfo)
            val json = python.getModule("json").callAttr("dumps", safeInfo).toString()
            YtDlpPlaylistParser.parse(JSONObject(json))
        } catch (error: Exception) {
            throw IllegalStateException(
                error.message?.takeIf(String::isNotBlank) ?: "YouTube 播放列表解析失败",
                error
            )
        } finally {
            cookieFile?.delete()
        }
    }
}
