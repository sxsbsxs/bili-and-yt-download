package com.sxsbsxs.biliandyt.engine.bilibili

import android.util.Log
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import kotlinx.coroutines.CancellationException

enum class BiliApiErrorKind { AUTH_REQUIRED, ACCESS_DENIED, NOT_FOUND, RATE_LIMITED, API_ERROR }

class BiliApiException(
    val apiCode: Int,
    val kind: BiliApiErrorKind,
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

/**
 * Single HTTP/API boundary for native Bilibili business logic.
 *
 * Playurl uses WBI signing, a short-lived in-memory mixin-key cache, and at most two playurl
 * attempts. An unauthenticated qn=80 attempt includes try_look=1; its sole fallback removes
 * try_look and requests qn=64. The fallback is deliberately a single request, not an unbounded
 * retry loop.
 */
class BiliApi(
    private val client: OkHttpClient,
    private val cookieVault: CookieVault
) {
    fun resolveRedirect(url: String): HttpUrl {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .get()
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("B站分享链接解析失败：HTTP " + response.code)
            }
            response.request.url
        }
    }

    fun getVideoView(bvid: String?, aid: String?): JSONObject {
        require(!bvid.isNullOrBlank() || !aid.isNullOrBlank()) {
            "B站视频标识缺失：需要BV号或av号"
        }
        val url = HttpUrl.Builder()
            .scheme("https")
            .host(API_HOST)
            .addPathSegments("x/web-interface/view")
            .apply {
                if (!bvid.isNullOrBlank()) addQueryParameter("bvid", bvid)
                else addQueryParameter("aid", aid)
            }
            .build()
        return requestJson(url)
    }

    fun getPlayUrl(aid: Long, cid: Long, quality: Int, allowFallback: Boolean = true): JSONObject {
        require(aid > 0L && cid > 0L) { "B站视频AID/CID无效" }
        val requestedQn = quality.takeIf { it > 0 } ?: 80
        val hasSessionCookie = readBilibiliCookie() != null

        var firstFailure: Exception? = null
        try {
            val first = requestPlayUrl(
                aid = aid,
                cid = cid,
                quality = requestedQn,
                hasSessionCookie = hasSessionCookie,
                forceRefreshWbiKey = false
            )
            // qn=127 (BEST) asks for the highest quality available; most videos do
            // not have an 8K track, so any usable returned video track is a success.
            val firstAccepted = if (requestedQn >= 127) {
                hasFallbackMedia(first, requestedQn)
            } else {
                hasExactDashVideo(first, requestedQn)
            }
            if (firstAccepted) return first
            firstFailure = IllegalStateException(
                "B站 playurl 成功返回，但 DASH 中没有 qn=$requestedQn 视频轨道"
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            firstFailure = failure
        }

        if (!allowFallback) {
            throw IllegalStateException("B站播放地址首次请求失败，已按设置关闭自动刷新/回退。", firstFailure)
        }

        // Do not exceed two playurl requests. For the ordinary 1080P request the one fallback
        // simultaneously removes try_look and lowers qn to 64 (720P).
        val fallbackQn = if (requestedQn > 64) 64 else requestedQn
        // Refresh the key once only for WBI/signature-related API rejection codes.
        val firstApiCode = (firstFailure as? BiliApiException)?.apiCode
        val refreshWbiKey = firstApiCode == -403 || firstApiCode == -352

        try {
            val fallback = requestPlayUrl(
                aid = aid,
                cid = cid,
                quality = fallbackQn,
                hasSessionCookie = true,
                forceRefreshWbiKey = refreshWbiKey
            )
            if (hasFallbackMedia(fallback, fallbackQn)) {
                if (fallbackQn != requestedQn) {
                    Log.w(
                        TAG,
                        "Bilibili qn=$requestedQn unavailable; using qn<=$fallbackQn after one fallback request"
                    )
                } else {
                    Log.w(TAG, "Bilibili playurl fallback succeeded at qn=$fallbackQn")
                }
                return fallback
            }
            throw IllegalStateException(
                "B站第二次 playurl 响应没有可用的 qn<=$fallbackQn DASH 轨道或 DURL 流"
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (fallbackFailure: Exception) {
            firstFailure?.let { fallbackFailure.addSuppressed(it) }
            val message = buildString {
                append("B站播放地址获取失败：首次 qn=$requestedQn 请求失败；")
                append("唯一回退请求 qn=$fallbackQn 也未返回可用媒体流。")
                append(fallbackFailure.message ?: fallbackFailure.javaClass.simpleName)
            }
            Log.e(TAG, "Bilibili playurl exhausted two attempts (requested qn=$requestedQn, fallback qn=$fallbackQn)")
            throw IllegalStateException(message, fallbackFailure)
        }
    }

    private fun requestPlayUrl(
        aid: Long,
        cid: Long,
        quality: Int,
        hasSessionCookie: Boolean,
        forceRefreshWbiKey: Boolean
    ): JSONObject {
        val parameters = buildPlayUrlParameters(aid, cid, quality, hasSessionCookie)
        val mixinKey = getWbiMixinKey(forceRefreshWbiKey)
        val url = buildPlayUrlUrl(parameters, mixinKey, System.currentTimeMillis() / 1000L)
        val envelope = requestJsonEnvelope(url)
        return decodeApiResponse(envelope.toString())
    }

    private fun getWbiMixinKey(forceRefresh: Boolean): String = synchronized(WBI_CACHE_LOCK) {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            cachedMixinKey?.takeIf { now - cachedMixinKeyAt < WBI_CACHE_TTL_MS }
                ?.let { return@synchronized it }
        }

        val navUrl = HttpUrl.Builder()
            .scheme("https")
            .host(API_HOST)
            .addPathSegments("x/web-interface/nav")
            .build()
        val nav = requestJson(navUrl)
        val data = nav.optJSONObject("data")
            ?: throw IllegalStateException("B站 nav 响应缺少 data")
        val wbi = data.optJSONObject("wbi_img")
            ?: throw IllegalStateException("B站 nav 响应缺少 data.wbi_img")
        val imgKey = keyFromImageUrl(wbi.optString("img_url"))
        val subKey = keyFromImageUrl(wbi.optString("sub_url"))
        val mixinKey = BiliWbiSigner.createMixinKey(imgKey, subKey)
        cachedMixinKey = mixinKey
        cachedMixinKeyAt = now
        mixinKey
    }

    private fun keyFromImageUrl(value: String): String {
        require(value.isNotBlank()) { "B站 nav 返回空的 WBI 图片地址" }
        val fileName = value.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val key = fileName.substringBeforeLast('.', fileName)
        require(key.length >= 32) { "B站 nav 返回的 WBI 图片 key 无效" }
        return key
    }

    private fun hasExactDashVideo(response: JSONObject, quality: Int): Boolean {
        val dash = response.optJSONObject("data")?.optJSONObject("dash") ?: return false
        val videos = dash.optJSONArray("video") ?: return false
        val audios = dash.optJSONArray("audio") ?: return false
        val hasVideo = (0 until videos.length()).mapNotNull(videos::optJSONObject).any { track ->
            track.optInt("id") == quality && hasUsableMediaUrl(track)
        }
        val hasAudio = (0 until audios.length()).mapNotNull(audios::optJSONObject)
            .any(::hasUsableMediaUrl)
        return hasVideo && hasAudio
    }

    private fun hasFallbackMedia(response: JSONObject, quality: Int): Boolean {
        val data = response.optJSONObject("data") ?: return false
        val videos = data.optJSONObject("dash")?.optJSONArray("video")
        val audios = data.optJSONObject("dash")?.optJSONArray("audio")
        if (videos != null && audios != null) {
            val hasVideo = (0 until videos.length()).mapNotNull(videos::optJSONObject).any { track ->
                track.optInt("id") in 1..quality && hasUsableMediaUrl(track)
            }
            val hasAudio = (0 until audios.length()).mapNotNull(audios::optJSONObject)
                .any(::hasUsableMediaUrl)
            if (hasVideo && hasAudio) return true
        }
        // Some lower-quality responses are DURL-only. The native engine still supports them.
        val durl = data.optJSONArray("durl") ?: return false
        return (0 until durl.length()).mapNotNull(durl::optJSONObject).any(::hasUsableMediaUrl)
    }

    private fun hasUsableMediaUrl(track: JSONObject): Boolean {
        val primary = track.optString("base_url")
            .ifBlank { track.optString("baseUrl") }
            .ifBlank { track.optString("url") }
        if (primary.startsWith("https://") || primary.startsWith("http://")) return true
        val backups = track.optJSONArray("backup_url") ?: track.optJSONArray("backupUrl")
        return (0 until (backups?.length() ?: 0)).any { index ->
            val candidate = backups?.optString(index).orEmpty()
            candidate.startsWith("https://") || candidate.startsWith("http://")
        }
    }

    private fun readBilibiliCookie(): String? =
        runCatching { cookieVault.read(CookieAccount.BILIBILI) }
            .onFailure {
                // A broken/rotated local Keystore entry must not crash public playback.
                // Never include the cookie value or exception text in logs.
                Log.w(TAG, "Unable to read the saved Bilibili session; continuing without Cookie")
            }
            .getOrNull()
            ?.takeIf(String::isNotBlank)

    internal fun requestJson(url: HttpUrl): JSONObject =
        decodeApiResponse(requestJsonEnvelope(url).toString())

    private fun requestJsonEnvelope(url: HttpUrl): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .header("Accept", "application/json")
            .apply {
                readBilibiliCookie()?.let { header("Cookie", it) }
            }
            .get()
            .build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                when (response.code) {
                    403 -> throw BiliApiException(
                        -403,
                        BiliApiErrorKind.ACCESS_DENIED,
                        "B站接口拒绝请求（HTTP 403）"
                    )
                    404 -> throw BiliApiException(
                        -404,
                        BiliApiErrorKind.NOT_FOUND,
                        "B站接口资源不存在（HTTP 404）"
                    )
                    429 -> throw BiliApiException(
                        -412,
                        BiliApiErrorKind.RATE_LIMITED,
                        "B站接口请求频率受限（HTTP 429）"
                    )
                    else -> throw IllegalStateException("B站接口请求失败：HTTP " + response.code)
                }
            }
            response.body?.string() ?: throw IllegalStateException("B站接口返回空响应")
        }
        return try {
            JSONObject(body)
        } catch (failure: Exception) {
            throw IllegalStateException("B站接口返回的内容不是有效JSON", failure)
        }
    }

    companion object {
        private const val API_HOST = "api.bilibili.com"
        private const val TAG = "BiliApi"
        private const val WBI_CACHE_TTL_MS = 6L * 60L * 60L * 1000L
        private val WBI_CACHE_LOCK = Any()

        @Volatile
        private var cachedMixinKey: String? = null

        @Volatile
        private var cachedMixinKeyAt: Long = 0L

        internal fun resetWbiCacheForTests() {
            synchronized(WBI_CACHE_LOCK) {
                cachedMixinKey = null
                cachedMixinKeyAt = 0L
            }
        }

        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"

        internal fun buildPlayUrlParameters(
            aid: Long,
            cid: Long,
            quality: Int,
            hasSessionCookie: Boolean
        ): Map<String, String> {
            require(aid > 0L && cid > 0L) { "B站视频AID/CID无效" }
            require(quality > 0) { "B站画质 qn 无效" }
            return buildMap {
                put("avid", aid.toString())
                put("cid", cid.toString())
                put("qn", quality.toString())
                put("fnval", "4048")
                put("fnver", "0")
                put("fourk", "1")
                if (!hasSessionCookie) put("try_look", "1")
            }
        }

        internal fun buildPlayUrlUrl(
            parameters: Map<String, String>,
            mixinKey: String,
            timestampSeconds: Long
        ): HttpUrl {
            val signature = BiliWbiSigner.sign(parameters, mixinKey, timestampSeconds)
            return HttpUrl.Builder()
                .scheme("https")
                .host(API_HOST)
                .addPathSegments("x/player/wbi/playurl")
                .apply {
                    signature.parameters.forEach { (key, value) ->
                        addQueryParameter(key, value)
                    }
                }
                .build()
        }

        internal fun decodeApiResponse(body: String): JSONObject {
            val json = JSONObject(body)
            val code = json.optInt("code", -1)
            if (code != 0) {
                val message = json.optString("message", "未知错误")
                throw BiliApiException(code, classifyError(code), errorMessage(code, message))
            }
            return json
        }

        internal fun classifyError(code: Int): BiliApiErrorKind = when (code) {
            -101, -102 -> BiliApiErrorKind.AUTH_REQUIRED
            -403 -> BiliApiErrorKind.ACCESS_DENIED
            -404 -> BiliApiErrorKind.NOT_FOUND
            -412, -509 -> BiliApiErrorKind.RATE_LIMITED
            else -> BiliApiErrorKind.API_ERROR
        }

        private fun errorMessage(code: Int, serverMessage: String): String =
            when (classifyError(code)) {
                BiliApiErrorKind.AUTH_REQUIRED -> "B站要求登录或当前登录态已失效：" + serverMessage
                BiliApiErrorKind.ACCESS_DENIED -> "当前账号无权访问该内容：" + serverMessage
                BiliApiErrorKind.NOT_FOUND -> "B站未找到该视频或分P：" + serverMessage
                BiliApiErrorKind.RATE_LIMITED -> "B站暂时限制了接口请求，请稍后重试：" + serverMessage
                BiliApiErrorKind.API_ERROR -> "B站接口错误（" + code + "）：" + serverMessage
            }
    }
}
