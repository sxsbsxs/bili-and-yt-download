package com.sxsbsxs.biliandyt.engine.bilibili

import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

enum class BiliApiErrorKind { AUTH_REQUIRED, ACCESS_DENIED, NOT_FOUND, RATE_LIMITED, API_ERROR }

class BiliApiException(
    val apiCode: Int,
    val kind: BiliApiErrorKind,
    message: String
) : IllegalStateException(message)

/** Single HTTP/API boundary for native Bilibili business logic. */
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
            .host("api.bilibili.com")
            .addPathSegments("x/web-interface/view")
            .apply {
                if (!bvid.isNullOrBlank()) addQueryParameter("bvid", bvid)
                else addQueryParameter("aid", aid)
            }
            .build()
        return requestJson(url)
    }

    fun getPlayUrl(aid: Long, cid: Long, quality: Int): JSONObject {
        require(aid > 0L && cid > 0L) { "B站视频AID/CID无效" }
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("api.bilibili.com")
            .addPathSegments("x/player/playurl")
            .addQueryParameter("avid", aid.toString())
            .addQueryParameter("cid", cid.toString())
            .addQueryParameter("qn", quality.toString())
            .addQueryParameter("fnval", "4048")
            .addQueryParameter("fnver", "0")
            .addQueryParameter("fourk", "1")
            .apply { if (cookieVault.read(CookieAccount.BILIBILI).isNullOrBlank()) addQueryParameter("try_look", "1") }
            .build()
        return requestJson(url)
    }

    internal fun requestJson(url: HttpUrl): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .header("Accept", "application/json")
            .apply {
                cookieVault.read(CookieAccount.BILIBILI)
                    ?.takeIf(String::isNotBlank)
                    ?.let { header("Cookie", it) }
            }
            .get()
            .build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("B站接口请求失败：HTTP " + response.code)
            }
            response.body?.string() ?: throw IllegalStateException("B站接口返回空响应")
        }
        return decodeApiResponse(body)
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"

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
