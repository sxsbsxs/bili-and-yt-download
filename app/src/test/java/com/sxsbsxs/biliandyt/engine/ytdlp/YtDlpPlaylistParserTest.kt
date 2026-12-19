package com.sxsbsxs.biliandyt.engine.ytdlp

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class YtDlpPlaylistParserTest {
    @Test
    fun ignoresEntriesWithUnsafeIdsAndNonYoutubeUrls() {
        val info = JSONObject(
            """{
                "entries": [
                    {"id": "abcdefghijk", "title": "Valid video"},
                    {"id": "abc&list=attacker", "title": "Invalid ID", "webpage_url": "https://www.youtube.com/watch?v=abc"},
                    {"id": "lmnopqrstuv", "title": "Non-YouTube", "webpage_url": "https://example.com/watch"}
                ]
            }"""
        )
        val playlist = YtDlpPlaylistParser.parse(info)
        assertEquals(1, playlist.entries.size)
        assertEquals("abcdefghijk", playlist.entries.single().id)
    }

    @Test
    fun parsesFlatPlaylistEntriesAndBuildsVideoUrls() {
        val info = JSONObject(
            """{
                "id": "PLexample",
                "title": "Test playlist",
                "uploader": "Example channel",
                "entries": [
                    {"id": "abcdefghijk", "title": "First video", "duration": 120},
                    {"id": "lmnopqrstuv", "title": "Second video", "url": "lmnopqrstuv"}
                ]
            }"""
        )

        val playlist = YtDlpPlaylistParser.parse(info)

        assertEquals("PLexample", playlist.id)
        assertEquals("Test playlist", playlist.title)
        assertEquals("Example channel", playlist.uploader)
        assertEquals(2, playlist.totalEntries)
        assertEquals("https://www.youtube.com/watch?v=abcdefghijk", playlist.entries[0].webpageUrl)
        assertEquals(120L, playlist.entries[0].durationSeconds)
        assertTrue(playlist.entries.all { it.webpageUrl.startsWith("https://www.youtube.com/") })
    }
}
