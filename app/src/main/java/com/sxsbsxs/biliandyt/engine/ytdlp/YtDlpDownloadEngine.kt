package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import android.os.SystemClock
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
import com.sxsbsxs.biliandyt.storage.SafDownloadStorage
import com.sxsbsxs.biliandyt.storage.MediaStoreDownloadStorage
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import com.sxsbsxs.biliandyt.security.NetscapeCookieCodec
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileStore
import com.sxsbsxs.biliandyt.security.SafeLog
import com.sxsbsxs.biliandyt.diagnostics.DownloadLogStore
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.ConcurrentLinkedDeque


/** Serializes independent yt-dlp job starts to respect a real inter-download delay. */
internal object YtDlpDownloadStartGate {
    private val mutex = Mutex()
    private var nextStartAtElapsedRealtime = 0L

    suspend fun awaitTurn(delaySeconds: Int) {
        val spacingMillis = delaySeconds.coerceIn(0, 300) * 1_000L
        mutex.withLock {
            val now = SystemClock.elapsedRealtime()
            val remaining = (nextStartAtElapsedRealtime - now).coerceAtLeast(0L)
            if (remaining > 0L) delay(remaining)
            nextStartAtElapsedRealtime = SystemClock.elapsedRealtime() + spacingMillis
        }
    }
}

