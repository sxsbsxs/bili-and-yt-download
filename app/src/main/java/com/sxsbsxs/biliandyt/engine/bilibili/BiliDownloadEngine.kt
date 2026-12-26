package com.sxsbsxs.biliandyt.engine.bilibili

import android.content.Context
import android.net.Uri
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.engine.DownloadEngine
import com.sxsbsxs.biliandyt.engine.EngineProgress
import com.sxsbsxs.biliandyt.engine.EnginePhase
import com.sxsbsxs.biliandyt.engine.EngineResult
import com.sxsbsxs.biliandyt.engine.ResumableFileDownloader
import com.sxsbsxs.biliandyt.storage.SafDownloadStorage
import com.sxsbsxs.biliandyt.storage.MediaStoreDownloadStorage
import com.sxsbsxs.biliandyt.security.CookieVault
import com.sxsbsxs.biliandyt.diagnostics.DownloadLogStore
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliQualityCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode

/** Native Bilibili resolver/downloader for DURL and DASH streams, with explicit audio muxing. */
class BiliDownloadEngine(
    context: Context,
    private val cookieVault: CookieVault,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 256
            maxRequestsPerHost = 256
        })
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()
) : DownloadEngine {
    private val appContext = context.applicationContext
    private val settingsStore = AppSettingsStore(appContext)
    private val biliApi by lazy { BiliApi(client, cookieVault) }

    init {
        client.dispatcher.maxRequests = 256
        client.dispatcher.maxRequestsPerHost = 256
    }
    private val resumableDownloader by lazy { ResumableFileDownloader(client) }
    override val engineType = EngineType.BILIBILI_NATIVE

    override suspend fun download(
        task: DownloadTask,
        onProgress: suspend (EngineProgress) -> Unit
    ): EngineResult = withContext(Dispatchers.IO) {
        val settings = settingsStore.youtubeSettings.first()
        val maxConnections = settings.maxConcurrentConnections
        val sourceUrl = extractVideoUrl(task.sourceUrl)
        val video = resolveVideo(sourceUrl)
        DownloadLogStore.append(
            appContext,
            task.id,
            "开始 B站原生任务：${video.title}（av${video.aid} / cid=${video.cid}，请求画质 ${task.quality ?: "自动"}）"
        )
        // Bilibili remains on the native Kotlin/OkHttp pipeline. BiliApi owns the
        // WBI retry and anonymous public-quality fallback; no yt-dlp or Python is started.
        val audioOnly = settings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY ||
            task.format?.startsWith("audio:") == true
        val playUrl = resolvePlayUrl(video.aid, video.bvid, video.cid, task.quality, settings.preferredVideoCodec, settings.autoRefreshExpiredUrls, audioOnly)
        DownloadLogStore.append(
            appContext,
            task.id,
            "解析成功：容器 ${playUrl.container}，" +
                (if (playUrl.dashVideo != null || playUrl.dashAudio != null) {
                    "DASH 视频=${playUrl.dashVideo?.size ?: 0} 字节 / 音频=${playUrl.dashAudio?.size ?: 0} 字节"
                } else {
                    "DURL 分段=${playUrl.segments.size}"
                })
        )
        if (audioOnly && playUrl.dashAudio == null) {
            throw IllegalStateException("当前B站视频没有可用的 DASH 音轨，无法按仅音频模式下载；请切换为视频模式后重试。")
        }
        val directory = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "downloads")
            .apply { check(isDirectory || mkdirs()) { "无法创建下载目录" } }
        // Restore an original video if the process was interrupted between the
        // danmaku-burn backup rename and the completed-file rename.
        directory.walkTopDown().filter { it.isFile && it.name.endsWith(".before-danmaku") }.forEach { backup ->
            val original = File(backup.parentFile, backup.name.removeSuffix(".before-danmaku"))
            if (!original.exists()) backup.renameTo(original) else backup.delete()
        }
        if (audioOnly && playUrl.dashAudio != null) {
            val result = downloadDashAudioOnly(
                task, video, playUrl, directory, maxConnections, settings.biliRetryCount, settings, onProgress
            )
            val finalPath = saveSidecars(video, result.outputPath, directory, settings, allowBurn = false)
            DownloadLogStore.append(appContext, task.id, "B站仅音频任务完成：${File(finalPath).name}")
            return@withContext EngineResult(finalPath)
        }
        if (playUrl.dashVideo != null && playUrl.dashAudio != null) {
            val result = downloadDashAndMux(
                task, video, playUrl, directory, maxConnections, settings.biliRetryCount, settings, onProgress
            )
            val finalPath = saveSidecars(video, result.outputPath, directory, settings)
            DownloadLogStore.append(appContext, task.id, "B站 DASH 任务完成：${File(finalPath).name}")
            return@withContext EngineResult(finalPath)
        }
        val outputExtension = settings.biliOutputContainer
            .takeIf { it in YoutubeDownloadSettings.biliOutputContainers } ?: "mp4"
        val output = uniqueOutputFile(
            directory,
            buildFileName(video.title, video.aid, outputExtension, settings, partTitle = video.partTitle, uploader = video.uploader, date = video.uploadDate, quality = task.quality.orEmpty()),
            task.id
        )
        val total = playUrl.segments.sumOf { it.size }.takeIf { it > 0L }
        val parts = playUrl.segments.mapIndexed { index, _ ->
            File(directory, task.id + ".durl-" + index + ".part")
        }
        playUrl.segments.forEachIndexed { index, segment ->
            resumableDownloader.download(
                urls = segment.urls,
                target = parts[index],
                expectedBytes = segment.size,
                referer = video.referer,
                baseOffset = parts.take(index).sumOf { it.length() },
                totalBytes = total,
                onProgress = onProgress,
                maxConnections = maxConnections,
                maxRetries = settings.biliRetryCount,
                maxBytesPerSecond = parseRateLimit(settings.rateLimit)
            )
        }
        val assembled = File(directory, task.id + ".output.part")
        if (assembled.exists()) assembled.delete()
        FileOutputStream(assembled, false).use { sink ->
            parts.forEach { part ->
                part.inputStream().use { input -> input.copyTo(sink) }
            }
            sink.fd.sync()
        }
        if (output.exists() && !output.delete()) {
            throw IllegalStateException("无法覆盖已有文件")
        }
        if (playUrl.container == outputExtension) {
            check(assembled.renameTo(output)) { "无法生成最终视频文件" }
        } else {
            val remuxArguments = buildList {
                addAll(listOf("-y", "-i", assembled.absolutePath, "-map", "0"))
                addAll(containerCodecArguments(outputExtension))
                if (outputExtension in setOf("mp4", "mov", "m4v")) addAll(listOf("-movflags", "+faststart"))
                add(output.absolutePath)
            }.toTypedArray()
            val remux = try {
                executeFfmpegCancellable(remuxArguments)
            } catch (cancelled: CancellationException) {
                output.delete()
                throw cancelled
            }
            if (!ReturnCode.isSuccess(remux.returnCode)) {
                output.delete()
                throw IllegalStateException(
                    "B站媒体无法封装为 ${outputExtension.uppercase()}：${remux.failStackTrace ?: remux.returnCode}"
                )
            }
            check(output.isFile && output.length() > 0L) { "FFmpeg没有生成有效${outputExtension.uppercase()}文件" }
            assembled.delete()
        }
        val finalPath = saveSidecars(video, output.absolutePath, directory, settings)
        DownloadLogStore.append(appContext, task.id, "B站 DURL 任务完成：${File(finalPath).name}")
        EngineResult(finalPath)
    }

    private fun extractVideoUrl(input: String): String {
        val raw = input.trim()
        val candidate = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
            .find(raw)?.value?.trimEnd('，', '。', '！', '？', ',', '.', ';', ')', '）', '】', ']', '>')
        if (candidate != null) return candidate
        val bvid = Regex("""BV[0-9A-Za-z]{10}""").find(raw)?.value
        if (bvid != null) return "https://www.bilibili.com/video/$bvid"
        val aid = Regex("""(?i)\bav(\d+)\b""").find(raw)?.groupValues?.get(1)
        if (aid != null) return "https://www.bilibili.com/video/av$aid"
        throw IllegalArgumentException("没有识别到B站视频链接。请粘贴B站分享文字、bili2233.cn/b23.tv短链、BV号或av号")
    }

    private fun resolveVideo(source: String): Video {
        val initial = source.trim()
        require(initial.startsWith("https://") || initial.startsWith("http://")) {
            "请输入有效的B站视频链接"
        }
        val initialHost = runCatching { initial.toHttpUrl().host.lowercase() }.getOrNull()
            ?: throw IllegalArgumentException("B站链接格式无效")
        val allowed = initialHost == "bilibili.com" || initialHost.endsWith(".bilibili.com") ||
            initialHost == "b23.tv" || initialHost.endsWith(".b23.tv") ||
            initialHost == "bili2233.cn" || initialHost.endsWith(".bili2233.cn") ||
            initialHost == "bili2233.ch" || initialHost.endsWith(".bili2233.ch")
        require(allowed) { "该链接不是受支持的B站域名：$initialHost" }
        val resolved = biliApi.resolveRedirect(initial)
        val bvid = Regex("BV[0-9A-Za-z]{10}").find(resolved.toString())?.value
            ?: Regex("BV[0-9A-Za-z]{10}").find(initial)?.value
        val aid = Regex("(?:^|[/=])av(\\d+)", RegexOption.IGNORE_CASE)
            .find(resolved.encodedPath + "?" + resolved.encodedQuery.orEmpty())?.groupValues?.get(1)
            ?: Regex("(?:^|[/=])av(\\d+)", RegexOption.IGNORE_CASE)
                .find(initial)?.groupValues?.get(1)
        if (bvid == null && aid == null) {
            throw IllegalArgumentException("无法从链接中识别B站视频：请使用BV号、av号或B站分享链接")
        }

        val json = biliApi.getVideoView(bvid, aid)
        val data = json.optJSONObject("data") ?: throw IllegalStateException("B站接口响应缺少data字段：" + json.optString("message", "未知错误"))
        val pages = data.optJSONArray("pages")
        val originalUrl = runCatching { initial.toHttpUrl() }.getOrNull()
        val requestedPage = resolved.queryParameter("p")?.toIntOrNull()
            ?: originalUrl?.queryParameter("p")?.toIntOrNull()
            ?: 1
        val page = (0 until (pages?.length() ?: 0))
            .mapNotNull { pages?.optJSONObject(it) }
            .firstOrNull { it.optInt("page", 1) == requestedPage }
        if (pages != null && page == null) {
            throw IllegalArgumentException("B站视频不存在P$requestedPage，请重新解析视频分P。")
        }
        val cid = page?.optLong("cid")?.takeIf { it > 0L } ?: data.optLong("cid")
        if (cid <= 0L) throw IllegalStateException("B站视频信息缺少CID")
        val title = data.optString("title", "bilibili_video").ifBlank { "bilibili_video" }
        return Video(
            aid = data.optLong("aid"),
            bvid = data.optString("bvid").ifBlank { bvid.orEmpty() },
            cid = cid,
            title = title,
            partTitle = page?.optString("part")?.takeIf(String::isNotBlank).orEmpty(),
            uploader = data.optJSONObject("owner")?.optString("name")?.takeIf(String::isNotBlank),
            uploadDate = data.optLong("pubdate").takeIf { it > 0L }?.let {
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.format(java.util.Date(it * 1000L))
            },
            referer = "https://www.bilibili.com/video/" + (bvid ?: "av${data.optLong("aid")}"),
            coverUrl = data.optString("pic").takeIf { it.startsWith("http") },
            subtitleUrls = data.optJSONObject("subtitle")?.optJSONArray("list")?.let { list ->
                (0 until list.length()).mapNotNull { index ->
                    list.optJSONObject(index)?.optString("subtitle_url")
                        ?.takeIf(String::isNotBlank)
                        ?.let { if (it.startsWith("//")) "https:$it" else it }
                }
            }.orEmpty()
        )
    }

    private fun resolvePlayUrl(aid: Long, bvid: String, cid: Long, requestedQuality: String?, preferredCodec: String, autoRefresh: Boolean, audioOnly: Boolean = false): PlayUrl {
        val requestedQn = BiliQualityCatalog.fromSelection(requestedQuality)?.qn
            ?: requestedQuality?.filter(Char::isDigit)?.toIntOrNull()
            ?: 127
        val json = biliApi.getPlayUrl(aid, cid, requestedQn, autoRefresh, bvid)
        val data = json.optJSONObject("data")
            ?: throw IllegalStateException(
                "B站接口响应缺少data字段：" + json.optString("message", "未知错误")
            )

        // fnval=4048 requests DASH. Prefer complete DASH tracks so the selected H.264
        // 1080P track is not bypassed by a parallel DURL representation.
        val dash = data.optJSONObject("dash")
        if (dash != null) {
            val videos = dash.optJSONArray("video")
            val audios = dash.optJSONArray("audio")
            val videoTracks = (0 until (videos?.length() ?: 0))
                .mapNotNull { videos?.optJSONObject(it) }
            val audioTracks = (0 until (audios?.length() ?: 0))
                .mapNotNull { audios?.optJSONObject(it) }

            val preferredCodecId = when (preferredCodec) { "hevc" -> 12; "av1" -> 13; "any" -> -1; else -> BiliDashTrackSelector.H264_CODEC_ID }
            val selectedVideo = BiliDashTrackSelector.selectVideoTrack(videoTracks, requestedQn, preferredCodecId)
            val selectedAudio = BiliDashTrackSelector.selectAudioTrack(audioTracks)
            val videoTrack = selectedVideo?.toSegment()
            val audioTrack = selectedAudio?.toSegment()

            if (audioOnly && audioTrack != null) {
                return PlayUrl(emptyList(), dashAudio = audioTrack)
            }
            if (selectedVideo != null && videoTrack != null && audioTrack != null) {
                if (selectedVideo.optInt("id") != requestedQn) {
                    Log.w(
                        TAG,
                        "Bilibili requested qn=$requestedQn; selected lower available qn=${selectedVideo.optInt("id")}"
                    )
                } else if (requestedQn == 80 && selectedVideo.optInt("codecid") != BiliDashTrackSelector.H264_CODEC_ID) {
                    Log.w(TAG, "Bilibili qn=80 H.264 is unavailable; using the available qn=80 codec")
                }
                return PlayUrl(emptyList(), videoTrack, audioTrack)
            }
            Log.w(TAG, "Bilibili DASH response was incomplete; checking DURL compatibility fallback")
        }

        val durl = data.optJSONArray("durl")
        val segments = (0 until (durl?.length() ?: 0)).mapNotNull { index ->
            durl?.optJSONObject(index)?.toSegment()
        }
        if (segments.isNotEmpty()) {
            val container = data.optString("format").lowercase()
                .takeIf { it in setOf("mp4", "flv", "ts", "m4s", "blv") }
                ?: "mp4"
            return PlayUrl(segments = segments, container = container)
        }

        throw IllegalStateException("B站没有返回可用的DASH视频+音频轨道或DURL媒体流")
    }

    private suspend fun downloadDashAudioOnly(
        task: DownloadTask,
        video: Video,
        playUrl: PlayUrl,
        directory: File,
        maxConnections: Int,
        maxRetries: Int,
        settings: YoutubeDownloadSettings,
        onProgress: suspend (EngineProgress) -> Unit
    ): EngineResult {
        val audioTrack = requireNotNull(playUrl.dashAudio)
        val requestedFormat = if (!settings.convertAudioFormat) "m4a" else
            settings.audioFormat.lowercase().takeIf {
                it in YoutubeDownloadSettings.audioFormats
            } ?: "m4a"
        val output = uniqueOutputFile(
            directory,
            buildFileName(video.title, video.aid, requestedFormat, settings, audioOnly = true, partTitle = video.partTitle, uploader = video.uploader, date = video.uploadDate, quality = task.quality.orEmpty()),
            task.id
        )
        val source = File(directory, task.id + ".audio-only.m4s.part")
        resumableDownloader.download(
            urls = audioTrack.urls,
            target = source,
            expectedBytes = audioTrack.size,
            referer = video.referer,
            baseOffset = 0L,
            totalBytes = audioTrack.size.takeIf { it > 0L },
            onProgress = onProgress,
            maxConnections = maxConnections,
            maxRetries = maxRetries,
            maxBytesPerSecond = parseRateLimit(settings.rateLimit)
        )
        val codec = when (requestedFormat) {
            "mp3" -> "libmp3lame"
            "opus" -> "libopus"
            "wav" -> "pcm_s16le"
            "flac" -> "flac"
            else -> "aac"
        }
        val arguments = buildList {
            addAll(listOf("-y", "-i", source.absolutePath, "-vn"))
            if (settings.convertAudioFormat) {
                addAll(listOf("-c:a", codec))
                if (requestedFormat == "mp3") addAll(listOf("-b:a", settings.audioQuality + "k"))
                if (requestedFormat == "m4a") addAll(listOf("-f", "ipod"))
            } else {
                addAll(listOf("-c:a", "copy"))
            }
            add(output.absolutePath)
        }.toTypedArray()
        onProgress(EngineProgress(source.length(), audioTrack.size.takeIf { it > 0L }, 0L, phase = EnginePhase.MERGING))
        val session = try {
            executeFfmpegCancellable(arguments)
        } catch (cancelled: CancellationException) {
            output.delete()
            throw cancelled
        }
        if (!ReturnCode.isSuccess(session.returnCode)) {
            output.delete()
            throw IllegalStateException("B站音频转换失败：" + (session.failStackTrace ?: session.returnCode))
        }
        check(output.isFile && output.length() > 0L) { "FFmpeg没有生成有效音频文件" }
        onProgress(EngineProgress(source.length(), audioTrack.size.takeIf { it > 0L } ?: source.length(), 0L, 100f))
        return EngineResult(output.absolutePath)
    }

    private suspend fun downloadDashAndMux(
        task: DownloadTask,
        video: Video,
        playUrl: PlayUrl,
        directory: File,
        maxConnections: Int,
        maxRetries: Int,
        settings: com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings,
        onProgress: suspend (EngineProgress) -> Unit
    ): EngineResult {
        val videoTrack = requireNotNull(playUrl.dashVideo)
        val audioTrack = requireNotNull(playUrl.dashAudio)
        val outputExtension = settings.biliOutputContainer
            .takeIf { it in YoutubeDownloadSettings.biliOutputContainers } ?: "mp4"
        val output = uniqueOutputFile(
            directory,
            buildFileName(video.title, video.aid, outputExtension, settings, partTitle = video.partTitle, uploader = video.uploader, date = video.uploadDate, quality = task.quality.orEmpty()),
            task.id
        )
        val videoFile = File(directory, task.id + ".video.m4s.part")
        val audioFile = File(directory, task.id + ".audio.m4s.part")
        val total = (videoTrack.size + audioTrack.size).takeIf { it > 0L }
        resumableDownloader.download(
            urls = videoTrack.urls,
            target = videoFile,
            expectedBytes = videoTrack.size,
            referer = video.referer,
            baseOffset = 0L,
            totalBytes = total,
            onProgress = onProgress,
            maxConnections = maxConnections,
            maxRetries = maxRetries,
            maxBytesPerSecond = parseRateLimit(settings.rateLimit)
        )
        resumableDownloader.download(
            urls = audioTrack.urls,
            target = audioFile,
            expectedBytes = audioTrack.size,
            referer = video.referer,
            baseOffset = videoFile.length(),
            totalBytes = total,
            onProgress = onProgress,
            maxConnections = maxConnections,
            maxRetries = maxRetries,
            maxBytesPerSecond = parseRateLimit(settings.rateLimit)
        )
        val downloaded = videoFile.length() + audioFile.length()
        onProgress(
            EngineProgress(
                downloadedBytes = downloaded,
                totalBytes = total,
                bytesPerSecond = 0L,
                phase = EnginePhase.MERGING
            )
        )
            val muxArguments = buildList {
                addAll(
                    listOf(
                        "-y", "-i", videoFile.absolutePath, "-i", audioFile.absolutePath,
                        "-map", "0:v:0", "-map", "1:a:0"
                    )
                )
                addAll(containerCodecArguments(outputExtension))
                if (outputExtension in setOf("mp4", "mov", "m4v")) addAll(listOf("-movflags", "+faststart"))
                add(output.absolutePath)
            }.toTypedArray()
            val session = try {
                executeFfmpegCancellable(muxArguments)
            } catch (cancelled: CancellationException) {
                output.delete()
                throw cancelled
            }
            if (!ReturnCode.isSuccess(session.returnCode)) {
                output.delete()
                if (ReturnCode.isCancel(session.returnCode)) {
                    throw CancellationException("FFmpeg封装已取消")
                }
                throw IllegalStateException("FFmpeg音视频封装失败：" + (session.failStackTrace ?: session.returnCode))
            }
            check(output.isFile && output.length() > 0L) {
                "FFmpeg没有生成有效${outputExtension.uppercase()}文件"
            }
            onProgress(EngineProgress(downloaded, total ?: downloaded, 0L, 100f))
            return EngineResult(output.absolutePath)
    }

    private suspend fun executeFfmpegCancellable(arguments: Array<String>) =
        suspendCancellableCoroutine<com.arthenica.ffmpegkit.FFmpegSession> { continuation ->
            val session = FFmpegKit.executeWithArgumentsAsync(arguments) { completed ->
                if (continuation.isActive) continuation.resume(completed)
            }
            continuation.invokeOnCancellation {
                FFmpegKit.cancel(session.sessionId)
            }
        }

    private fun JSONObject.toSegment(): Segment? {
        val urls = buildList {
            val primary = optString("base_url")
                .ifBlank { optString("baseUrl") }
                .ifBlank { optString("url") }
            if (primary.startsWith("http://") || primary.startsWith("https://")) add(primary)
            val backups = optJSONArray("backup_url") ?: optJSONArray("backupUrl")
            for (index in 0 until (backups?.length() ?: 0)) {
                backups?.optString(index)?.takeIf {
                    it.startsWith("http://") || it.startsWith("https://")
                }?.let(::add)
            }
        }.distinct()
        if (urls.isEmpty()) return null
        return Segment(urls, optLong("size").coerceAtLeast(0L))
    }

    private fun request(url: String, referer: String) = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Referer", referer)
        .header("Accept", "*/*")
        .get()
        .build()

    private suspend fun saveSidecars(
        video: Video,
        outputPath: String,
        directory: File,
        settings: YoutubeDownloadSettings,
        allowBurn: Boolean = true
    ): String {
        val output = File(outputPath)
        val base = output.nameWithoutExtension
        val selectedTree = settingsStore.downloadTreeUri.first()
            ?.takeIf(String::isNotBlank)
            ?.let(Uri::parse)

        fun persistSidecar(file: File) {
            if (!file.isFile) return
            runCatching {
                if (selectedTree != null) {
                    SafDownloadStorage.copyIntoTree(appContext, selectedTree, file)
                } else {
                    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return
                    MediaStoreDownloadStorage.copyIntoDownloads(appContext, file)
                }
                file.delete()
            }.onFailure {
                Log.w(TAG, "Unable to publish Bilibili sidecar: ${file.name}", it)
            }
        }

        suspend fun fetchBytes(url: String, maxBytes: Long): ByteArray? {
            try {
                val request = Request.Builder().url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Referer", video.referer)
                    .get().build()
                client.newCall(request).execute().use { response ->
                    check(response.isSuccessful) { "HTTP ${response.code}" }
                    val body = requireNotNull(response.body)
                    val declaredLength = body.contentLength()
                    check(declaredLength <= maxBytes) { "附件过大" }
                    body.byteStream().use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            check(total <= maxBytes) { "附件超过大小限制" }
                            output.write(buffer, 0, read)
                        }
                        val bytes = output.toByteArray()
                        check(bytes.isNotEmpty()) { "附件为空或超过大小限制" }
                        return bytes
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w(TAG, "Unable to fetch optional Bilibili sidecar", failure)
                return null
            }
        }

        var finalOutputPath = outputPath

        if (settings.biliDownloadCover) {
            video.coverUrl?.let { url ->
                fetchBytes(url, 15L * 1024 * 1024)?.let { bytes ->
                    File(directory, "$base.cover.jpg").apply { writeBytes(bytes) }.also(::persistSidecar)
                }
            }
        }

        if (settings.biliDownloadDanmaku) {
            val xml = fetchBytes("https://comment.bilibili.com/${video.cid}.xml", 50L * 1024 * 1024)
            if (xml == null && allowBurn && settings.biliBurnDanmaku) {
                throw IllegalStateException("无法获取 B站弹幕 XML，已取消弹幕烧录。")
            }
            if (xml != null) {
                val text = xml.toString(Charsets.UTF_8)
                if (settings.biliDanmakuFormat == "ass") {
                    val assFile = try {
                        File(directory, "$base.danmaku.ass").apply {
                            writeText(BiliSidecarConverter.danmakuXmlToAss(text), Charsets.UTF_8)
                        }
                    } catch (failure: Exception) {
                        if (allowBurn && settings.biliBurnDanmaku) {
                            throw IllegalStateException("B站弹幕转换为 ASS 失败，无法完成烧录：${failure.message}", failure)
                        }
                        Log.w(TAG, "Unable to convert Bilibili danmaku to ASS", failure)
                        null
                    }
                    if (assFile != null) {
                        if (allowBurn && settings.biliBurnDanmaku) {
                            finalOutputPath = burnDanmaku(output, assFile)
                        }
                        persistSidecar(assFile)
                    }
                } else {
                    File(directory, "$base.danmaku.xml").apply { writeBytes(xml) }.also(::persistSidecar)
                }
            }
        }

        if (settings.biliDownloadSubtitles) {
            video.subtitleUrls.forEachIndexed { index, url ->
                val jsonBytes = fetchBytes(url, 5L * 1024 * 1024) ?: return@forEachIndexed
                val raw = jsonBytes.toString(Charsets.UTF_8)
                val format = settings.biliSubtitleFormat
                val file = runCatching {
                    val content = when (format) {
                        "srt" -> BiliSidecarConverter.subtitleJsonToSrt(raw)
                        "ass" -> BiliSidecarConverter.subtitleJsonToAss(raw)
                        else -> raw
                    }
                    File(directory, "$base.subtitle-${index + 1}.$format").apply {
                        writeText(content, Charsets.UTF_8)
                    }
                }.onFailure {
                    Log.w(TAG, "Unable to convert Bilibili subtitle ${index + 1}", it)
                }.getOrNull()
                file?.let(::persistSidecar)
            }
        }
        val finalOutput = File(finalOutputPath)
        val publishedUri = when {
            selectedTree != null -> SafDownloadStorage.copyIntoTree(appContext, selectedTree, finalOutput)
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q ->
                MediaStoreDownloadStorage.copyIntoDownloads(appContext, finalOutput)
            else -> null
        }
        if (publishedUri != null) {
            if (finalOutput.exists() && !finalOutput.delete()) {
                Log.w(TAG, "Published Bilibili media but could not remove private staging copy: ${finalOutput.name}")
            }
            return publishedUri.toString()
        }
        return finalOutputPath
    }

    private suspend fun burnDanmaku(videoFile: File, assFile: File): String {
        val extension = videoFile.extension.ifBlank { "mp4" }
        val temporary = File(videoFile.parentFile, videoFile.nameWithoutExtension + ".danmaku-burn." + extension)
        temporary.delete()
        val filterPath = assFile.absolutePath
            .replace("\\", "\\\\")
            .replace(":", "\\:")
            .replace("'", "\\'")
            .replace(",", "\\,")
        val arguments = buildList {
            addAll(listOf(
                "-y", "-i", videoFile.absolutePath,
                "-vf", "ass='$filterPath'",
                "-map", "0:v:0", "-map", "0:a?"
            ))
            addAll(
                when (extension) {
                    "webm" -> listOf(
                        "-c:v", "libvpx-vp9", "-deadline", "realtime", "-cpu-used", "4",
                        "-crf", "32", "-b:v", "0", "-pix_fmt", "yuv420p",
                        "-c:a", "libopus", "-b:a", "128k"
                    )
                    "wmv" -> listOf("-c:v", "wmv2", "-b:v", "2500k", "-pix_fmt", "yuv420p", "-c:a", "wmav2", "-b:a", "160k")
                    "mpg" -> listOf("-c:v", "mpeg2video", "-q:v", "4", "-pix_fmt", "yuv420p", "-c:a", "mp2", "-b:a", "192k", "-f", "mpeg")
                    else -> listOf("-c:v", "libx264", "-preset", "veryfast", "-crf", "22", "-pix_fmt", "yuv420p", "-c:a", "copy")
                }
            )
            if (extension in setOf("mp4", "mov", "m4v")) addAll(listOf("-movflags", "+faststart"))
            add(temporary.absolutePath)
        }.toTypedArray()
        val session = try {
            executeFfmpegCancellable(arguments)
        } catch (cancelled: CancellationException) {
            temporary.delete()
            throw cancelled
        }
        if (!ReturnCode.isSuccess(session.returnCode) || !temporary.isFile || temporary.length() <= 0L) {
            temporary.delete()
            throw IllegalStateException("B站弹幕烧录失败：${session.failStackTrace ?: session.returnCode}")
        }
        val backup = File(videoFile.parentFile, videoFile.name + ".before-danmaku")
        backup.delete()
        check(videoFile.renameTo(backup)) { "无法备份原视频，已取消弹幕烧录。" }
        if (!temporary.renameTo(videoFile)) {
            backup.renameTo(videoFile)
            temporary.delete()
            throw IllegalStateException("无法替换为弹幕烧录后的成品，已尝试恢复原视频。")
        }
        backup.delete()
        return videoFile.absolutePath
    }

    private fun containerCodecArguments(extension: String): List<String> = when (extension) {
        "webm" -> listOf(
            "-c:v", "libvpx-vp9", "-deadline", "realtime", "-cpu-used", "4",
            "-crf", "32", "-b:v", "0", "-c:a", "libopus", "-b:a", "128k"
        )
        "wmv" -> listOf("-c:v", "wmv2", "-b:v", "2500k", "-c:a", "wmav2", "-b:a", "160k")
        "mpg" -> listOf("-c:v", "mpeg2video", "-q:v", "4", "-c:a", "mp2", "-b:a", "192k", "-f", "mpeg")
        else -> listOf("-c", "copy")
    }

    private fun parseRateLimit(value: String): Long {
        val normalized = value.trim()
        if (normalized.isBlank()) return 0L
        val match = Regex("""^([0-9]+(?:\.[0-9]+)?)([KMGkmg]?)$""")
            .matchEntire(normalized) ?: return 0L
        val amount = match.groupValues[1].toDoubleOrNull() ?: return 0L
        val multiplier = when (match.groupValues[2].uppercase()) {
            "K" -> 1024.0
            "M" -> 1024.0 * 1024.0
            "G" -> 1024.0 * 1024.0 * 1024.0
            else -> 1.0
        }
        return (amount * multiplier).toLong().coerceAtLeast(0L)
    }

    private fun buildFileName(
        title: String,
        aid: Long,
        extension: String = "mp4",
        settings: com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings,
        audioOnly: Boolean = false,
        partTitle: String = "",
        uploader: String? = null,
        date: String? = null,
        quality: String = ""
    ): String {
        val safeExtension = extension.lowercase().takeIf {
            it in setOf("mp4", "mkv", "flv", "ts", "mov", "avi", "m4v", "webm", "wmv", "mpg", "m4s", "blv", "mp3", "m4a", "opus", "wav", "flac")
        } ?: "mp4"
        val videoTemplate = settings.biliVideoNameTemplate.let { configured ->
            val legacy = settings.biliMixedNameTemplate
            if (configured == "视频-{视频标题}-{分P标题}" &&
                legacy.isNotBlank() && legacy != "{视频标题}-{分P标题}"
            ) legacy else configured
        }
        val selectedTemplate = if (audioOnly) settings.biliAudioNameTemplate.ifBlank { videoTemplate } else videoTemplate
        val rendered = com.sxsbsxs.biliandyt.storage.FileNameTemplate.render(
            template = selectedTemplate.ifBlank {
                settings.biliMixedNameTemplate.ifBlank { "{视频标题}-{分P标题}" }
            },
            context = com.sxsbsxs.biliandyt.storage.FileNameContext(
                title = title,
                uploader = uploader,
                part = partTitle,
                quality = quality,
                date = date,
                id = aid.toString(),
                index = Regex("\\d+").find(partTitle)?.value
            ),
            extension = safeExtension
        ).removeSuffix(".$safeExtension")
        // Keep the Bilibili AV identifier prefix while using the shared token
        // renderer, so older Chinese templates and new English tokens both work.
        return "AV${aid}-${rendered}.${safeExtension}"
    }

    private fun uniqueOutputFile(directory: File, fileName: String, taskId: String): File {
        val candidate = File(directory, fileName)
        return File(
            directory,
            candidate.nameWithoutExtension + "-" + taskId.take(8) + "." + candidate.extension
        )
    }

    private data class Video(
        val aid: Long,
        val bvid: String,
        val cid: Long,
        val title: String,
        val partTitle: String = "",
        val uploader: String? = null,
        val uploadDate: String? = null,
        val referer: String,
        val coverUrl: String? = null,
        val subtitleUrls: List<String> = emptyList()
    )
    private data class Segment(val urls: List<String>, val size: Long)
    private data class PlayUrl(
        val segments: List<Segment>,
        val dashVideo: Segment? = null,
        val dashAudio: Segment? = null,
        val container: String = "mp4"
    )

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
        const val TAG = "BiliDownloadEngine"
    }
}
