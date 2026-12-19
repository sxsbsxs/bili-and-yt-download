package com.sxsbsxs.biliandyt.engine.bilibili

import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliQualityCatalog
import org.junit.Assert.*
import org.junit.Test

class BiliQualityCatalogTest {
    @Test
    fun mapsStandardQn() {
        assertEquals("1080P", BiliQualityCatalog.fromQn(80)?.label)
        assertEquals("720P", BiliQualityCatalog.fromQn(64)?.label)
        assertEquals("360P", BiliQualityCatalog.fromQn(16)?.label)
    }

    @Test
    fun mapsDisplayLabelsBackToSourceQn() {
        assertEquals(127, BiliQualityCatalog.fromSelection("8K")?.qn)
        assertEquals(126, BiliQualityCatalog.fromSelection("杜比视界")?.qn)
        assertEquals(116, BiliQualityCatalog.fromSelection("1080P 60帧")?.qn)
        assertEquals(74, BiliQualityCatalog.fromSelection("720P 60帧")?.qn)
        assertEquals(120, BiliQualityCatalog.fromSelection("2160P")?.qn)
        assertEquals(80, BiliQualityCatalog.fromSelection("1080P")?.qn)
    }

    @Test
    fun doesNotInventQuality() {
        assertEquals(64, BiliQualityCatalog.bestAvailable(listOf(16, 32, 64), 80)?.qn)
        assertNull(BiliQualityCatalog.fromSelection("12K"))
    }
}
