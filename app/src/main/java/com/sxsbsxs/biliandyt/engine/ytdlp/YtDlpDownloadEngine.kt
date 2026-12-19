package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import com.chaquo.python.Python
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.data.model.SourceType
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
import com.sxsbsxs.biliandyt.engine.DownloadEngine
import com.sxsbsxs.biliandyt.engine.EngineProgress
import com.sxsbsxs.biliandyt.engine.EngineResult
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import com.sxsbsxs.biliandyt.security.NetscapeCookieCodec
import com.sxsbsxs.biliandyt.security.SafeLog
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.ConcurrentLinkedDeque

/** Executes yt-dlp inside the app's embedded Python runtime. */
class YtDlpDownloadEngine(
    context: Context,
    private val cookieVault: CookieVault
) : DownloadEngine {
    private val appContext = context.applicationContext
    private val settingsStore = AppSettingsStore(appContext)

    override val engineType = EngineType.YT_DLP

    override suspend fun download(
        task: DownloadTask,
        onProgress: suspend (EngineProgress) -> Unit
    ): EngineResult = withContext(Dispatchers.IO) {
        if (!Python.isStarted()) {
            val detail = com.sxsbsxs.biliandyt.BiliAndYtApplication.ytDlpInitializationError
            throw IllegalStateException(
                detail?.let { "yt-dlp 初始化失败：$it" }
                    ?: "engine_unavailable: yt-dlp Python 运行时尚未启动，请检查安装包后重试。"
            )
        }
        val settings = settingsStore.youtubeSettings.first()
        val directory = File(
            appContext.getExternalFilesDir(null) ?: appContext.filesDir,
            "downloads"
        ).apply { check(isDirectory || mkdirs()) { "无法创建下载目录" } }
        val pluginDirectories = YtDlpPluginInstaller.install(appContext)
        val request = YtDlpRequest(task.sourceUrl)
            .addOption("--no-playlist")
            .addOption("--newline")
            // Applies to HLS/DASH fragment streams; plain HTTP files may not be splittable.
            .addOption("--concurrent-fragments", settings.maxConcurrentConnections.toString())
            .addOption("--retries", settings.retries.toString())
            .addOption("--fragment-retries", settings.fragmentRetries.toString())
            .addOption("--socket-timeout", settings.socketTimeoutSeconds.toString())
            .setOutputTemplate(File(directory, "${task.id}-${settings.youtubeOutputTemplate}.%(ext)s").absolutePath)

        pluginDirectories.forEach { request.addOption("--plugin-dirs", it.absolutePath) }
        if (task.sourceType == SourceType.YOUTUBE) {
            val quickJsPath = YtDlpJavaScriptRuntime.quickJsPath(appContext)
            request.addOption("--js-runtimes", YtDlpJavaScriptRuntime.commandArgument(quickJsPath))
        }
        if (settings.deArrowEnabled) {
            request.addOption("--use-postprocessor", "DeArrow:when=pre_process")
        }
        if (settings.lyricsEnabled) {
            val lyricsOptions = buildList {
                add("when=after_move")
                add("level=${settings.lyricsLevel}")
                add("embed=${if (settings.lyricsEmbed) 1 else 0}")
                add("lrc=${if (settings.lyricsSaveLrc) 1 else 0}")
                add("order=${settings.lyricsProviderOrder}")
            }.joinToString(";")
            request.addOption("--use-postprocessor", "Lyrics:$lyricsOptions")
        }
        if (settings.burnSubtitles) {
            request.addOption("--write-subs")
            if (settings.subtitleLanguages.isNotBlank()) request.addOption("--sub-langs", settings.subtitleLanguages)
            request.addOption("--use-postprocessor", "BurnSubs:when=after_move;preset=${settings.burnSubtitlePreset}")
        }
        if (settings.useAria2c) {
            Aria2cRuntime.install(appContext)
            request.addOption("--downloader", "aria2c")
            request.addOption("--downloader", "dash,m3u8:native")
            request.addOption("--downloader-args", "aria2c:--file-allocation=none --summary-interval=0")
        }
        if (settings.forceIpv4) request.addOption("--force-ipv4")
        if (settings.noCheckCertificates) request.addOption("--no-check-certificates")
        if (settings.rateLimit.isNotBlank()) request.addOption("--limit-rate", settings.rateLimit)
        if (settings.bufferSize.isNotBlank()) request.addOption("--buffer-size", settings.bufferSize)
        if (settings.embedMetadata) request.addOption("--embed-metadata")
        if (settings.embedThumbnail) request.addOption("--embed-thumbnail")
        if (settings.writeThumbnail) request.addOption("--write-thumbnail")
        if (settings.embedSubtitles) request.addOption("--embed-subs")
        if (settings.embedChapters) request.addOption("--embed-chapters") else request.addOption("--no-embed-chapters")
        if (settings.mtime) request.addOption("--mtime")
        if (settings.writeDescription) request.addOption("--write-description")
        if (!settings.writeInfoJson) request.addOption("--no-write-info-json")
        if (settings.writeAutoSubtitles) {
            request.addOption("--write-auto-subs")
            request.addOption("--sub-langs", settings.subtitleAutoLanguages)
        }
        if (settings.sponsorBlock) {
            request.addOption("--sponsorblock-mark", settings.sponsorBlockCategories)
        }
        if (settings.formatSort.isNotBlank()) request.addOption("--format-sort", settings.formatSort)
        val youtubeExtractorArgs = buildList {
            if (settings.fetchPotPolicy != "auto") add("fetch_pot=${settings.fetchPotPolicy}")
            add(
                if (settings.playerClient == "default") {
                    "player_client=default,web_safari"
                } else {
                    "player_client=${settings.playerClient}"
                }
            )
        }.joinToString(",")
        val extractorArgs = buildList {
            if (youtubeExtractorArgs.isNotBlank()) add("youtube:$youtubeExtractorArgs")
            if (settings.extractorArgs.isNotBlank()) add(settings.extractorArgs.trim())
        }.joinToString(";")
        if (extractorArgs.isNotBlank()) {
            request.addOption("--extractor-args", extractorArgs)
        }
        if (settings.downloadArchive) {
            val archive = File(appContext.filesDir, "yt-dlp-download-archive.txt")
            request.addOption("--download-archive", archive.absolutePath)
        }
        if (settings.duplicatePolicy == "skip") request.addOption("--no-overwrites")

        configureMediaRequest(request, task, settings)
        settings.commandTemplates.firstOrNull { it.id == settings.selectedCommandTemplateId }
            ?.let { template ->
                YoutubeSettingsValidation.commandTemplateOptions(template.arguments).forEach { (option, argument) ->
                    if (argument == null) request.addOption(option)
                    else request.addOption(option, argument)
                }
            }

        if (settings.restrictFilenames) {
            request.addOption("--restrict-filenames")
        }
        if (settings.proxy.isNotBlank()) {
            request.addOption("--proxy", settings.proxy)
        }

        var temporaryCookieFile: File? = null
        try {
            if (task.sourceType == SourceType.YOUTUBE) {
                cookieVault.read(CookieAccount.YOUTUBE)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { storedCookies ->
                        if (NetscapeCookieCodec.parse(storedCookies).isNotEmpty()) {
                            temporaryCookieFile = File(
                                appContext.cacheDir,
                                "youtube-cookies-${task.id}.txt"
                            ).apply {
                                writeText(storedCookies.trimEnd() + "\n", Charsets.UTF_8)
                                setReadable(false, false)
                                setReadable(true, true)
                            }
                            request.addOption("--cookies", temporaryCookieFile!!.absolutePath)
                        } else {
                            // WebView exposes a Cookie request-header value, not Netscape metadata.
                            request.addOption("--add-header", "Cookie: $storedCookies")
                        }
                    }
            }

            val recentOutput = ConcurrentLinkedDeque<String>()
            val callback = DownloadProgressCallback { progress, eta, line ->
                line?.takeIf { it.isNotBlank() }?.let { raw ->
                    val safeLine = SafeLog.redact(raw)
                        .replace(Regex("""https?://\S+"""), "[URL]")
                        .take(240)
                    if (safeLine.isNotBlank()) {
                        recentOutput.addLast(safeLine)
                        while (recentOutput.size > 8) recentOutput.pollFirst()
                    }
                }
                val parsed = YtDlpProgressParser.parse(line.orEmpty())
                val total = parsed.totalBytes
                val percent = parsed.percent
                    ?: progress.takeIf { it.isFinite() }?.coerceIn(0f, 100f)
                    ?: 0f
                val downloaded = parsed.downloadedBytes
                    ?: total?.let { (it * percent / 100f).toLong() }
                    ?: 0L
                val phase = if (parsed.merging) {
                    com.sxsbsxs.biliandyt.engine.EnginePhase.MERGING
                } else {
                    com.sxsbsxs.biliandyt.engine.EnginePhase.TRANSFERRING
                }
                runBlocking {
                    onProgress(EngineProgress(
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        bytesPerSecond = parsed.bytesPerSecond ?: 0L,
                        progressPercent = percent,
                        phase = phase
                    ))
                }
            }

            val future = YtDlp.executeAsync(request, callback)
            val response = try {
                runInterruptible { future.get() }
            } catch (cancelled: CancellationException) {
                future.cancel(true)
                throw cancelled
            } catch (failure: ExecutionException) {
                throw (failure.cause ?: failure)
            }
            if (!response.isSuccess) {
                val details = recentOutput.toList().takeLast(6).joinToString(" | ")
                throw IllegalStateException(
                    buildString {
                        append("yt-dlp 下载失败，退出码：${response.exitCode}")
                        if (details.isNotBlank()) append("；引擎输出：").append(details)
                    }
                )
            }

            val sidecarExtensions = setOf(
                "part", "ytdl", "vtt", "srt", "ass", "lrc", "ttml",
                "json", "jpg", "jpeg", "png", "webp"
            )
            val output = directory.listFiles()
                ?.filter { file ->
                    file.isFile &&
                        file.name.startsWith(task.id) &&
                        file.extension.lowercase() !in sidecarExtensions &&
                        !file.name.endsWith(".part")
                }
                ?.maxByOrNull { it.lastModified() }
                ?: throw IllegalStateException("yt-dlp 已结束，但没有找到媒体输出文件")
            if (output.length() <= 0L) throw IllegalStateException("yt-dlp 输出文件为空")
            onProgress(EngineProgress(output.length(), output.length(), 0L, 100f, com.sxsbsxs.biliandyt.engine.EnginePhase.POST_PROCESSING))
            EngineResult(output.absolutePath)
        } finally {
            temporaryCookieFile?.delete()
        }
    }

    private fun configureMediaRequest(
        request: YtDlpRequest,
        task: DownloadTask,
        settings: YoutubeDownloadSettings
    ) {
        val explicitFormat = task.format?.takeIf { it.isNotBlank() }
        if (explicitFormat != null) {
            if (explicitFormat.startsWith("audio:")) {
                request.addOption("-f", explicitFormat.removePrefix("audio:"))
                request.addOption("-x")
                request.addOption("--audio-format", settings.audioFormat)
                request.addOption("--audio-quality", settings.audioQuality)
                return
            }
            // A source-probed format chosen for this task takes priority over global defaults.
            request.addOption("-f", explicitFormat)
            request.addOption("--merge-output-format", settings.container)
            addSubtitleOptions(request, settings)
            return
        }

        if (settings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY) {
            request.addOption("-f", "bestaudio/best")
            request.addOption("-x")
            request.addOption("--audio-format", settings.audioFormat)
            request.addOption("--audio-quality", settings.audioQuality)
            return
        }

        request.addOption("-f", formatSelector(task.quality))
        request.addOption("--merge-output-format", settings.container)
        addSubtitleOptions(request, settings)
    }

    private fun addSubtitleOptions(request: YtDlpRequest, settings: YoutubeDownloadSettings) {
        if (!settings.writeSubtitles) return
        request.addOption("--write-sub")
        if (settings.subtitleLanguages.isNotBlank()) {
            request.addOption("--sub-lang", settings.subtitleLanguages)
        }
    }

    internal fun formatSelector(quality: String?): String {
        val height = quality
            ?.filter(Char::isDigit)
            ?.toIntOrNull()
            ?.takeIf { it in 144..4320 }
        return if (height != null) {
            "bestvideo[height<=$height]+bestaudio/best[height<=$height]"
        } else {
            "bestvideo+bestaudio/best"
        }
    }
}
