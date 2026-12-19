package com.sxsbsxs.biliandyt.engine.bilibili
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliPage
import org.junit.Assert.*;import org.junit.Test
class BiliPageResolverTest {
 private val pages=listOf(BiliPage(1,11,"one",60,null,null),BiliPage(2,22,"two",90,null,null))
 @Test fun resolvesPage(){assertEquals(22L,BiliPageResolver.select(pages,2).cid)}
 @Test(expected=IllegalArgumentException::class) fun rejectsUnknownPage(){BiliPageResolver.select(pages,3)}
}