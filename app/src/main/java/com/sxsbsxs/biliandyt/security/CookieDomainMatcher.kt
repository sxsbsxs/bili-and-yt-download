package com.sxsbsxs.biliandyt.security

import java.net.URI

/** Pure host/domain matching for applying saved cookie profiles to target URLs. */
object CookieDomainMatcher {
    fun cookiesForUrl(
        cookies: List<NetscapeCookie>,
        targetUrl: String,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
    ): List<NetscapeCookie> {
        val host = runCatching {
            URI(if (targetUrl.contains("://")) targetUrl else "https://$targetUrl").host
        }.getOrNull()?.lowercase()?.trimEnd('.') ?: return emptyList()
        return cookies.filter { cookie ->
            val domain = cookie.domain.trimStart('.').lowercase()
            val domainMatch = domain.isNotBlank() &&
                (host == domain || host.endsWith(".$domain") ||
                    (cookie.includeSubdomains && host.endsWith(domain)))
            val active = cookie.expiresEpochSeconds == 0L || cookie.expiresEpochSeconds > nowEpochSeconds
            domainMatch && active
        }
    }
}
