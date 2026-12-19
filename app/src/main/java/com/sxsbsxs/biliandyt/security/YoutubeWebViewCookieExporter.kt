package com.sxsbsxs.biliandyt.security

import android.webkit.CookieManager

object YoutubeWebViewCookieExporter {
    private val hosts = listOf(
        "www.youtube.com", "youtube.com", "m.youtube.com",
        "accounts.google.com", "google.com", "www.google.com", "googlevideo.com"
    )

    fun export(manager: CookieManager = CookieManager.getInstance()): String {
        val cookies = linkedMapOf<Pair<String, String>, NetscapeCookie>()
        hosts.forEach { host ->
            val header = manager.getCookie("https://$host/").orEmpty()
            header.split(';').forEach row@{ pair ->
                val index = pair.indexOf('=')
                if (index <= 0) return@row
                val name = pair.substring(0, index).trim()
                val value = pair.substring(index + 1).trim()
                if (name.isBlank() || value.isBlank()) return@row
                cookies[host to name] = NetscapeCookie(
                    domain = host, includeSubdomains = false, path = "/", secure = true,
                    expiresEpochSeconds = 0L, name = name, value = value
                )
            }
        }
        require(cookies.values.any { it.name in AUTH_COOKIE_NAMES }) {
            "没有读取到有效的 Google / YouTube 登录 Cookie。请确认已登录并等待页面完成加载。"
        }
        return NetscapeCookieCodec.serialize(cookies.values.toList())
    }

    private val AUTH_COOKIE_NAMES = setOf(
        "SAPISID", "APISID", "SID", "__Secure-1PSID", "__Secure-3PSID", "LOGIN_INFO"
    )
}