/** Executes yt-dlp inside the app's embedded Python runtime. */
class YtDlpDownloadEngine(
    context: Context,
    private val cookieVault: CookieVault
) : DownloadEngine {
    private val appContext = context.applicationContext
    private val settingsStore = AppSettingsStore(appContext)
    private val youtubeCookieProfiles = YoutubeCookieProfileStore(appContext)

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
        DownloadLogStore.append(
            appContext,
            task.id,
            "开始 yt-dlp 任务：" + (task.title ?: task.sourceUrl)
        )
        val directory = File(
            appContext.getExternalFilesDir(null) ?: appContext.filesDir,
            "downloads"
        ).apply { check(isDirectory || mkdirs()) { "无法创建下载目录" } }
        val pluginDirectories = YtDlpPluginInstaller.install(appContext)
        val ffmpegExecutable = YtDlpFfmpegRuntime.install(appContext)
        DownloadLogStore.append(appContext, task.id, YtDlpFfmpegRuntime.verify(ffmpegExecutable))
        val explicitFormat = task.format?.takeIf { it.isNotBlank() }
        val audioOnlyOutput = if (explicitFormat != null) {
            explicitFormat.startsWith("audio:")
        } else {
            settings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY
        }
        val configuredTemplate = settings.youtubeOutputTemplate
        val mediaTemplate = com.sxsbsxs.biliandyt.storage.FileNameTemplate
            .toYtDlpTemplate(configuredTemplate)
        val outputSegments = buildList {
            if (settings.splitOutputByExtractor) add("%(extractor_key)s")
            if (settings.splitOutputByPlaylist) add("%(playlist_title)s")
            add("${task.id}-$mediaTemplate.%(ext)s")
        }
        val outputTemplate = File(directory, outputSegments.joinToString(File.separator)).absolutePath
        val request = YtDlpRequest(task.sourceUrl)
            .addOption(if (Regex("[?&]list=").containsMatchIn(task.sourceUrl)) "--yes-playlist" else "--no-playlist")
            .addOption("--newline")
            // Applies to HLS/DASH fragment streams; plain HTTP files may not be splittable.
            .addOption("--concurrent-fragments", settings.maxConcurrentConnections.toString())
            .addOption("--retries", settings.retries.toString())
            .addOption("--fragment-retries", settings.fragmentRetries.toString())
            .addOption("--socket-timeout", settings.socketTimeoutSeconds.toString())
            .setOutputTemplate(outputTemplate)

        request.addOption("--ffmpeg-location", ffmpegExecutable.absolutePath)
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
            request.addOption("--use-postprocessor", "BurnSubs:when=after_move;preset=${settings.burnSubtitlePreset}")
        }
        if (settings.splitByChapters) request.addOption("--split-chapters")
        if (settings.videoClipStart.isNotBlank() || settings.videoClipEnd.isNotBlank()) {
            request.addOption("--download-sections", "*${settings.videoClipStart.ifBlank { "0" }}-${settings.videoClipEnd}")
            request.addOption("--force-keyframes-at-cuts")
        } else if (settings.forceKeyframesAtCuts) {
            request.addOption("--force-keyframes-at-cuts")
        }
        if (settings.audioMultiStreams) request.addOption("--audio-multistreams")
        if (settings.subtitleFormat.isNotBlank() && (settings.writeSubtitles || settings.writeAutoSubtitles || settings.embedSubtitles || settings.burnSubtitles)) {
            request.addOption("--convert-subs", settings.subtitleFormat)
        }
        if (settings.useGoDownloader) {
            // Go 多连接下载器：软链为 curl，由 yt-dlp 的 CurlFD 驱动。
            val goDownloader = GoDownloaderRuntime.install(appContext)
            val goConnections = settings.maxConcurrentConnections.coerceIn(1, 16)
            DownloadLogStore.append(appContext, task.id, GoDownloaderRuntime.verify(goDownloader))
            request.addOption("--downloader", goDownloader.absolutePath)
            request.addOption("--downloader", "dash,m3u8:native")
            request.addOption("--downloader-args", "curl:-n $goConnections --chunk-size 4M")
        } else if (settings.useAria2c) {
            Aria2cRuntime.install(appContext)
            request.addOption("--downloader", "aria2c")
            request.addOption("--downloader", "dash,m3u8:native")
            request.addOption(
                "--downloader-args",
                "aria2c:--file-allocation=none --summary-interval=0 --continue=true " +
                    "-x16 -s16 -k1M --min-split-size=1M --optimize-concurrent-downloads=true " +
                    "--auto-file-renaming=false --allow-overwrite=false --max-tries=10 --retry-wait=2"
            )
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
        if (
            settings.embedSubtitles &&
            !settings.keepSubtitleFiles
        ) {
            // Mirrors YTDLnis: after embedding, remove sidecar subtitle files
            // unless the user explicitly asks to keep them.
            request.addOption("--compat-options", "no-keep-subs")
        }
        if (settings.sponsorBlock) {
            request.addOption("--sponsorblock-mark", settings.sponsorBlockCategories)
            if (settings.sponsorBlockApiUrl.isNotBlank()) {
                request.addOption("--sponsorblock-api", settings.sponsorBlockApiUrl)
            }
        }
        if (settings.thumbnailFormat.isNotBlank() && (settings.embedThumbnail || settings.writeThumbnail)) {
            request.addOption("--convert-thumbnails", settings.thumbnailFormat)
        }
        if (settings.recodeVideoFormat.isNotBlank() && !audioOnlyOutput) {
            request.addOption("--recode-video", settings.recodeVideoFormat)
        } else if (settings.remuxVideoFormat.isNotBlank() && !audioOnlyOutput) {
            request.addOption("--remux-video", settings.remuxVideoFormat)
        }
        if (settings.extraDownloadArgs.isNotBlank()) {
            val customTokens = TerminalCommandParser.tokenize(settings.extraDownloadArgs)
            require(customTokens.none {
                it.substringBefore('=') in setOf("--cookies", "--cookies-from-browser", "--no-cookies")
            }) { "附加参数中不允许覆盖 Cookie 选项，请使用登录与 Cookie 设置。" }
            YtDlpArgumentPolicy.validate(customTokens).forEach { request.addOption(it) }
        }
        val selectedFormatSort = settings.formatSort.ifBlank {
            if (settings.formatSortingEnabled) {
                if (settings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY) {
                    settings.audioFormatSort
                } else {
                    settings.videoFormatSort
                }
            } else {
                ""
            }
        }
        if (selectedFormatSort.isNotBlank()) request.addOption("--format-sort", selectedFormatSort)
        val extractorArgs = YtDlpProbeOptions.buildExtractorArgsOption(
            settings = settings,
            url = task.sourceUrl
        )
        if (extractorArgs.isNotBlank()) {
            request.addOption("--extractor-args", extractorArgs)
        }
        if (settings.downloadArchive) {
            val archive = File(appContext.filesDir, settings.downloadArchiveFileName)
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
        if (settings.customUserAgent.isNotBlank()) {
            request.addOption("--add-header", "User-Agent: ${settings.customUserAgent}")
        }

        val poTokenLease = if (settings.autoPoTokenProvider && task.sourceType == SourceType.YOUTUBE) {
            YtdlpPoTokenServer.acquire(appContext, Python.getInstance())
        } else null
        var temporaryCookieFile: File? = null
        try {
            if (task.sourceType == SourceType.YOUTUBE && settings.useCookies) {
                val profileCookies = youtubeCookieProfiles.readEnabledCookieText()
                val storedCookies = profileCookies ?: cookieVault.read(CookieAccount.YOUTUBE)
                storedCookies?.takeIf { it.isNotBlank() }?.let { cookieText ->
                    if (NetscapeCookieCodec.parse(cookieText).isNotEmpty()) {
                        temporaryCookieFile = File(
                            appContext.cacheDir,
                            "youtube-cookies-" + task.id + ".txt"
                        ).apply {
                            writeText(cookieText.trimEnd() + "\n", Charsets.UTF_8)
                            setReadable(false, false)
                            setReadable(true, true)
                        }
                        request.addOption("--cookies", temporaryCookieFile!!.absolutePath)
                    } else {
                        request.addOption("--add-header", "Cookie: " + cookieText)
                    }
                }
            } else if (settings.useCookies) {
                val matchedCookies = youtubeCookieProfiles.readEnabledCookieTextForUrl(task.sourceUrl)
                if (!matchedCookies.isNullOrBlank() && NetscapeCookieCodec.parse(matchedCookies).isNotEmpty()) {
                    temporaryCookieFile = File(
                        appContext.cacheDir,
                        "site-cookies-" + task.id + ".txt"
                    ).apply {
                        writeText(matchedCookies.trimEnd() + "\n", Charsets.UTF_8)
                        setReadable(false, false)
                        setReadable(true, true)
                    }
                    request.addOption("--cookies", temporaryCookieFile!!.absolutePath)
                }
            }

            val recentOutput = ConcurrentLinkedDeque<String>()
            val callback = DownloadProgressCallback { progress, eta, line ->
                line?.takeIf { it.isNotBlank() }?.let { raw ->
                    DownloadLogStore.append(appContext, task.id, raw)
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

            YtDlpDownloadStartGate.awaitTurn(settings.downloadDelaySeconds)
            val future = YtDlpDirect.executeAsync(request, callback)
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
                DownloadLogStore.append(
                    appContext,
                    task.id,
                    "yt-dlp 失败，退出码：${response.exitCode}" + if (details.isNotBlank()) "；$details" else ""
                )
                throw IllegalStateException(
                    buildString {
                        append("yt-dlp 下载失败，退出码：${response.exitCode}")
                        if (details.isNotBlank()) append("；引擎输出：").append(details)
                    }
                )
            }

            val sidecarExtensions = setOf(
                "part", "ytdl",
                "vtt", "srt", "ass", "ssa", "lrc", "ttml", "dfxp", "srv1", "srv2", "srv3", "sbv", "smi", "sub",
                "json", "txt", "description", "nfo", "metadata",
                "jpg", "jpeg", "png", "webp"
            )
            val output = directory.walkTopDown()
                .filter { file ->
                    file.isFile &&
                        file.name.startsWith(task.id) &&
                        file.extension.lowercase() !in sidecarExtensions &&
                        !file.name.endsWith(".part")
                }
                .maxByOrNull { it.lastModified() }
                ?: throw IllegalStateException("yt-dlp 已结束，但没有找到媒体输出文件")
            if (output.length() <= 0L) throw IllegalStateException("yt-dlp 输出文件为空")
            publishSidecars(directory, task, output, sidecarExtensions)
            val selectedTree = settingsStore.downloadTreeUri.first()
                ?.takeIf(String::isNotBlank)
                ?.let(Uri::parse)
            val completedBytes = output.length()
            val relativeDirectory = output.parentFile?.relativeTo(directory)?.path
                ?.takeIf(String::isNotBlank)
            val publishedUri = when {
                selectedTree != null -> SafDownloadStorage.copyIntoTree(appContext, selectedTree, output, relativeDirectory)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                    MediaStoreDownloadStorage.copyIntoDownloads(appContext, output, relativeDirectory)
                else -> null
            }
            val finalOutputPath = if (publishedUri != null) {
                if (output.exists() && !output.delete()) {
                    Log.w("YtDlpDownloadEngine", "Published media but could not remove private staging copy: ${output.name}")
                }
                publishedUri.toString()
            } else output.absolutePath
            DownloadLogStore.append(
                appContext,
                task.id,
                "yt-dlp 完成：${output.name}（${completedBytes} 字节）"
            )
            onProgress(EngineProgress(completedBytes, completedBytes, 0L, 100f, com.sxsbsxs.biliandyt.engine.EnginePhase.POST_PROCESSING))
            EngineResult(finalOutputPath)
        } finally {
            temporaryCookieFile?.delete()
            poTokenLease?.close()
        }
    }

    private suspend fun publishSidecars(
        directory: File,
        task: DownloadTask,
        output: File,
        knownExtensions: Set<String>
    ) {
        val tree = settingsStore.downloadTreeUri.first()
            ?.takeIf(String::isNotBlank)
            ?.let(Uri::parse)
        val sidecars = directory.walkTopDown()
            .filter { file ->
                file.isFile && file != output &&
                    file.name.startsWith(task.id) &&
                    file.extension.lowercase() in knownExtensions &&
                    file.extension.lowercase() !in setOf("part", "ytdl") &&
                    !file.name.endsWith(".tmp")
            }
            .toList()
        sidecars.forEach { file ->
            runCatching {
                when {
                    tree != null -> SafDownloadStorage.copyIntoTree(
                        appContext, tree, file, file.parentFile?.relativeTo(directory)?.path
                    )
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                        MediaStoreDownloadStorage.copyIntoDownloads(
                            appContext, file, file.parentFile?.relativeTo(directory)?.path
                        )
                    else -> return@forEach
                }
                file.delete()
            }.onFailure {
                Log.w("YtDlpDownloadEngine", "Unable to publish sidecar ${file.name}", it)
            }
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
                addAudioConversion(request, settings)
                return
            }
            // A source-probed format chosen for this task takes priority over global defaults.
            request.addOption("-f", explicitFormat)
            request.addOption("--merge-output-format", settings.container)
            addSubtitleOptions(request, settings)
            return
        }

        if (settings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY) {
            val audioSelector = settings.preferredAudioFormatId.ifBlank {
                audioFormatSelector(settings)
            }
            request.addOption("-f", audioSelector)
            addAudioConversion(request, settings)
            return
        }

        request.addOption("-f", configuredVideoFormatSelector(task.quality, settings))
        request.addOption("--merge-output-format", settings.container)
        addSubtitleOptions(request, settings)
    }

    private fun addSubtitleOptions(request: YtDlpRequest, settings: YoutubeDownloadSettings) {
        val manual = settings.writeSubtitles || settings.embedSubtitles || settings.burnSubtitles
        val automatic = settings.writeAutoSubtitles
        if (!manual && !automatic) return
        if (manual) request.addOption("--write-subs")
        if (automatic) request.addOption("--write-auto-subs")
        val languages = buildList {
            if (manual && settings.subtitleLanguages.isNotBlank()) addAll(settings.subtitleLanguages.split(','))
            if (automatic && settings.subtitleAutoLanguages.isNotBlank()) addAll(settings.subtitleAutoLanguages.split(','))
        }.map(String::trim).filter(String::isNotBlank).distinct()
        if (languages.isNotEmpty()) request.addOption("--sub-langs", languages.joinToString(","))
    }

    private fun addAudioConversion(
        request: YtDlpRequest,
        settings: YoutubeDownloadSettings
    ) {
        if (!settings.convertAudioFormat) return
        request.addOption("-x")
        request.addOption("--audio-format", settings.audioFormat)
        request.addOption("--audio-quality", settings.audioQuality)
    }

    /**
     * Combines YTDLnis-style format IDs and codec preferences with the
     * source-probed quality ceiling. An explicit per-task selector still wins.
     */
    internal fun configuredVideoFormatSelector(
        quality: String?,
        settings: YoutubeDownloadSettings
    ): String {
        val height = quality?.filter(Char::isDigit)?.toIntOrNull()
            ?.takeIf { it in 144..4320 }
        val heightFilter = height?.let { "[height<=$it]" }.orEmpty()
        // The same persisted preference drives both native Bilibili and yt-dlp video selection.
        val videoCodecFilter = when (settings.preferredVideoCodec) {
            "avc" -> "[vcodec^=avc1]"
            "vp9" -> "[vcodec^=vp9]"
            "av1" -> "[vcodec^=av01]"
            "hevc" -> "[vcodec^=hev]"
            else -> ""
        }
        val audioSelector = settings.preferredAudioFormatId.ifBlank {
            audioFormatSelector(settings)
        }
        val videoSelector = settings.preferredVideoFormatId.ifBlank {
            "bestvideo$heightFilter$videoCodecFilter"
        }
        val fallback = if (height != null) "best[height<=$height]" else "best"
        return "$videoSelector+$audioSelector/$fallback"
    }

    private fun audioFormatSelector(settings: YoutubeDownloadSettings): String {
        val codec = when (settings.preferredYoutubeAudioCodec) {
            "aac" -> "[acodec^=mp4a]"
            "opus" -> "[acodec^=opus]"
            "vorbis" -> "[acodec^=vorbis]"
            "mp3" -> "[acodec^=mp3]"
            "flac" -> "[acodec^=flac]"
            else -> ""
        }
        return "bestaudio$codec"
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
