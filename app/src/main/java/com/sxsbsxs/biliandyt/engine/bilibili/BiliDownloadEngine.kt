package com.sxsbsxs.biliandyt.engine.bilibili

import android.content.Context
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.engine.DownloadEngine
import com.sxsbsxs.biliandyt.engine.EngineProgress
import com.sxsbsxs.biliandyt.engine.EnginePhase
import com.sxsbsxs.biliandyt.engine.EngineResult
import com.sxsbsxs.biliandyt.engine.ResumableFileDownloader
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliQualityCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import java.util.concurrent.ExecutionException

/** Native Bilibili resolver/downloader for DURL and DASH streams, with explicit audio muxing. */
class BiliDownloadEngine(
    context: Context,
    private val cookieVault: CookieVault,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()
) : DownloadEngine {
    private val appContext = context.applicationContext
    private val biliApi by lazy { BiliApi(client, cookieVault) }
    private val resumableDownloader by lazy { ResumableFileDownloader(client) }
    override val engineType = EngineType.BILIBILI_NATIVE

    override suspend fun download(
        task: DownloadTask,
        onProgress: suspend (EngineProgress) -> Unit
    ): EngineResult = withContext(Dispatchers.IO) {
        val sourceUrl = extractVideoUrl(task.sourceUrl)
        val video = resolveVideo(sourceUrl)
        val playUrl = try {
            resolvePlayUrl(video.aid, video.cid, task.quality)
        } catch (failure: Exception) {
            // Bilibili increasingly returns DASH-only streams. Let yt-dlp select both
            // tracks and perform the merge instead of creating a video-only file.
            return@withContext try {
                downloadWithYtDlp(task, sourceUrl, video.title, onProgress)
            } catch (fallbackFailure: Exception) {
                fallbackFailure.addSuppressed(failure)
                throw IllegalStateException(
                    "B站原生流解析和DASH合并均失败：${fallbackFailure.message ?: "未知错误"}",
                    fallbackFailure
                )
            }
        }
        val directory = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "downloads")
            .apply { check(isDirectory || mkdirs()) { "无法创建下载目录" } }
        if (playUrl.dashVideo != null && playUrl.dashAudio != null) {
            return@withContext downloadDashAndMux(task, video, playUrl, directory, onProgress)
        }
        val output = uniqueOutputFile(
            directory,
            buildFileName(video.title, video.aid, playUrl.container),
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
                onProgress = onProgress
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
        check(assembled.renameTo(output)) { "无法生成最终视频文件" }
        EngineResult(output.absolutePath)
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
            cid = cid,
            title = title,
            referer = "https://www.bilibili.com/video/" + (bvid ?: "av${data.optLong("aid")}")
        )
    }

    private fun resolvePlayUrl(aid: Long, cid: Long, requestedQuality: String?): PlayUrl {
        val requested = requestedQuality?.uppercase().orEmpty()
        val parsedQn = requested.filter { it.isDigit() }.toIntOrNull()
        val catalogQn = BiliQualityCatalog.fromSelection(requestedQuality)?.qn
        val qn = catalogQn ?: when {
            "8K" in requested -> 127
            "4K" in requested || "2160" in requested -> 120
            "DOLBY" in requested || "杜比" in requested -> 126
            "HDR" in requested -> 125
            "1080P+" in requested || "1080+" in requested -> 112
            "1080P60" in requested || "1080P 60" in requested -> 116
            "720P60" in requested || "720P 60" in requested -> 74
            parsedQn != null && parsedQn in setOf(16, 32, 64, 74, 80, 112, 116, 120, 125, 126, 127) -> parsedQn
            parsedQn == 1080 -> 80
            parsedQn == 720 -> 64
            parsedQn == 480 -> 32
            parsedQn == 360 -> 16
            else -> 80
        }
        val json = biliApi.getPlayUrl(aid, cid, qn)
        val data = json.optJSONObject("data") ?: throw IllegalStateException("B站接口响应缺少data字段：" + json.optString("message", "未知错误"))
        val durl = data.optJSONArray("durl")
        val segments = (0 until (durl?.length() ?: 0)).mapNotNull { index ->
            durl?.optJSONObject(index)?.let { item ->
                item.toSegment()
            }
        }
        if (segments.isNotEmpty()) {
            val container = data.optString("format").lowercase()
                .takeIf { it in setOf("mp4", "flv", "ts", "m4s", "blv") }
                ?: "mp4"
            return PlayUrl(segments = segments, container = container)
        }
        val dash = data.optJSONObject("dash")
            ?: throw IllegalStateException("B站没有返回可用的DURL或DASH媒体流")
        val videos = dash.optJSONArray("video")
        val audios = dash.optJSONArray("audio")
        val videoTracks = (0 until (videos?.length() ?: 0))
            .mapNotNull { videos?.optJSONObject(it) }
        val actualQuality = data.optInt("quality", qn)
        val selectedVideo = videoTracks.firstOrNull { it.optInt("id") == actualQuality }
            ?: videoTracks.filter { it.optInt("id") <= actualQuality }.maxByOrNull { it.optInt("id") }
            ?: videoTracks.maxByOrNull { it.optInt("id") }
            ?: throw IllegalStateException("B站DASH没有返回视频轨道")
        val selectedAudio = (0 until (audios?.length() ?: 0))
            .mapNotNull { audios?.optJSONObject(it) }
            .maxByOrNull { it.optLong("bandwidth") }
            ?: throw IllegalStateException("B站DASH没有返回音频轨道")
        val videoTrack = selectedVideo.toSegment()
            ?: throw IllegalStateException("B站视频轨道地址为空")
        val audioTrack = selectedAudio.toSegment()
            ?: throw IllegalStateException("B站音频轨道地址为空")
        return PlayUrl(emptyList(), videoTrack, audioTrack)
    }

    private suspend fun downloadDashAndMux(
        task: DownloadTask,
        video: Video,
        playUrl: PlayUrl,
        directory: File,
        onProgress: suspend (EngineProgress) -> Unit
    ): EngineResult {
        val videoTrack = requireNotNull(playUrl.dashVideo)
        val audioTrack = requireNotNull(playUrl.dashAudio)
        val output = uniqueOutputFile(directory, buildFileName(video.title, video.aid, "mp4"), task.id)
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
            onProgress = onProgress
        )
        resumableDownloader.download(
            urls = audioTrack.urls,
            target = audioFile,
            expectedBytes = audioTrack.size,
            referer = video.referer,
            baseOffset = videoFile.length(),
            totalBytes = total,
            onProgress = onProgress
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
            val session = try {
                executeFfmpegCancellable(
                    arrayOf(
                        "-y", "-i", videoFile.absolutePath, "-i", audioFile.absolutePath,
                        "-map", "0:v:0", "-map", "1:a:0", "-c", "copy",
                        "-movflags", "+faststart", output.absolutePath
                    )
                )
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
            check(output.isFile && output.length() > 0L) { "FFmpeg没有生成有效MP4文件" }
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

    private suspend fun downloadWithYtDlp(
        task: DownloadTask,
        sourceUrl: String,
        title: String,
        onProgress: suspend (EngineProgress) -> Unit
    ): EngineResult {
        if (!runCatching { YtDlp.init(appContext) }.isSuccess) {
            throw IllegalStateException("DASH视频需要音视频合并，但yt-dlp运行环境初始化失败")
        }
        val directory = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "downloads")
            .apply { check(isDirectory || mkdirs()) { "无法创建下载目录" } }
        val outputTemplate = File(directory, "${task.id}-%(title).150B.%(ext)s").absolutePath
        val request = YtDlpRequest(sourceUrl)
            .setOutputTemplate(outputTemplate)
            .addOption("--no-playlist")
            .addOption("--newline")
            .addOption("--no-warnings")
            .addOption("--merge-output-format", "mp4")
            .addOption("-f", formatSelector(task.quality))
        cookieVault.read(CookieAccount.BILIBILI)?.takeIf { it.isNotBlank() }?.let {
            request.addOption("--add-header", "Cookie: $it")
        }
        val callback = DownloadProgressCallback { progress, _, line ->
            val parsed = com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpProgressParser.parse(line.orEmpty())
            val percent = parsed.percent
                ?: progress.takeIf { it.isFinite() }?.coerceIn(0f, 100f)
                ?: 0f
            val total = parsed.totalBytes
            val downloaded = parsed.downloadedBytes
                ?: total?.let { (it * percent / 100f).toLong() }
                ?: 0L
            val phase = if (parsed.merging) EnginePhase.MERGING else EnginePhase.TRANSFERRING
            kotlinx.coroutines.runBlocking {
                onProgress(
                    EngineProgress(
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        bytesPerSecond = parsed.bytesPerSecond ?: 0L,
                        progressPercent = percent,
                        phase = phase
                    )
                )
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
            throw IllegalStateException("B站DASH下载或音视频合并失败，yt-dlp退出码：${response.exitCode}。请检查网络和视频权限")
        }
        val output = directory.listFiles()
            ?.filter { it.isFile && it.name.startsWith("${task.id}-") && !it.name.endsWith(".part") }
            ?.maxByOrNull { it.lastModified() }
            ?: throw IllegalStateException("yt-dlp已结束，但没有找到合并后的文件")
        if (output.length() <= 0L) throw IllegalStateException("合并后的文件为空")
        onProgress(EngineProgress(output.length(), output.length(), 0L, 100f, EnginePhase.POST_PROCESSING))
        return EngineResult(output.absolutePath)
    }

    internal fun formatSelector(quality: String?): String {
        val fromCatalog = BiliQualityCatalog.fromSelection(quality)
        val raw = quality?.filter(Char::isDigit)?.toIntOrNull()
        val height = fromCatalog?.minHeight ?: when (raw) {
            16 -> 360
            32 -> 480
            64, 74 -> 720
            80, 112, 116 -> 1080
            120, 125, 126 -> 2160
            127 -> 4320
            else -> raw
        }
        return if (height != null && height in 144..4320) {
            "bestvideo[height<=$height]+bestaudio/best[height<=$height]"
        } else {
            "bestvideo+bestaudio/best"
        }
    }

    private fun JSONObject.toSegment(): Segment? {
        val urls = buildList {
            val primary = optString("baseUrl").ifBlank { optString("url") }
            if (primary.startsWith("http://") || primary.startsWith("https://")) add(primary)
            val backups = optJSONArray("backupUrl") ?: optJSONArray("backup_url")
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

    private fun buildFileName(title: String, aid: Long, extension: String = "mp4"): String {
        val safe = title.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_")
            .trim().trim('.').take(100).ifBlank { "bilibili_video" }
        val safeExtension = extension.lowercase().takeIf {
            it in setOf("mp4", "flv", "ts", "m4s", "blv")
        } ?: "mp4"
        return "av${aid}-${safe}.${safeExtension}"
    }

    private fun uniqueOutputFile(directory: File, fileName: String, taskId: String): File {
        val candidate = File(directory, fileName)
        return File(
            directory,
            candidate.nameWithoutExtension + "-" + taskId.take(8) + "." + candidate.extension
        )
    }

    private data class Video(val aid: Long, val cid: Long, val title: String, val referer: String)
    private data class Segment(val urls: List<String>, val size: Long)
    private data class PlayUrl(
        val segments: List<Segment>,
        val dashVideo: Segment? = null,
        val dashAudio: Segment? = null,
        val container: String = "mp4"
    )

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
