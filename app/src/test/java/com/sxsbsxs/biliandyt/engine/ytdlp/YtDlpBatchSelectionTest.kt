package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.domain.media.MediaMetadata
import org.junit.Assert.assertEquals
import org.junit.Test

class YtDlpBatchSelectionTest {
    private fun media(url: String, title: String) = MediaMetadata(
        id = title,
        webpageUrl = url,
        title = title,
        description = null,
        uploader = "Uploader",
        uploaderUrl = null,
        thumbnailUrl = null,
        durationSeconds = 60,
        liveStatus = null,
        extractor = "Test",
        formats = emptyList()
    )

    @Test
    fun selectedSuccessfulItemsKeepMetadataAndSkipFailedRows() {
        val first = YtDlpBatchProbeResult("https://example.com/one", media("https://example.com/one", "One"), null)
        val failed = YtDlpBatchProbeResult("https://example.com/two", null, "unavailable")
        val third = YtDlpBatchProbeResult("https://example.com/three", media("https://example.com/three", "Three"), null)

        val selected = YtDlpBatchSelection.successfulFor(
            listOf(first.sourceUrl, failed.sourceUrl, third.sourceUrl),
            listOf(first, failed, third)
        )

        assertEquals(listOf(first.sourceUrl, third.sourceUrl), selected.map { it.sourceUrl })
        assertEquals(listOf("One", "Three"), selected.mapNotNull { it.media?.title })
    }

    @Test
    fun unselectedAndDuplicateResultsAreIgnored() {
        val item = YtDlpBatchProbeResult("https://example.com/one", media("https://example.com/one", "One"), null)
        assertEquals(
            emptyList<YtDlpBatchProbeResult>(),
            YtDlpBatchSelection.successfulFor(emptyList(), listOf(item, item))
        )
    }
}
