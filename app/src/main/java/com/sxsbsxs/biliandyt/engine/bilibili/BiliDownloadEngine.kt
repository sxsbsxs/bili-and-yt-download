package com.sxsbsxs.biliandyt.engine.bilibili

import android.content.Context
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.engine.DownloadEngine
import com.sxsbsxs.biliandyt.engine.EngineProgress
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

/**
 * Native Bilibili downloader for public progressive MP4 (DURL) streams.
 * DASH-only responses are rejected explicitly rather than producing a silent video-only file.
 */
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
        val video = resolveVideo(task.sourceUrl)
        val playUrl = resolveProgressiveUrl(video.aid, video.cid, task.quality)
        val directory = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "downloads")
            .apply { check(isDirectory || mkdirs()) { "无法创建下载目录" } }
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

    private fun resolveVideo(source: String): Video {
        val initial = source.trim()
        require(initial.startsWith("https://") || initial.startsWith("http://")) {
            "请输入有效的B站视频链接"
        }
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
        val requestedPage = resolved.queryParameter("p")?.toIntOrNull()
            ?: Regex("[?&]p=(\\d+)").find(initial)?.groupValues?.get(1)?.toIntOrNull()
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

    private fun resolveProgressiveUrl(aid: Long, cid: Long, requestedQuality: String?): PlayUrl {
        val requested = requestedQuality?.uppercase().orEmpty()
        val parsedQn = requested.filter { it.isDigit() }.toIntOrNull()
        val qn = when (parsedQn) {
            16, 32, 64, 80, 112, 116, 120, 125, 126, 127 -> parsedQn
            1080 -> 112
            720 -> 80
            480 -> 64
            360 -> 32
            else -> 80
        }
        val url = HttpUrl.Builder()
            .scheme("https").host("api.bilibili.com").addPathSegments("x/player/playurl")
            .addQueryParameter("avid", aid.toString())
            .addQueryParameter("cid", cid.toString())
            .addQueryParameter("qn", qn.toString())
            .addQueryParameter("fnval", "0")
            .addQueryParameter("fourk", "1")
            .build()
        val json = apiJson(url)
        val data = json.optJSONObject("data") ?: throw IllegalStateException(apiError(json))
        val durl = data.optJSONArray("durl")
            ?: throw UnsupportedOperationException(
                "该视频仅返回DASH分离音视频流，当前原生引擎尚未接入音视频合并，已停止下载以避免生成无声文件"
            )
        val segments = (0 until durl.length()).mapNotNull { index ->
            durl.optJSONObject(index)?.let { item ->
                val streamUrl = item.optString("url").takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    ?: item.optJSONArray("backup_url")?.optString(0)?.takeIf { it.startsWith("http") }
                streamUrl?.let { Segment(it, item.optLong("size").coerceAtLeast(0L)) }
            }
        }
        if (segments.isEmpty()) throw IllegalStateException("B站未返回可下载的视频流")
        return PlayUrl(segments)
    }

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
    private data class PlayUrl(val segments: List<Segment>)

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
        const val qn1080 = 112
    }
}
