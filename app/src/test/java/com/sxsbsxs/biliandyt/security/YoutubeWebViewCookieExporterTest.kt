package com.sxsbsxs.biliandyt.security

import org.junit.Assert.assertEquals
import org.junit.Test

class YoutubeWebViewCookieExporterTest {
    @Test
    fun mapsCookiesToServiceDomains() {
        assertEquals(".youtube.com", YoutubeWebViewCookieExporter.cookieDomainForHost("www.youtube.com"))
        assertEquals(".youtube.com", YoutubeWebViewCookieExporter.cookieDomainForHost("m.youtube.com"))
        assertEquals(".youtube.com", YoutubeWebViewCookieExporter.cookieDomainForHost("music.youtube.com"))
        assertEquals(".google.com", YoutubeWebViewCookieExporter.cookieDomainForHost("accounts.google.com"))
        assertEquals(".googlevideo.com", YoutubeWebViewCookieExporter.cookieDomainForHost("googlevideo.com"))
    }

    @Test
    fun preservesSameCookieNameOnDifferentPaths() {
        val rootCookie = NetscapeCookie(
            domain = ".youtube.com",
            includeSubdomains = true,
            path = "/",
            secure = true,
            expiresEpochSeconds = 0L,
            name = "PREF",
            value = "root"
        )
        val musicCookie = rootCookie.copy(path = "/music", value = "music")

        assertEquals(
            Triple(".youtube.com", "/", "PREF"),
            YoutubeWebViewCookieExporter.cookieIdentity(rootCookie)
        )
        org.junit.Assert.assertNotEquals(
            YoutubeWebViewCookieExporter.cookieIdentity(rootCookie),
            YoutubeWebViewCookieExporter.cookieIdentity(musicCookie)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnrelatedHosts() {
        YoutubeWebViewCookieExporter.cookieDomainForHost("example.com")
    }

    @Test
    fun convertsChromiumExpiryFromWindowsEpochMicroseconds() {
        // 2030-01-01T00:00:00Z expressed as Chromium base::Time microseconds.
        val chromiumTime = (1_893_456_000L + 11_644_473_600L) * 1_000_000L
        assertEquals(1_893_456_000L, YoutubeWebViewCookieExporter.chromiumExpiryToUnixSeconds(chromiumTime))
    }

    @Test
    fun derivesCookieScopeForGenericLoginSites() {
        assertEquals("nicovideo.jp", YoutubeWebViewCookieExporter.cookieScopeDomain("www.nicovideo.jp"))
        assertEquals("nicovideo.jp", YoutubeWebViewCookieExporter.cookieScopeDomain("secure.nicovideo.jp"))
        assertEquals("example.co.jp", YoutubeWebViewCookieExporter.cookieScopeDomain("www.example.co.jp"))
        assertEquals("example.com.br", YoutubeWebViewCookieExporter.cookieScopeDomain("www.example.com.br"))
        assertEquals("example.com", YoutubeWebViewCookieExporter.cookieScopeDomain("example.com"))
        org.junit.Assert.assertNotEquals("co.jp", YoutubeWebViewCookieExporter.cookieScopeDomain("www.example.co.jp"))
    }

    @Test
    fun identifiesOnlyGoogleServicesForStrictAuthenticationCheck() {
        org.junit.Assert.assertTrue(YoutubeWebViewCookieExporter.isYoutubeLoginTarget("m.youtube.com"))
        org.junit.Assert.assertTrue(YoutubeWebViewCookieExporter.isYoutubeLoginTarget("accounts.google.com"))
        org.junit.Assert.assertFalse(YoutubeWebViewCookieExporter.isYoutubeLoginTarget("www.nicovideo.jp"))
        org.junit.Assert.assertFalse(YoutubeWebViewCookieExporter.isYoutubeLoginTarget("notyoutube.com"))
    }

    @Test
    fun acceptsOnlyHttpAndHttpsLoginUrls() {
        assertEquals("www.youtube.com", YoutubeWebViewCookieExporter.normalizeTargetUrl("https://www.youtube.com/").host)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeWebViewCookieExporter.normalizeTargetUrl("file:///data/data/private")
        }
    }
}
