package com.sxsbsxs.biliandyt.engine.bilibili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BiliWbiSignerTest {
    @Test
    fun reordersAndTruncatesImgAndSubKeys() {
        val imgKey = "1234567890abcdef1234567890abcdef"
        val subKey = "fedcba0987654321fedcba0987654321"

        assertEquals(
            "2133a98fb56ee064dce9c07daf819983",
            BiliWbiSigner.createMixinKey(imgKey, subKey)
        )
    }

    @Test
    fun signsSortedFilteredAndEncodedParametersDeterministically() {
        val signature = BiliWbiSigner.sign(
            parameters = mapOf(
                "aid" to "170001",
                "cid" to "273713",
                "fnval" to "4048",
                "fnver" to "0",
                "fourk" to "1",
                "foo" to "a b!'()*~",
                "qn" to "80"
            ),
            mixinKey = "2133a98fb56ee064dce9c07daf819983",
            timestampSeconds = 1_700_000_000L
        )

        assertEquals(
            "aid=170001&cid=273713&fnval=4048&fnver=0&foo=a+b~&fourk=1&qn=80&wts=1700000000",
            signature.canonicalQuery
        )
        assertEquals("00b6b7ddde45e3af4b9f2f054df610cd", signature.wRid)
        assertEquals("1700000000", signature.parameters["wts"])
        assertEquals(signature.wRid, signature.parameters["w_rid"])
        assertEquals("a b~", signature.parameters["foo"])
        assertTrue(signature.wRid.matches(Regex("[0-9a-f]{32}")))
    }
}
