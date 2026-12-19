package com.sxsbsxs.biliandyt.engine.ytdlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpProgressParserTest {
    @Test
    fun parsesDownloadedAndTotalBytesSpeedAndEta() {
        val result = YtDlpProgressParser.parse(
            "[download] 50.0% of 12.00MiB at 1.50MiB/s ETA 00:08"
        )
        assertEquals(50f, result.percent!!, 0.001f)
        assertEquals(6L * 1024 * 1024, result.downloadedBytes)
        assertEquals(12L * 1024 * 1024, result.totalBytes)
        assertEquals(1536L * 1024, result.bytesPerSecond)
        assertEquals(8L, result.etaSeconds)
        assertFalse(result.merging)
    }

    @Test
    fun parsesApproximateSizesAndThreePartEta() {
        val result = YtDlpProgressParser.parse(
            "[download] 12.5% of ~2.00GB at ~3.0MB/s ETA 01:02:03"
        )
        assertEquals(12.5f, result.percent!!, 0.001f)
        assertEquals(250_000_000L, result.downloadedBytes)
        assertEquals(2_000_000_000L, result.totalBytes)
        assertEquals(3_000_000L, result.bytesPerSecond)
        assertEquals(3723L, result.etaSeconds)
    }

    @Test
    fun recognizesPostProcessingLines() {
        val result = YtDlpProgressParser.parse("[Merger] Merging formats into output.mp4")
        assertTrue(result.merging)
        assertNull(result.downloadedBytes)
        assertNull(result.totalBytes)
    }
}
