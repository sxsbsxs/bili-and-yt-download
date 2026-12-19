package com.sxsbsxs.biliandyt.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkInputParserTest {
    @Test fun extractsSeveralLinksFromOneMessageInOriginalOrder() {
        val input = """
            视频一：https://bili2233.cn/C3HfHU1
            这是另一条 https://youtu.be/dQw4w9WgXcQ。
            参考：https://example.com/watch?v=123
        """.trimIndent()
        assertEquals(
            listOf("https://bili2233.cn/C3HfHU1", "https://youtu.be/dQw4w9WgXcQ", "https://example.com/watch?v=123"),
            LinkInputParser.extractUrls(input)
        )
    }
    @Test fun splitsConcatenatedUrlsWithoutWhitespace() {
        assertEquals(
            listOf("https://b23.tv/AbCdEf", "https://youtu.be/dQw4w9WgXcQ"),
            LinkInputParser.extractUrls("https://b23.tv/AbCdEfhttps://youtu.be/dQw4w9WgXcQ")
        )
    }
    @Test fun ignoresSurroundingTextAndMarkdownPunctuation() {
        assertEquals(
            listOf("https://bili2233.cn/C3HfHU1"),
            LinkInputParser.extractUrls("【分享】点这里：https://bili2233.cn/C3HfHU1）。后面还有文字")
        )
    }
    @Test fun findsRawBvidAndAidInsideMixedText() {
        assertEquals(
            listOf("https://www.bilibili.com/video/BV1xx411c7mD", "https://www.bilibili.com/video/av170001"),
            LinkInputParser.extractUrls("BV1xx411c7mD 这个也要 av170001")
        )
    }
    @Test fun removesDuplicateUrlsAndBvidAliases() {
        val input = "https://www.bilibili.com/video/BV1xx411c7mD https://m.bilibili.com/video/BV1xx411c7mD BV1xx411c7mD"
        assertEquals(1, LinkInputParser.extractUrls(input).size)
    }
    @Test fun acceptsKnownBareDomainsWithoutProtocol() {
        assertEquals(
            listOf("https://www.bilibili.com/video/BV1xx411c7mD", "https://bili2233.cn/C3HfHU1"),
            LinkInputParser.extractUrls("www.bilibili.com/video/BV1xx411c7mD 另一个链接 bili2233.cn/C3HfHU1")
        )
    }
    @Test fun acceptsBareBilibiliSpaceCollectionUrl() {
        assertEquals(
            listOf("https://space.bilibili.com/123456/lists/789?type=season"),
            LinkInputParser.extractUrls("space.bilibili.com/123456/lists/789?type=season")
        )
    }

    @Test fun rejectsNonHttpSchemesAndMalformedTokens() {
        assertTrue(LinkInputParser.extractUrls("file:///sdcard/a.mp4 javascript:alert(1)").isEmpty())
    }
    @Test fun keepsDistinctBilibiliPagesButDoesNotDuplicateBareId() {
        val bvid = "BV1xx411c7mD"
        val input = "https://www.bilibili.com/video/$bvid?p=1 https://www.bilibili.com/video/$bvid?p=2 $bvid"
        assertEquals(
            listOf(
                "https://www.bilibili.com/video/$bvid?p=1",
                "https://www.bilibili.com/video/$bvid?p=2"
            ),
            LinkInputParser.extractUrls(input)
        )
    }

    @Test fun enforcesBatchLimit() {
        val input = (1..101).joinToString(" ") { "https://example.com/watch/$it" }
        assertTrue(runCatching { LinkInputParser.extractUrls(input) }.exceptionOrNull() is IllegalArgumentException)
    }
}
