package com.sxsbsxs.biliandyt.engine.ytdlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class YtDlpSearchQueryTest {
    @Test
    fun buildsYtdlnisStyleYoutubeSearchTarget() {
        assertEquals(
            "ytsearch25:\"lofi music\"",
            YtDlpSearchQuery.toYoutubeSearchTarget("  lofi music  ")
        )
    }

    @Test
    fun escapesQuotesAndBackslashes() {
        assertEquals(
            "ytsearch25:\"artist \\\"live\\\"\"",
            YtDlpSearchQuery.toYoutubeSearchTarget("artist \"live\"")
        )
    }

    @Test
    fun rejectsEmptyOversizedAndControlCharacterQueries() {
        assertThrows(IllegalArgumentException::class.java) {
            YtDlpSearchQuery.normalize(" ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            YtDlpSearchQuery.normalize("a".repeat(161))
        }
        assertThrows(IllegalArgumentException::class.java) {
            YtDlpSearchQuery.normalize("bad\nquery")
        }
    }

    @Test
    fun buildsEncodedSearchPageUrl() {
        assertEquals(
            "https://www.youtube.com/results?search_query=lofi+%26+chill",
            YtDlpSearchQuery.toYoutubeResultsUrl("lofi & chill")
        )
    }
}
