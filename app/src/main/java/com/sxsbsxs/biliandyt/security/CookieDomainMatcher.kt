package com.sxsbsxs.biliandyt.security

import java.net.URI

/** Pure host/domain, path and transport matching for saved cookie profiles. */
object CookieDomainMatcher {
    fun cookiesForUrl(
        cookies: List<NetscapeCookie>,
        targetUrl: String,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
    ): List<NetscapeCookie> {
        val uri = runCatching {
            URI(if (targetUrl.contains("://")) targetUrl else "https://$targetUrl")
        }.getOrNull() ?: return emptyList()
        val host = uri.host?.lowercase()?.trimEnd('.')?.takeIf(String::isNotBlank)
            ?: return emptyList()
        val scheme = uri.scheme?.lowercase() ?: "https"
        val requestPath = (uri.rawPath ?: uri.path).orEmpty().ifBlank { "/" }
        return cookies.filter { cookie ->
            val domain = cookie.domain.trim().trimEnd('.').trimStart('.').lowercase()
            if (domain.isBlank()) return@filter false
            val domainMatch = if (cookie.includeSubdomains) {
                host == domain || host.endsWith(".$domain")
            } else {
                host == domain
            }
            val transportMatch = !cookie.secure || scheme == "https"
            val pathMatch = pathMatches(requestPath, cookie.path)
            val active = cookie.expiresEpochSeconds == 0L || cookie.expiresEpochSeconds > nowEpochSeconds
            domainMatch && transportMatch && pathMatch && active
        }
    }

    private fun pathMatches(requestPath: String, cookiePath: String): Boolean {
        if (cookiePath.isEmpty()) return true
        if (!cookiePath.startsWith('/')) return false
        if (requestPath == cookiePath) return true
        if (!requestPath.startsWith(cookiePath)) return false
        return cookiePath.endsWith('/') ||
            requestPath.getOrNull(cookiePath.length) == '/'
    }
}
