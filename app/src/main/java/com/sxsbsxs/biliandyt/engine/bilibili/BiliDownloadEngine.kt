package com.sxsbsxs.biliandyt.engine.bilibili

import android.content.Context
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.engine.DownloadEngine
import com.sxsbsxs.biliandyt.engine.EngineProgress
import com.sxsbsxs.biliandyt.engine.EnginePhase
import com.sxsbsxs.biliandyt.engine.EngineResult
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl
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
        val output = File(directory, buildFileName(video.title, video.aid))
        if (output.exists() && !output.delete()) throw IllegalStateException("无法覆盖已有文件")
        val total = playUrl.segments.sumOf { it.size }
        var downloaded = 0L
        val startedAt = System.nanoTime()

        FileOutputStream(output, false).buffered().use { sink ->
            playUrl.segments.forEach { segment ->
                val request = request(segment.url, video.referer)
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("B站视频流请求失败：HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("B站返回了空视频流")
                    body.byteStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 4)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            sink.write(buffer, 0, count)
                            downloaded += count
                            val elapsedSeconds = ((System.nanoTime() - startedAt) / 1_000_000_000.0)
                                .coerceAtLeast(0.001)
                            onProgress(
                                EngineProgress(
                                    downloadedBytes = downloaded,
                                    totalBytes = total.takeIf { it > 0L },
                                    bytesPerSecond = (downloaded / elapsedSeconds).toLong()
                                )
                            )
                        }
                    }
                }
            }
        }
        if (!output.isFile || output.length() == 0L) {
            output.delete()
            throw IllegalStateException("B站视频流为空，下载未生成有效文件")
        }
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
        val initialHost = runCatching { HttpUrl.get(initial).host.lowercase() }.getOrNull()
            ?: throw IllegalArgumentException("B站链接格式无效")
        val allowed = initialHost == "bilibili.com" || initialHost.endsWith(".bilibili.com") ||
            initialHost == "b23.tv" || initialHost.endsWith(".b23.tv") ||
            initialHost == "bili2233.cn" || initialHost.endsWith(".bili2233.cn") ||
            initialHost == "bili2233.ch" || initialHost.endsWith(".bili2233.ch")
        require(allowed) { "该链接不是受支持的B站域名：$initialHost" }
        val resolved = client.newCall(
            Request.Builder().url(initial).header("User-Agent", USER_AGENT).get().build()
        ).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("视频链接解析失败：HTTP ${response.code}")
            response.request.url
        }
        val bvid = Regex("BV[0-9A-Za-z]{10}").find(resolved.toString())?.value
            ?: Regex("BV[0-9A-Za-z]{10}").find(initial)?.value
        val aid = Regex("(?:^|[/=])av(\\d+)", RegexOption.IGNORE_CASE)
            .find(resolved.encodedPath + "?" + resolved.encodedQuery.orEmpty())?.groupValues?.get(1)
            ?: Regex("(?:^|[/=])av(\\d+)", RegexOption.IGNORE_CASE)
                .find(initial)?.groupValues?.get(1)
        if (bvid == null && aid == null) {
            throw IllegalArgumentException("无法从链接中识别B站视频：请使用BV号、av号或B站分享链接")
        }

        val viewUrl = resolved.newBuilder()
            .scheme("https").host("api.bilibili.com").encodedPath("/x/web-interface/view")
            .query(null).apply {
                if (bvid != null) addQueryParameter("bvid", bvid)
                else if (aid != null) addQueryParameter("aid", aid)
            }.build()
        val json = apiJson(viewUrl)
        val data = json.optJSONObject("data") ?: throw IllegalStateException(apiError(json))
        val pages = data.optJSONArray("pages")
        val originalUrl = runCatching { HttpUrl.get(initial) }.getOrNull()
        val requestedPage = resolved.queryParameter("p")?.toIntOrNull()
            ?: originalUrl?.queryParameter("p")?.toIntOrNull()
            ?: 1
        val page = (0 until (pages?.length() ?: 0))
            .mapNotNull { pages?.optJSONObject(it) }
            .firstOrNull { it.optInt("page", 1) == requestedPage }
            ?: pages?.optJSONObject(0)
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
        val qn = when {
            "8K" in requested -> 127
            "4K" in requested || "2160" in requested -> 120
            "DOLBY" in requested || "杜比" in requested -> 126
            "HDR" in requested -> 125
            "1080P+" in requested || "1080+" in requested -> 112
            "1080P60" in requested || "1080P 60" in requested -> 116
            "720P60" in requested || "720P 60" in requested -> 74
            parsedQn in setOf(16, 32, 64, 74, 80, 112, 116, 120, 125, 126, 127) -> parsedQn
            parsedQn == 1080 -> 80
            parsedQn == 720 -> 64
            parsedQn == 480 -> 32
            parsedQn == 360 -> 16
            else -> 80
        }
        val url = HttpUrl.Builder()
            .scheme("https").host("api.bilibili.com").addPathSegments("x/player/playurl")
            .addQueryParameter("avid", aid.toString())
            .addQueryParameter("cid", cid.toString())
            .addQueryParameter("qn", qn.toString())
            .addQueryParameter("fnval", "4048")
            .addQueryParameter("fnver", "0")
            .addQueryParameter("fourk", "1")
            .build()
        val json = apiJson(url)
        val data = json.optJSONObject("data") ?: throw IllegalStateException(apiError(json))
        val durl = data.optJSONArray("durl")
        val segments = (0 until (durl?.length() ?: 0)).mapNotNull { index ->
            durl?.optJSONObject(index)?.let { item ->
                item.streamUrl()?.let { Segment(it, item.optLong("size").coerceAtLeast(0L)) }
            }
        }
        if (segments.isNotEmpty()) return PlayUrl(segments = segments)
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
        val videoTrack = selectedVideo.streamUrl()?.let { Segment(it, selectedVideo.optLong("size").coerceAtLeast(0L)) }
            ?: throw IllegalStateException("B站视频轨道地址为空")
        val audioTrack = selectedAudio.streamUrl()?.let { Segment(it, selectedAudio.optLong("size").coerceAtLeast(0L)) }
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
        val output = File(directory, buildFileName(video.title, video.aid))
        val videoFile = File(directory, task.id + ".video.m4s")
        val audioFile = File(directory, task.id + ".audio.m4s")
        output.delete()
        videoFile.delete()
        audioFile.delete()
        var downloaded = 0L
        val total = (videoTrack.size + audioTrack.size).takeIf { it > 0L }
        val startedAt = System.nanoTime()
        suspend fun fetchTrack(track: Segment, target: File) {
            client.newCall(request(track.url, video.referer)).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("B站DASH轨道下载失败：HTTP " + response.code)
                val body = response.body ?: throw IllegalStateException("B站DASH轨道响应为空")
                body.byteStream().use { input ->
                    target.outputStream().buffered().use { sink ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 8)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            sink.write(buffer, 0, count)
                            downloaded += count
                            val elapsed = ((System.nanoTime() - startedAt) / 1_000_000_000.0).coerceAtLeast(0.001)
                            onProgress(EngineProgress(downloaded, total, (downloaded / elapsed).toLong()))
                        }
                    }
                }
            }
            check(target.isFile && target.length() > 0L) { "B站DASH轨道下载结果为空" }
        }
        try {
            fetchTrack(videoTrack, videoFile)
            fetchTrack(audioTrack, audioFile)
            val elapsedBeforeMux = ((System.nanoTime() - startedAt) / 1_000_000_000.0)
                .coerceAtLeast(0.001)
            onProgress(
                EngineProgress(
                    downloadedBytes = downloaded,
                    totalBytes = total,
                    bytesPerSecond = (downloaded / elapsedBeforeMux).toLong(),
                    phase = EnginePhase.MERGING
                )
            )
            val session = FFmpegKit.executeWithArguments(
                arrayOf(
                    "-y", "-i", videoFile.absolutePath, "-i", audioFile.absolutePath,
                    "-map", "0:v:0", "-map", "1:a:0", "-c", "copy",
                    "-movflags", "+faststart", output.absolutePath
                )
            )
            if (!ReturnCode.isSuccess(session.returnCode)) {
                throw IllegalStateException("FFmpeg音视频封装失败：" + (session.failStackTrace ?: session.returnCode))
            }
            check(output.isFile && output.length() > 0L) { "FFmpeg没有生成有效MP4文件" }
            onProgress(EngineProgress(downloaded, total ?: downloaded, 0L, 100f))
            return EngineResult(output.absolutePath)
        } finally {
            videoFile.delete()
            audioFile.delete()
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
        val outputTemplate = File(directory, "av${task.id}.%(ext)s").absolutePath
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
        val callback = DownloadProgressCallback { percent, _, _ ->
            val value = percent.takeIf { it.isFinite() }?.coerceIn(0f, 100f) ?: 0f
            kotlinx.coroutines.runBlocking {
                onProgress(EngineProgress(0L, null, 0L, value))
            }
        }
        val response = try {
            YtDlp.executeAsync(request, callback).get()
        } catch (failure: ExecutionException) {
            throw (failure.cause ?: failure)
        }
        if (!response.isSuccess) {
            throw IllegalStateException("B站DASH下载或音视频合并失败，yt-dlp退出码：${response.exitCode}。请检查网络和视频权限")
        }
        val output = directory.listFiles()
            ?.filter { it.isFile && it.name.startsWith("av${task.id}.") && !it.name.endsWith(".part") }
            ?.maxByOrNull { it.lastModified() }
            ?: throw IllegalStateException("yt-dlp已结束，但没有找到合并后的文件")
        if (output.length() <= 0L) throw IllegalStateException("合并后的文件为空")
        onProgress(EngineProgress(output.length(), output.length(), 0L, 100f))
        return EngineResult(output.absolutePath)
    }

    private fun formatSelector(quality: String?): String {
        val raw = quality?.filter { it.isDigit() }?.toIntOrNull()
        val height = when (raw) {
            16 -> 360
            32 -> 480
            64, 74 -> 720
            80, 112, 116 -> 1080
            120 -> 2160
            125, 126 -> 2160
            127 -> 4320
            else -> raw
        }
        return if (height != null && height in 144..4320) {
            "bestvideo[height<=$height]+bestaudio/best[height<=$height]/best"
        } else {
            "bestvideo+bestaudio/best"
        }
    }

    private fun JSONObject.streamUrl(): String? =
        optString("baseUrl").takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?: optString("url").takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?: optJSONArray("backupUrl")?.optString(0)?.takeIf { it.startsWith("http") }
            ?: optJSONArray("backup_url")?.optString(0)?.takeIf { it.startsWith("http") }

    private fun apiJson(url: HttpUrl): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .header("Accept", "application/json")
            .apply {
                cookieVault.read(CookieAccount.BILIBILI)?.takeIf { it.isNotBlank() }
                    ?.let { header("Cookie", it) }
            }
            .get()
            .build()
        val text = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("B站接口请求失败：HTTP ${response.code}")
            response.body?.string() ?: throw IllegalStateException("B站接口返回空响应")
        }
        val json = JSONObject(text)
        if (json.optInt("code", -1) != 0) throw IllegalStateException(apiError(json))
        return json
    }

    private fun apiError(json: JSONObject): String =
        "B站接口错误（${json.optInt("code", -1)}）：${json.optString("message", "未知错误")}"

    private fun request(url: String, referer: String) = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Referer", referer)
        .header("Accept", "*/*")
        .get()
        .build()

    private fun buildFileName(title: String, aid: Long): String {
        val safe = title.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_")
            .trim().trim('.').take(100).ifBlank { "bilibili_video" }
        return "av${aid}-${safe}.mp4"
    }

    private data class Video(val aid: Long, val cid: Long, val title: String, val referer: String)
    private data class Segment(val url: String, val size: Long)
    private data class PlayUrl(
        val segments: List<Segment>,
        val dashVideo: Segment? = null,
        val dashAudio: Segment? = null
    )

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
