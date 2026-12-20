package com.sxsbsxs.biliandyt.security

import org.junit.Assert.assertEquals
import org.junit.Test

class YoutubeWebViewCookieExporterTest {
    @Test
    fun mapsCookiesToServiceDomains() {
        assertEquals("www.youtube.com", YoutubeWebViewCookieExporter.cookieDomainForHost("www.youtube.com"))
        assertEquals("m.youtube.com", YoutubeWebViewCookieExporter.cookieDomainForHost("m.youtube.com"))
        assertEquals("accounts.google.com", YoutubeWebViewCookieExporter.cookieDomainForHost("accounts.google.com"))
        assertEquals(".googlevideo.com", YoutubeWebViewCookieExporter.cookieDomainForHost("googlevideo.com"))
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
    fun acceptsOnlyHttpAndHttpsLoginUrls() {
        assertEquals("www.youtube.com", YoutubeWebViewCookieExporter.normalizeTargetUrl("https://www.youtube.com/").host)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeWebViewCookieExporter.normalizeTargetUrl("file:///data/data/private")
        }
    }
}
