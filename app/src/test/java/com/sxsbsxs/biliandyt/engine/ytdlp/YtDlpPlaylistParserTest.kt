package com.sxsbsxs.biliandyt.engine.ytdlp

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class YtDlpPlaylistParserTest {
    @Test
    fun parsesGenericExtractorPlaylistEntries() {
        val info = JSONObject(
            """{
                "id": "album-01",
                "title": "Artist collection",
                "extractor_key": "SoundcloudSet",
                "playlist_count": 48,
                "entries": [
                    {"id": "track-01", "title": "Track 1", "webpage_url": "https://soundcloud.com/artist/track-01", "duration": 125},
                    {"id": "track-02", "title": "Track 2", "url": "https://soundcloud.com/artist/track-02"}
                ]
            }"""
        )
        val playlist = YtDlpPlaylistParser.parse(info, "https://soundcloud.com/artist/sets/album-01")
        assertEquals("SoundcloudSet", playlist.extractor)
        assertEquals(48, playlist.totalEntries)
        assertEquals("https://soundcloud.com/artist/track-01", playlist.entries.first().webpageUrl)
        assertEquals("track-02", playlist.entries.last().id.substringAfter(':'))
    }

    @Test
    fun parsesYoutubeFlatPlaylistAndBuildsVideoUrls() {
        val info = JSONObject(
            """{
                "id": "PLexample",
                "title": "Test playlist",
                "uploader": "Example channel",
                "extractor_key": "YoutubeTab",
                "entries": [
                    {"id": "abcdefghijk", "title": "First video", "duration": 120},
                    {"id": "lmnopqrstuv", "title": "Second video", "url": "lmnopqrstuv"}
                ]
            }"""
        )
        val playlist = YtDlpPlaylistParser.parse(info, "https://www.youtube.com/playlist?list=PLexample")
        assertEquals("PLexample", playlist.id)
        assertEquals("Test playlist", playlist.title)
        assertEquals("Example channel", playlist.uploader)
        assertEquals(2, playlist.totalEntries)
        assertEquals("https://www.youtube.com/watch?v=abcdefghijk", playlist.entries[0].webpageUrl)
        assertEquals(120L, playlist.entries[0].durationSeconds)
        assertTrue(playlist.entries.all { it.webpageUrl.startsWith("https://www.youtube.com/") })
    }

    @Test
    fun nonPlaylistResponsesHaveSpecificFallbackSignal() {
        assertThrows(YtDlpNotPlaylistException::class.java) {
            YtDlpPlaylistParser.parse(JSONObject("""{"id":"single-video"}"""), "https://example.com/video")
        }
    }
}
