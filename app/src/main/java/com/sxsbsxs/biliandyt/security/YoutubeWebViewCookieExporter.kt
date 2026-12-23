package com.sxsbsxs.biliandyt.security

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.webkit.CookieManager
import java.io.File
import java.net.URI
import java.util.LinkedHashMap

/**
 * Exports the logged-in Chromium WebView cookie store in Netscape format.
 *
 * Like YTDLnis, this first reads Chromium's own Cookies database so host scope,
 * path, expiry, Secure and HttpOnly attributes survive. Some Android WebView
 * builds encrypt or relocate that database, so CookieManager is the fallback.
 */
object YoutubeWebViewCookieExporter {
    private const val WINDOWS_EPOCH_OFFSET_SECONDS = 11_644_473_600L
    private val cookieHosts = listOf(
        "www.youtube.com",
        "youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "accounts.google.com",
        "google.com",
        "www.google.com",
        "googlevideo.com"
    )

    fun export(manager: CookieManager = CookieManager.getInstance()): String {
        val cookies = linkedMapOf<Triple<String, String, String>, NetscapeCookie>()
        cookieHosts.forEach { host ->
            val domain = cookieDomainForHost(host)
            val header = manager.getCookie("https://$host/").orEmpty()
            parseCookieHeader(header, domain).forEach { cookie ->
                cookies[cookieIdentity(cookie)] = cookie
            }
        }
        requireAuthenticated(cookies.values)
        return NetscapeCookieCodec.serialize(cookies.values.toList())
    }

    fun export(
        context: Context,
        url: String = "https://www.youtube.com/",
        manager: CookieManager = CookieManager.getInstance(),
        dataDirectorySuffix: String? = null
    ): String {
        manager.flush()
        val target = normalizeTargetUrl(url)
        val cookies = LinkedHashMap<Triple<String, String, String>, NetscapeCookie>()

        runCatching { readChromiumCookieDatabase(context, target.host, dataDirectorySuffix) }
            .getOrDefault(emptyList())
            .forEach { cookie ->
                cookies[cookieIdentity(cookie)] = cookie
            }

        // CookieManager is a fallback when the WebView database is encrypted,
        // unavailable, or contains no readable values. Fill missing pairs too.
        cookieHosts.forEach { host ->
            val domain = cookieDomainForHost(host)
            val header = manager.getCookie("https://$host/").orEmpty()
            parseCookieHeader(header, domain).forEach { cookie ->
                cookies.putIfAbsent(cookieIdentity(cookie), cookie)
            }
        }

        val now = System.currentTimeMillis() / 1000L
        val active = cookies.values.filter {
            it.expiresEpochSeconds == 0L || it.expiresEpochSeconds > now
        }
        requireAuthenticated(active)
        return "# Generated from the logged-in Android WebView\n" +
            NetscapeCookieCodec.serialize(active)
    }

    internal fun normalizeTargetUrl(url: String): URI {
        val candidate = if (url.contains("://")) url else "https://$url"
        val uri = URI(candidate)
        require(uri.scheme.equals("https", true) || uri.scheme.equals("http", true)) {
            "登录地址必须使用 HTTP 或 HTTPS。"
        }
        require(!uri.host.isNullOrBlank() && uri.userInfo == null) {
            "登录地址格式无效。"
        }
        return uri
    }

    internal fun cookieDomainForHost(host: String): String = when (host.lowercase()) {
        "www.youtube.com", "youtube.com", "m.youtube.com", "music.youtube.com" -> ".youtube.com"
        "accounts.google.com", "google.com", "www.google.com" -> ".google.com"
        "googlevideo.com" -> ".googlevideo.com"
        else -> throw IllegalArgumentException("Unsupported YouTube cookie host")
    }

    internal fun cookieIdentity(cookie: NetscapeCookie): Triple<String, String, String> =
        Triple(cookie.domain, cookie.path, cookie.name)

    internal fun chromiumExpiryToUnixSeconds(value: Long): Long {
        if (value <= 0L) return 0L
        // Chromium base::Time stores microseconds since 1601-01-01 UTC.
        if (value > 10_000_000_000L) {
            return (value / 1_000_000L - WINDOWS_EPOCH_OFFSET_SECONDS).coerceAtLeast(0L)
        }
        return value
    }

