package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.domain.media.MediaKind
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class YtDlpFormatParserTest {
    @Test
    fun parsesVideoOnlyCombinedAndAudioOnlyFormats() {
        val info = JSONObject(
            """{
                "formats": [
                    {"format_id":"137","ext":"mp4","vcodec":"avc1.640028","acodec":"none","width":1920,"height":1080,"fps":60,"tbr":4200,"filesize":120000000,"protocol":"https"},
                    {"format_id":"22","ext":"mp4","vcodec":"avc1.42001e","acodec":"mp4a.40.2","width":1280,"height":720,"fps":30,"tbr":1800,"filesize_approx":50000000,"protocol":"https"},
                    {"format_id":"140","ext":"m4a","vcodec":"none","acodec":"mp4a.40.2","abr":128,"tbr":128,"asr":44100,"language":"en","protocol":"https"},
                    {"format_id":"story-1","ext":"jpg","format_note":"storyboard"},
                    {"format_id":"140","ext":"m4a","vcodec":"none","acodec":"mp4a.40.2","tbr":128}
                ]
            }"""
        )
        val formats = YtDlpFormatParser.parse(info)
        assertEquals(3, formats.size)
        assertEquals(MediaKind.VIDEO_ONLY, formats[0].kind)
        assertEquals(1080, formats[0].height)
        assertEquals("avc1.640028", formats[0].videoCodec)
        assertEquals(MediaKind.VIDEO_AUDIO, formats[1].kind)
        assertTrue(formats[1].fileSizeApprox)
        assertEquals(MediaKind.AUDIO_ONLY, formats[2].kind)
        assertEquals("en", formats[2].language)
        assertEquals(44100, formats[2].audioSampleRate)
    }

    @Test
    fun emptyFormatsReturnEmptyList() {
        assertTrue(YtDlpFormatParser.parse(JSONObject("""{"formats": []}""")).isEmpty())
    }
}
