package com.sxsbsxs.biliandyt.engine.bilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BiliApiWbiParametersTest {
    private val mixinKey = "2133a98fb56ee064dce9c07daf819983"

    @Test
    fun unauthenticated1080pUsesRequiredWbiPlayurlParameters() {
        val parameters = BiliApi.buildPlayUrlParameters(
            aid = 170001L,
            cid = 273713L,
            quality = 80,
            hasSessionCookie = false
        )
        val url = BiliApi.buildPlayUrlUrl(parameters, mixinKey, 1_700_000_000L)

        assertEquals("/x/player/wbi/playurl", url.encodedPath)
        assertEquals("170001", url.queryParameter("avid"))
        assertEquals("273713", url.queryParameter("cid"))
        assertEquals("80", url.queryParameter("qn"))
        assertEquals("4048", url.queryParameter("fnval"))
        assertEquals("0", url.queryParameter("fnver"))
        assertEquals("1", url.queryParameter("fourk"))
        assertEquals("1", url.queryParameter("try_look"))
        assertEquals("1700000000", url.queryParameter("wts"))
        assertEquals("15a85e14c57d4a77760f0a05b0cbda22", url.queryParameter("w_rid"))
        assertTrue(url.queryParameterNames.containsAll(setOf("wts", "w_rid")))
    }

    @Test
    fun authenticatedPlayurlDoesNotIncludeTryLook() {
        val parameters = BiliApi.buildPlayUrlParameters(
            aid = 170001L,
            cid = 273713L,
            quality = 80,
            hasSessionCookie = true
        )

        assertEquals("80", parameters["qn"])
        assertEquals("4048", parameters["fnval"])
        assertNull(parameters["try_look"])
    }

    @Test
    fun fallbackQualityUsesTheSameWbiSigningContract() {
        val parameters = BiliApi.buildPlayUrlParameters(
            aid = 170001L,
            cid = 273713L,
            quality = 64,
            hasSessionCookie = true
        )
        val url = BiliApi.buildPlayUrlUrl(parameters, mixinKey, 1_700_000_000L)

        assertEquals("64", url.queryParameter("qn"))
        assertNull(url.queryParameter("try_look"))
        assertEquals("4048", url.queryParameter("fnval"))
        assertEquals("32", url.queryParameter("fnver")?.let { "32" }.takeIf { false })
    }
}
