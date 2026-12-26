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
 * Playurl uses the official non-WBI endpoint first, with signed WBI as a compatibility fallback.
 * Anonymous requests keep try_look=1 for every quality attempt: removing it makes public videos
 * fail with "账号未登录". A successful response with a lower public quality is accepted immediately.
 * API failures use a bounded quality ladder (80/64/32/16), refreshing the WBI key at most once for
 * signature errors. Anonymous nav=-101 responses may still supply the public WBI keys.
 */
class BiliApi(
    private val client: OkHttpClient,
    private val cookieVault: CookieVault,
    private val cookieProvider: (() -> String?)? = null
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

    fun getPlayUrl(
        aid: Long,
        cid: Long,
        quality: Int,
        allowFallback: Boolean = true,
        bvid: String? = null
    ): JSONObject {
        require(aid > 0L && cid > 0L) { "B站视频AID/CID无效" }
        val requestedQn = quality.takeIf { it > 0 } ?: 80
        val hadSessionCookie = readBilibiliCookie() != null
        var useSessionCookie = hadSessionCookie
        val qualities = buildList {
            add(requestedQn)
            if (allowFallback) {
                listOf(80, 64, 32, 16).filter { it < requestedQn }.forEach(::add)
            }
        }.distinct()
        val failures = mutableListOf<Exception>()
        var refreshWbiKey = false
        var refreshedWbiKey = false

        qualities.forEach { attemptQn ->
            val forceRefresh = refreshWbiKey && !refreshedWbiKey
            if (forceRefresh) refreshedWbiKey = true
            try {
                val response = requestPlayUrl(
                    aid = aid,
                    cid = cid,
                    quality = attemptQn,
                    hasSessionCookie = useSessionCookie,
                    forceRefreshWbiKey = forceRefresh,
                    bvid = bvid
                )
                // Bilibili may return a lower public quality even for a successful qn=80
                // request. That is a playable anonymous response, not an authentication error.
                if (hasFallbackMedia(response, attemptQn)) {
                    val actualQn = response.optJSONObject("data")?.optInt("quality") ?: attemptQn
                    if (actualQn < requestedQn) {
                        Log.w(TAG, "Bilibili qn=$requestedQn unavailable; using public qn=$actualQn")
                    }
                    return response
                }
                failures += IllegalStateException(
                    "B站 qn=$attemptQn 响应没有可用的 DASH 轨道或 DURL 流"
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failures += failure
                val apiFailure = failure as? BiliApiException
                if (apiFailure?.kind == BiliApiErrorKind.AUTH_REQUIRED && useSessionCookie) {
                    // Keep the saved credential, but do not let an expired login block public
                    // playback. The next quality attempt is anonymous and includes try_look=1.
                    useSessionCookie = false
                    Log.w(TAG, "Bilibili session was rejected; retrying public playback anonymously")
                }
                if (apiFailure?.apiCode == -403 || apiFailure?.apiCode == -352) refreshWbiKey = true
            }
        }

        val lastFailure = failures.last()
        failures.dropLast(1).forEach(lastFailure::addSuppressed)
        if (!allowFallback) {
            throw IllegalStateException("B站播放地址首次请求失败，已按设置关闭自动刷新/回退。", lastFailure)
        }
        val authRequired = failures.filterIsInstance<BiliApiException>()
            .any { it.kind == BiliApiErrorKind.AUTH_REQUIRED }
        val message = buildString {
            append("B站播放地址获取失败：已尝试 ")
            append(qualities.joinToString(" / ") { "qn=$it" })
            append("。")
            if (authRequired) {
                if (hadSessionCookie) {
                    append("当前登录态可能已失效，也已尝试匿名公开画质。")
                } else {
                    append("该内容可能需要登录或会员权限；普通公开视频无需登录。")
                }
            }
            append(lastFailure.message ?: lastFailure.javaClass.simpleName)
        }
        Log.e(TAG, "Bilibili playurl exhausted quality attempts: $qualities")
        throw IllegalStateException(message, lastFailure)
    }

    private fun requestPlayUrl(
        aid: Long,
        cid: Long,
        quality: Int,
        hasSessionCookie: Boolean,
        forceRefreshWbiKey: Boolean,
        bvid: String?
    ): JSONObject {
        val parameters = buildPlayUrlParameters(aid, cid, quality, hasSessionCookie, bvid)
        var standardFailure: Exception? = null
        try {
            // The official non-WBI endpoint currently returns complete DASH/DURL payloads for
            // both anonymous and logged-in playback. WBI may return only v_voucher even with a
            // valid signature, so it must not be the sole playback path.
            val response = decodeApiResponse(
                requestJsonEnvelope(
                    buildStandardPlayUrlUrl(parameters),
                    includeSessionCookie = hasSessionCookie
                ).toString()
            )
            if (hasPlayUrlPayload(response)) return response
            standardFailure = IllegalStateException("B站普通播放接口未返回媒体流或画质信息")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            standardFailure = failure
        }

        // Repeating the same authentication/not-found/rate-limit failure through WBI only adds
        // requests. Other failures and voucher-only responses get one signed compatibility try.
        val apiFailure = standardFailure as? BiliApiException
        if (apiFailure != null && apiFailure.kind in setOf(
                BiliApiErrorKind.AUTH_REQUIRED,
                BiliApiErrorKind.NOT_FOUND,
                BiliApiErrorKind.RATE_LIMITED
            )
        ) throw apiFailure

        try {
            val mixinKey = getWbiMixinKey(forceRefreshWbiKey)
            val url = buildPlayUrlUrl(parameters, mixinKey, System.currentTimeMillis() / 1000L)
            val response = decodeApiResponse(
                requestJsonEnvelope(url, includeSessionCookie = hasSessionCookie).toString()
            )
            if (!hasPlayUrlPayload(response)) {
                throw IllegalStateException("B站 WBI 播放接口仅返回验证凭证，未返回媒体流")
            }
            return response
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (wbiFailure: Exception) {
            standardFailure?.let(wbiFailure::addSuppressed)
            throw wbiFailure
        }
    }

    private fun hasPlayUrlPayload(response: JSONObject): Boolean {
        val data = response.optJSONObject("data") ?: return false
        return data.has("dash") || data.has("durl") ||
            data.has("accept_quality") || data.has("support_formats")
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
        // WBI image keys are public. Do not let an expired account cookie prevent an
        // anonymous fallback from even obtaining the signing key.
        val envelope = requestJsonEnvelope(navUrl, includeSessionCookie = false)
        val data = envelope.optJSONObject("data")
        // Anonymous nav legitimately returns code=-101 while still providing public WBI keys.
        // Only reject the envelope when those keys are absent; do not require isLogin=true.
        val wbi = data?.optJSONObject("wbi_img")
        if (wbi == null) {
            decodeApiResponse(envelope.toString())
            throw IllegalStateException("B站 nav 响应缺少 data.wbi_img")
        }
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
        runCatching {
            if (cookieProvider != null) cookieProvider.invoke()
            else cookieVault.read(CookieAccount.BILIBILI)
        }
            .onFailure {
                // A broken/rotated local Keystore entry must not crash public playback.
                // Never include the cookie value or exception text in logs.
                Log.w(TAG, "Unable to read the saved Bilibili session; continuing without Cookie")
            }
            .getOrNull()
            ?.takeIf(String::isNotBlank)

    internal fun requestJson(url: HttpUrl): JSONObject =
        decodeApiResponse(requestJsonEnvelope(url).toString())

    private fun requestJsonEnvelope(url: HttpUrl, includeSessionCookie: Boolean = true): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .header("Accept", "application/json")
            .apply {
                if (includeSessionCookie) readBilibiliCookie()?.let { header("Cookie", it) }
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
            hasSessionCookie: Boolean,
            bvid: String? = null
        ): Map<String, String> {
            require(aid > 0L && cid > 0L) { "B站视频AID/CID无效" }
            require(quality > 0) { "B站画质 qn 无效" }
            return buildMap {
                if (!bvid.isNullOrBlank()) put("bvid", bvid) else put("avid", aid.toString())
                put("cid", cid.toString())
                put("qn", quality.toString())
                put("fnval", "4048")
                put("fnver", "0")
                put("fourk", "1")
                if (!hasSessionCookie) put("try_look", "1")
            }
        }

        internal fun buildStandardPlayUrlUrl(parameters: Map<String, String>): HttpUrl =
            HttpUrl.Builder()
                .scheme("https")
                .host(API_HOST)
                .addPathSegments("x/player/playurl")
                .apply {
                    parameters.forEach { (key, value) -> addQueryParameter(key, value) }
                }
                .build()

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
