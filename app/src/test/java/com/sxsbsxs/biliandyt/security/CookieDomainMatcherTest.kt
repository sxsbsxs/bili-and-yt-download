package com.sxsbsxs.biliandyt.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieDomainMatcherTest {
    private val cookies = listOf(
        NetscapeCookie(".douyin.com", true, "/", true, 0L, "sessionid", "abc"),
        NetscapeCookie(".qq.com", true, "/", true, 2_000_000_000L, "skey", "xyz"),
        NetscapeCookie(".qq.com", true, "/", true, 10L, "expired", "old")
    )

    @Test
    fun matchesSubdomainsAndSkipsExpiredCookies() {
        val matched = CookieDomainMatcher.cookiesForUrl(
            cookies,
            "https://v.qq.com/x/page/abc.html",
            nowEpochSeconds = 1_000L
        )
        assertEquals(listOf("skey"), matched.map { it.name })
    }

    @Test
    fun doesNotLeakCookiesAcrossPlatforms() {
        assertTrue(CookieDomainMatcher.cookiesForUrl(cookies, "https://www.iqiyi.com/", 1_000L).isEmpty())
        val douyin = CookieDomainMatcher.cookiesForUrl(cookies, "https://www.douyin.com/video/1", 1_000L)
        assertEquals("sessionid", douyin.single().name)
    }
}
