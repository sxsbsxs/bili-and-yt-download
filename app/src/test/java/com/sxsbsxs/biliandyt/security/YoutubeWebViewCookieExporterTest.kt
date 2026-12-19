package com.sxsbsxs.biliandyt.security

import org.junit.Assert.assertEquals
import org.junit.Test

class YoutubeWebViewCookieExporterTest {
    @Test
    fun mapsCookiesToServiceDomains() {
        assertEquals(".youtube.com", YoutubeWebViewCookieExporter.cookieDomainForHost("www.youtube.com"))
        assertEquals(".youtube.com", YoutubeWebViewCookieExporter.cookieDomainForHost("m.youtube.com"))
        assertEquals(".google.com", YoutubeWebViewCookieExporter.cookieDomainForHost("accounts.google.com"))
        assertEquals(".googlevideo.com", YoutubeWebViewCookieExporter.cookieDomainForHost("googlevideo.com"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnrelatedHosts() {
        YoutubeWebViewCookieExporter.cookieDomainForHost("example.com")
    }
}
