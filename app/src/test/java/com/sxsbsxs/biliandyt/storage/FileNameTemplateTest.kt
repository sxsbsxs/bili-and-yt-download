package com.sxsbsxs.biliandyt.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNameTemplateTest {
    @Test
    fun sanitizesTokens() {
        assertEquals(
            "UP - title_ - 1080P.mp4",
            FileNameTemplate.render(
                "{uploader} - {title} - {quality}",
                FileNameContext("title/", "UP", quality = "1080P"),
                "mp4"
            )
        )
    }

    @Test
    fun supportsLegacyChineseTokens() {
        assertEquals(
            "视频标题 - P2 - 1080P - 12345.mkv",
            FileNameTemplate.render(
                "{视频标题} - {分P标题} - {质量} - {视频ID}",
                FileNameContext("视频标题", part = "P2", quality = "1080P", id = "12345"),
                "mkv"
            )
        )
    }

    @Test
    fun supportsChineseUploaderAndDateAliases() {
        assertEquals(
            "UP主-2026-12-20.webm",
            FileNameTemplate.render(
                "{UP主}-{日期}",
                FileNameContext("x", uploader = "UP主", date = "2026-12-20"),
                "webm"
            )
        )
    }

    @Test
    fun convertsSharedTokensToYtDlpSyntax() {
        assertEquals(
            "%(uploader).80B - %(title).150B - %(height)sp - %(id)s",
            FileNameTemplate.toYtDlpTemplate("{uploader} - {title} - {quality} - {id}")
        )
    }

    @Test
    fun keepsNativeYtDlpTemplateExpressions() {
        assertEquals("%(title).150B-%(id)s", FileNameTemplate.toYtDlpTemplate("%(title).150B-{id}"))
    }

    @Test
    fun blankNameFallback() {
        assertEquals("video.mp4", FileNameTemplate.render("{uploader}", FileNameContext("x"), "mp4"))
    }

    @Test
    fun sanitizesInvalidExtension() {
        assertEquals("title.mp4", FileNameTemplate.render("{title}", FileNameContext("title"), "../"))
    }
}
