package com.sxsbsxs.biliandyt.security

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class YoutubeAccountProfile(
    val name: String,
    val handle: String?,
    val avatarUrl: String?
)

/** Reads the signed-in YouTube account identity from the authenticated InnerTube account menu. */
class YoutubeAccountProfileService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()
) {
    fun fetch(cookieText: String): YoutubeAccountProfile? {
        val cookies = NetscapeCookieCodec.parse(cookieText)
            .filter {
                val domain = it.domain.trimStart('.').lowercase()
                domain == "youtube.com" || domain.endsWith(".youtube.com")
            }
            .filter { it.expiresEpochSeconds == 0L || it.expiresEpochSeconds > System.currentTimeMillis() / 1000L }
        val homepageUrl = "https://music.youtube.com/".toHttpUrl()
        val homepageCookieHeader = cookieHeaderFor(cookies, homepageUrl)
        if (homepageCookieHeader.isBlank()) return null

        val homepage = Request.Builder()
            .url(homepageUrl)
            .header("User-Agent", USER_AGENT)
            .header("Cookie", homepageCookieHeader)
            .get().build()
        val html = client.newCall(homepage).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.string().orEmpty()
        }
        val apiKey = Regex("""INNERTUBE_API_KEY["']?\s*:\s*["']([^"']+)""")
            .find(html)?.groupValues?.getOrNull(1) ?: return null
        val clientVersion = Regex("""INNERTUBE_CLIENT_VERSION["']?\s*:\s*["']([^"']+)""")
            .find(html)?.groupValues?.getOrNull(1) ?: "1.20261201.01.00"

        val origin = "https://music.youtube.com"
        val accountUrl = "$origin/youtubei/v1/account/account_menu?key=$apiKey"
        val accountHttpUrl = accountUrl.toHttpUrl()
        val accountCookieHeader = cookieHeaderFor(cookies, accountHttpUrl)
        val sapisid = sequenceOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")
            .mapNotNull { name ->
                cookies.filter { it.name == name }
                    .filter { cookieMatches(it, accountHttpUrl) }
                    .maxByOrNull { it.path.length }
                    ?.value
            }
            .firstOrNull()
        val authorization = sapisid?.let { value ->
            val timestamp = System.currentTimeMillis() / 1000L
            val input = "$timestamp $value $origin"
            val hash = MessageDigest.getInstance("SHA-1")
                .digest(input.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            "SAPISIDHASH ${timestamp}_$hash"
        }

        val requestBody = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB_REMIX")
                        .put("clientVersion", clientVersion)
                        .put("hl", "en")
                        .put("gl", "US")
                )
            ).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(accountUrl)
            .header("User-Agent", USER_AGENT)
            .header("Origin", origin)
            .header("Referer", "$origin/")
            .header("Cookie", accountCookieHeader)
            .header("X-Goog-Api-Key", apiKey)
            .header("X-Goog-AuthUser", "0")
            .header("X-Origin", origin)
            .header("Content-Type", "application/json")
            .apply { authorization?.let { header("Authorization", it) } }
            .post(requestBody)
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val json = JSONObject(response.body?.string().orEmpty())
            val header = json.optJSONArray("actions")?.optJSONObject(0)
                ?.optJSONObject("openPopupAction")?.optJSONObject("popup")
                ?.optJSONObject("multiPageMenuRenderer")?.optJSONObject("header")
                ?.optJSONObject("activeAccountHeaderRenderer") ?: return null
            fun runsText(value: JSONObject?): String? =
                value?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
                    ?.trim()?.takeIf(String::isNotBlank)
            val name = runsText(header.optJSONObject("accountName")) ?: return null
            val handle = runsText(header.optJSONObject("channelHandle"))
            val avatar = header.optJSONObject("accountPhoto")
                ?.optJSONArray("thumbnails")?.optJSONObject(0)?.optString("url")
                ?.takeIf { it.startsWith("https://") }
            YoutubeAccountProfile(name, handle, avatar)
        }
    }

    private fun cookieHeaderFor(
        cookies: List<NetscapeCookie>,
        url: okhttp3.HttpUrl
    ): String = cookies
        .filter { cookieMatches(it, url) }
        .sortedByDescending { it.path.length }
        .distinctBy { it.name }
        .joinToString("; ") { it.name + "=" + it.value }

    private fun cookieMatches(cookie: NetscapeCookie, url: okhttp3.HttpUrl): Boolean {
        val domain = cookie.domain.trimStart('.').lowercase()
        val host = url.host.lowercase()
        val domainMatches = if (cookie.includeSubdomains || cookie.domain.startsWith(".")) {
            host == domain || host.endsWith(".$domain")
        } else {
            host == domain
        }
        val requestPath = url.encodedPath.ifBlank { "/" }
        val cookiePath = cookie.path.ifBlank { "/" }
        val pathMatches = requestPath == cookiePath ||
            (requestPath.startsWith(cookiePath) &&
                (cookiePath.endsWith("/") || requestPath.getOrNull(cookiePath.length) == '/'))
        val notExpired = cookie.expiresEpochSeconds == 0L ||
            cookie.expiresEpochSeconds > System.currentTimeMillis() / 1000L
        return domainMatches && pathMatches && (!cookie.secure || url.isHttps) && notExpired
    }

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
