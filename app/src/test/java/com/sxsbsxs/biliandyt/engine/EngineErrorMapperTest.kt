package com.sxsbsxs.biliandyt.engine

import com.sxsbsxs.biliandyt.engine.bilibili.BiliApiErrorKind
import com.sxsbsxs.biliandyt.engine.bilibili.BiliApiException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.SocketTimeoutException

class EngineErrorMapperTest {
    @Test fun mapsBilibiliAuthenticationErrors() {
        val error = EngineErrorMapper.map(BiliApiException(-101, BiliApiErrorKind.AUTH_REQUIRED, "账号未登录"))
        assertEquals(EngineErrorCode.AUTH_REQUIRED, error.code)
        assertEquals(true, error.userMessage.contains("重新登录"))
    }

    @Test fun mapsRateLimitAndNetworkFailures() {
        val rate = EngineErrorMapper.map(BiliApiException(-412, BiliApiErrorKind.RATE_LIMITED, "请求过于频繁"))
        assertEquals(EngineErrorCode.RATE_LIMITED, rate.code)
        assertEquals(EngineErrorCode.NETWORK, EngineErrorMapper.map(SocketTimeoutException()).code)
    }

    @Test fun mapsMuxAndStorageFailures() {
        assertEquals(
            EngineErrorCode.FFMPEG,
            EngineErrorMapper.map(IllegalStateException("FFmpeg音视频封装失败")).code
        )
        assertEquals(
            EngineErrorCode.STORAGE,
            EngineErrorMapper.map(java.io.IOException("No space left on device")).code
        )
    }
}
