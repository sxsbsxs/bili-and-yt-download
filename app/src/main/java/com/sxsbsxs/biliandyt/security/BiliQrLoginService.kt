package com.sxsbsxs.biliandyt.security

import okhttp3.Cookie
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class BiliQrState { WAITING, SCANNED, EXPIRED, SUCCESS }
data class BiliQrChallenge(val url: String, val key: String)
data class BiliQrPollResult(val state: BiliQrState, val cookie: String? = null, val message: String = "")

class BiliQrLoginService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    fun generate(): BiliQrChallenge {
        val request = Request.Builder()
            .url("https://passport.bilibili.com/x/passport-login/web/qrcode/generate")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .get().build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "申请B站登录二维码失败：HTTP " + response.code }
            val root = JSONObject(response.body?.string().orEmpty())
            check(root.optInt("code", -1) == 0) { "B站二维码服务返回错误：" + root.optString("message", "未知错误") }
            val data = root.optJSONObject("data") ?: error("B站没有返回二维码数据")
            val qrUrl = data.optString("url")
            val key = data.optString("qrcode_key")
            require(qrUrl.startsWith("https://") && key.matches(Regex("[A-Za-z0-9]{16,64}"))) {
                "B站返回的二维码数据无效"
            }
            BiliQrChallenge(qrUrl, key)
        }
    }

    fun poll(challenge: BiliQrChallenge): BiliQrPollResult {
        val url = okhttp3.HttpUrl.Builder().scheme("https").host("passport.bilibili.com")
            .addPathSegments("x/passport-login/web/qrcode/poll")
            .addQueryParameter("qrcode_key", challenge.key).build()
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/").get().build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "检查B站登录状态失败：HTTP " + response.code }
            val root = JSONObject(response.body?.string().orEmpty())
            check(root.optInt("code", -1) == 0) {
                "B站登录状态查询失败：" + root.optString("message", "未知错误")
            }
            val data = root.optJSONObject("data") ?: error("B站登录状态响应缺少data字段")
            when (data.optInt("code", -1)) {
                86101 -> BiliQrPollResult(BiliQrState.WAITING, message = "等待扫码")
                86090 -> BiliQrPollResult(BiliQrState.SCANNED, message = "已扫码，请在手机上确认")
                86038 -> BiliQrPollResult(BiliQrState.EXPIRED, message = "二维码已过期，请重新生成")
                0 -> {
                    val cookies = Cookie.parseAll(response.request.url, response.headers)
                        .filter { it.name in REQUIRED_COOKIES }.associateBy { it.name }
                    val missing = listOf("SESSDATA", "bili_jct", "DedeUserID")
                        .filter { cookies[it]?.value.isNullOrBlank() }
                    check(missing.isEmpty()) {
                        "B站登录成功响应没有返回完整凭证（缺少 " + missing.joinToString() + "），请重新扫码"
                    }
                    val cookieHeader = cookies.values.sortedBy { it.name }
                        .joinToString("; ") { it.name + "=" + it.value }
                    check(verifySession(cookieHeader)) {
                        "二维码已确认，但 Bilibili 未确认当前账号登录状态，请重新扫码。"
                    }
                    BiliQrPollResult(BiliQrState.SUCCESS, cookieHeader, "登录成功")
                }
                else -> BiliQrPollResult(BiliQrState.WAITING,
                    message = data.optString("message").ifBlank { "等待确认" })
            }
        }
    }


    data class AccountProfile(val name: String, val faceUrl: String?)

    /** Fetches the authenticated account identity from Bilibili's official nav endpoint. */
    fun getAccountProfile(cookieHeader: String): AccountProfile? {
        val request = Request.Builder()
            .url("https://api.bilibili.com/x/web-interface/nav")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .header("Cookie", cookieHeader)
            .get().build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "读取B站账号资料失败：HTTP " + response.code }
            val root = JSONObject(response.body?.string().orEmpty())
            val data = root.optJSONObject("data") ?: return@use null
            if (root.optInt("code", -1) != 0 || !data.optBoolean("isLogin", false)) return@use null
            val name = data.optString("uname").trim()
            if (name.isBlank()) return@use null
            AccountProfile(name, data.optString("face").takeIf { it.startsWith("https://") })
        }
    }

    fun verifySession(cookieHeader: String): Boolean {
        val request = Request.Builder()
            .url("https://api.bilibili.com/x/web-interface/nav")
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.bilibili.com/")
            .header("Cookie", cookieHeader)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "二维码已确认，但账号状态验证失败：HTTP " + response.code }
            val root = JSONObject(response.body?.string().orEmpty())
            val data = root.optJSONObject("data")
            return root.optInt("code", -1) == 0 && data?.optBoolean("isLogin", false) == true
        }
    }

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
        val REQUIRED_COOKIES = setOf("SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "sid")
    }
}
