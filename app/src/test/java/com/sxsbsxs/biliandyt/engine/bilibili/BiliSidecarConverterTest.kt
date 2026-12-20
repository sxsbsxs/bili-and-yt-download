package com.sxsbsxs.biliandyt.engine.bilibili

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BiliSidecarConverterTest {
    @Test
    fun convertsDanmakuXmlToAssDialogueEvents() {
        val ass = BiliSidecarConverter.danmakuXmlToAss(
            """<?xml version="1.0"?><i><d p="1.5,1,25,16777215,0,0,0,0">弹幕测试</d></i>"""
        )
        assertTrue(ass.contains("PlayResX: 1920"))
        assertTrue(ass.contains("Dialogue: 0,0:00:01.50,0:00:09.50"))
        assertTrue(ass.contains("\\move(1980,40,-600,40)"))
        assertTrue(ass.contains("弹幕测试"))
    }

    @Test
    fun convertsSubtitleJsonToSrt() {
        val srt = BiliSidecarConverter.subtitleJsonToSrt(
            """{"body":[{"from":1.25,"to":2.75,"content":"第一行"},{"from":3.0,"to":4.0,"content":"第二行"}]}"""
        )
        assertTrue(srt.contains("00:00:01,250 --> 00:00:02,750"))
        assertTrue(srt.contains("第一行"))
        assertTrue(srt.contains("第二行"))
    }

    @Test
    fun convertsSubtitleJsonToAss() {
        val ass = BiliSidecarConverter.subtitleJsonToAss(
            """{"body":[{"from":0.5,"to":1.5,"content":"字幕 {测试}"}]}"""
        )
        assertTrue(ass.contains("Dialogue: 0,0:00:00.50,0:00:01.50"))
        assertTrue(ass.contains("字幕 \\{测试\\}"))
    }
}