    private fun readChromiumCookieDatabase(
        context: Context,
        targetHost: String,
        dataDirectorySuffix: String? = null
    ): List<NetscapeCookie> {
        val root = File(context.applicationInfo.dataDir)
        val databaseCandidates = if (dataDirectorySuffix.isNullOrBlank()) {
            sequenceOf(
                File(root, "app_webview/Default/Cookies"),
                File(root, "app_webview/Cookies"),
                File(root, "app_webview/Default/Network/Cookies")
            )
        } else {
            // Never fall back to the default WebView profile when exporting
            // private-session cookies: that would mix the user's normal account.
            val isolatedRoot = File(root, "app_webview_$dataDirectorySuffix")
            sequenceOf(
                File(isolatedRoot, "Default/Cookies"),
                File(isolatedRoot, "Cookies"),
                File(isolatedRoot, "Default/Network/Cookies")
            )
        }
        val databaseFile: File = databaseCandidates.firstOrNull { it.isFile }
            ?: (if (dataDirectorySuffix.isNullOrBlank()) runCatching {
                val normalWebViewRoot = File(root, "app_webview").canonicalPath + File.separator
                root.walkTopDown().maxDepth(7).firstOrNull {
                    it.isFile && it.name == "Cookies" &&
                        it.canonicalPath.startsWith(normalWebViewRoot)
                }
            }.getOrNull() else null)
            ?: return emptyList()

        val suffixes = linkedSetOf(
            "youtube.com",
            "google.com",
            "googlevideo.com",
            targetHost.lowercase()
        )
        val selection = suffixes.joinToString(" OR ") { "host_key LIKE ?" }
        val selectionArgs = suffixes.map { "%$it" }.toTypedArray()
        val result = mutableListOf<NetscapeCookie>()

        val database = SQLiteDatabase.openDatabase(
            databaseFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        try {
            database.query(
                "cookies",
                arrayOf("host_key", "expires_utc", "path", "name", "value", "is_secure", "is_httponly"),
                selection,
                selectionArgs,
                null,
                null,
                null
            ).use { cursor ->
                val hostIndex = cursor.getColumnIndexOrThrow("host_key")
                val expiryIndex = cursor.getColumnIndexOrThrow("expires_utc")
                val pathIndex = cursor.getColumnIndexOrThrow("path")
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                val valueIndex = cursor.getColumnIndexOrThrow("value")
                val secureIndex = cursor.getColumnIndexOrThrow("is_secure")
                val httpOnlyIndex = cursor.getColumnIndex("is_httponly")
                while (cursor.moveToNext()) {
                    val host = cursor.getString(hostIndex).orEmpty()
                    val name = cursor.getString(nameIndex).orEmpty()
                    val value = cursor.getString(valueIndex).orEmpty()
                    if (host.isBlank() || name.isBlank() || value.isBlank()) continue
                    if (!isRelevantCookieHost(host)) continue
                    val expiry = chromiumExpiryToUnixSeconds(cursor.getLong(expiryIndex))
                    if (expiry != 0L && expiry <= System.currentTimeMillis() / 1000L) continue
                    result += NetscapeCookie(
                        domain = host,
                        includeSubdomains = host.startsWith("."),
                        path = cursor.getString(pathIndex).orEmpty().ifBlank { "/" },
                        secure = cursor.getInt(secureIndex) != 0,
                        expiresEpochSeconds = expiry,
                        name = name,
                        value = value,
                        httpOnly = httpOnlyIndex >= 0 && cursor.getInt(httpOnlyIndex) != 0
                    )
                }
            }
        } finally {
            database.close()
        }
        return result.distinctBy { Triple(it.domain, it.path, it.name) }
    }

    private fun isRelevantCookieHost(host: String): Boolean {
        val normalized = host.removePrefix(".").lowercase()
        return normalized == "youtube.com" || normalized.endsWith(".youtube.com") ||
            normalized == "google.com" || normalized.endsWith(".google.com") ||
            normalized == "googlevideo.com" || normalized.endsWith(".googlevideo.com")
    }

    private fun parseCookieHeader(header: String, domain: String): List<NetscapeCookie> {
        // CookieManager exposes name/value only, not Max-Age/Expires. Do not
        // invent a one-year lifetime for session cookies; encode them as session
        // cookies and let the server decide whether the credential is still valid.
        val expiry = 0L
        return header.split(';').mapNotNull { pair ->
            val index = pair.indexOf('=')
            if (index <= 0) return@mapNotNull null
            val name = pair.substring(0, index).trim()
            val value = pair.substring(index + 1).trim()
            if (name.isBlank() || value.isBlank()) return@mapNotNull null
            NetscapeCookie(
                domain = domain,
                includeSubdomains = domain.startsWith("."),
                path = "/",
                secure = true,
                expiresEpochSeconds = expiry,
                name = name,
                value = value
            )
        }
    }

    private fun requireAuthenticated(cookies: Collection<NetscapeCookie>) {
        require(cookies.any { it.name in AUTH_COOKIE_NAMES && it.value.isNotBlank() }) {
            "没有读取到有效的 Google / YouTube 登录 Cookie。请在 WebView 中完成登录，并等待 YouTube 页面加载结束。"
        }
    }

    private val AUTH_COOKIE_NAMES = setOf(
        "SAPISID", "APISID", "SID", "HSID", "SSID", "LSID", "OSID",
        "__Secure-1PSID", "__Secure-3PSID", "__Secure-1PSIDTS",
        "__Secure-3PSIDTS", "LOGIN_INFO"
    )
}
