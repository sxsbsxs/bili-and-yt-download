package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.domain.media.FormatInfo
import com.sxsbsxs.biliandyt.domain.media.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpFormatChoicesTest {
    @Test
    fun combinesRealVideoOnlyFormatWithBestAvailableAudioFormat() {
        val formats = listOf(
            FormatInfo(
                id = "137", engine = "yt-dlp", extension = "mp4", container = "mp4",
                videoCodec = "avc1", audioCodec = null, width = 1920, height = 1080,
                fps = 30f, bitrate = 4000_000, fileSize = 100_000_000,
                qualityLabel = "1080p", kind = MediaKind.VIDEO_ONLY, protocol = "https"
            ),
            FormatInfo(
                id = "140", engine = "yt-dlp", extension = "m4a", container = "m4a",
                videoCodec = null, audioCodec = "mp4a", width = null, height = null,
                fps = null, bitrate = 128_000, fileSize = 10_000_000,
                qualityLabel = "audio", kind = MediaKind.AUDIO_ONLY, protocol = "https"
            ),
            FormatInfo(
                id = "22", engine = "yt-dlp", extension = "mp4", container = "mp4",
                videoCodec = "avc1", audioCodec = "mp4a", width = 1280, height = 720,
                fps = 30f, bitrate = 2000_000, fileSize = 80_000_000,
                qualityLabel = "720p", kind = MediaKind.VIDEO_AUDIO, protocol = "https"
            )
        )

        val choices = YtDlpFormatChoices.from(formats)

        assertTrue(choices.any { it.selector == "137+140" })
        assertTrue(choices.any { it.selector == "22" })
        assertTrue(choices.any { it.selector == "audio:140" })
    }

    @Test
    fun excludesDrmProtectedFormats() {
        val drm = FormatInfo(
            id = "99", engine = "yt-dlp", extension = "mp4", container = "mp4",
            videoCodec = "avc1", audioCodec = "mp4a", width = 1920, height = 1080,
            fps = 30f, bitrate = 1000_000, fileSize = null, qualityLabel = "1080p",
            kind = MediaKind.VIDEO_AUDIO, protocol = "https", drmProtected = true
        )

        assertEquals(emptyList<Any>(), YtDlpFormatChoices.from(listOf(drm)))
    }
}
