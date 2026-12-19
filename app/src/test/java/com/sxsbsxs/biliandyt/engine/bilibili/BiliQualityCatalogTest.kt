package com.sxsbsxs.biliandyt.engine.bilibili
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliQualityCatalog
import org.junit.Assert.*;import org.junit.Test
class BiliQualityCatalogTest {
 @Test fun mapsStandardQn(){assertEquals("1080P",BiliQualityCatalog.fromQn(80)?.label);assertEquals("720P",BiliQualityCatalog.fromQn(64)?.label);assertEquals("360P",BiliQualityCatalog.fromQn(16)?.label)}
 @Test fun doesNotInventQuality(){assertEquals(64,BiliQualityCatalog.bestAvailable(listOf(16,32,64),80)?.qn)}
}