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
            "%(uploader).80B - %(title).150B - %(playlist_title).100B - %(playlist_index)02d - %(height)sp - %(id)s",
            FileNameTemplate.toYtDlpTemplate("{uploader} - {title} - {part} - {index} - {quality} - {id}")
        )
    }

    @Test
    fun convertsLegacyYtDlpTemplateToSharedTokens() {
        assertEquals(
            "{title}-{uploader}-{part}-{index}-{quality}-{date}-{id}",
            FileNameTemplate.fromYtDlpTemplate(
                "%(title).150B-%(uploader).80B-%(playlist_title).100B-%(playlist_index)02d-%(height)sp-%(upload_date)s-%(id)s"
            )
        )
    }

    @Test
    fun unifiesLegacyPerSiteDefaults() {
        assertEquals(
            "{title}",
            FileNameTemplate.unifiedUserTemplate(
                "视频-{视频标题}-{分P标题}",
                "%(title).150B"
            )
        )
    }

    @Test
    fun convertsVariableLengthLegacyYtDlpTokensAndIgnoresLegacyDefault() {
        assertEquals(
            "{title}-{uploader}",
            FileNameTemplate.fromYtDlpTemplate("%(title).140B-%(uploader).30B")
        )
        assertEquals(
            "{title}",
            FileNameTemplate.unifiedUserTemplate(
                "%(uploader).30B_%(title).120B",
                "%(title).140B"
            )
        )
    }

    @Test
    fun keepsNativeYtDlpTemplateExpressions() {
        assertEquals("%(title).150B-%(id)s", FileNameTemplate.toYtDlpTemplate("%(title).150B-{id}"))
    }

    @Test
    fun preservesLegacyBilibiliMixedTemplateWhenItWasCustomized() {
        assertEquals(
            "{title}-{part}-{quality}",
            FileNameTemplate.unifiedUserTemplate(
                "视频-{视频标题}-{分P标题}",
                "%(title).150B",
                "{title}-{part}-{quality}"
            )
        )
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
