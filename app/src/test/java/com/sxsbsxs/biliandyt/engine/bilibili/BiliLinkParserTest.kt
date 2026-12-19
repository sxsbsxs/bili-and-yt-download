package com.sxsbsxs.biliandyt.engine.bilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BiliLinkParserTest {
    @Test
    fun extractsNewBili2233ShortLinkFromCopiedShareText() {
        val input = "〖视频标题〗哔哩哔哩 https://bili2233.cn/C3HfHU1"
        assertEquals("https://bili2233.cn/C3HfHU1", BiliLinkParser.extractInputUrl(input))
    }

    @Test
    fun keepsLegacyB23ShortLinkSupport() {
        assertEquals(
            "https://b23.tv/AbCdEf",
            BiliLinkParser.extractInputUrl("分享视频 https://b23.tv/AbCdEf。")
        )
    }

    @Test
    fun acceptsRawBvidAndAid() {
        assertEquals(
            "https://www.bilibili.com/video/BV1xx411c7mD",
            BiliLinkParser.extractInputUrl("BV1xx411c7mD")
        )
        assertEquals(
            "https://www.bilibili.com/video/av170001",
            BiliLinkParser.extractInputUrl("av170001")
        )
    }

    @Test
    fun recognizesNewAndLegacyBilibiliHosts() {
        assertTrue(BiliLinkParser.isBilibiliUrl("https://bili2233.cn/C3HfHU1"))
        assertTrue(BiliLinkParser.isBilibiliUrl("https://b23.tv/AbCdEf"))
        assertTrue(BiliLinkParser.isBilibiliUrl("https://www.bilibili.com/video/BV1xx411c7mD"))
    }
}
