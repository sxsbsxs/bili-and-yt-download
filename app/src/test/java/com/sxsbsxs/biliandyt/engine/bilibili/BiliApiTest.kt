package com.sxsbsxs.biliandyt.engine.bilibili

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BiliApiTest {
    @Test
    fun mapsAuthenticationAndPermissionErrors() {
        assertEquals(BiliApiErrorKind.AUTH_REQUIRED, BiliApi.classifyError(-101))
        assertEquals(BiliApiErrorKind.AUTH_REQUIRED, BiliApi.classifyError(-102))
        assertEquals(BiliApiErrorKind.API_ERROR, BiliApi.classifyError(-400))
        assertEquals(BiliApiErrorKind.ACCESS_DENIED, BiliApi.classifyError(-403))
        assertEquals(BiliApiErrorKind.NOT_FOUND, BiliApi.classifyError(-404))
        assertEquals(BiliApiErrorKind.RATE_LIMITED, BiliApi.classifyError(-412))
    }

    @Test
    fun parsesSuccessfulApiPayload() {
        val parsed = BiliApi.decodeApiResponse("""{"code":0,"data":{"aid":42}}""")
        assertEquals(42, parsed.getJSONObject("data").getInt("aid"))
    }

    @Test
    fun rejectsApiErrorsWithTypedFailure() {
        val failure = assertThrows(BiliApiException::class.java) {
            BiliApi.decodeApiResponse("""{"code":-101,"message":"账号未登录"}""")
        }
        assertEquals(BiliApiErrorKind.AUTH_REQUIRED, failure.kind)
        assertEquals(-101, failure.apiCode)
    }
}
