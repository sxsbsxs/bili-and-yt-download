package com.sxsbsxs.biliandyt.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadLogStoreTest {
    @Test
    fun sanitizeRedactsCookiesAndSignedUrls() {
        val line = "Cookie: SESSDATA=secret; path=/\nhttps://cdn.example/video?token=abc123"
        val sanitized = DownloadLogStore.sanitize(line)
        assertFalse(sanitized.contains("secret"))
        assertFalse(sanitized.contains("cdn.example"))
        assertTrue(sanitized.contains("[REDACTED]"))
        assertTrue(sanitized.contains("[URL]"))
    }

    @Test
    fun sanitizeCollapsesNewlinesAndTruncatesLongLines() {
        val sanitized = DownloadLogStore.sanitize("a\r\nb\n" + "x".repeat(600))
        assertFalse(sanitized.contains("\n"))
        assertEquals(400, sanitized.length)
    }
}
