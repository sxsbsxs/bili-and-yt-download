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

    @Test fun mapsYtDlpSiteAndFormatFailures() {
        assertEquals(
            EngineErrorCode.BOT_CHECK,
            EngineErrorMapper.map(IllegalStateException("Sign in to confirm you’re not a bot")).code
        )
        assertEquals(
            EngineErrorCode.GEO_BLOCKED,
            EngineErrorMapper.map(IllegalStateException("This video is not available in your country")).code
        )
        assertEquals(
            EngineErrorCode.FORMAT_UNAVAILABLE,
            EngineErrorMapper.map(IllegalStateException("Requested format is not available")).code
        )
        assertEquals(
            EngineErrorCode.YOUTUBE_PLAYER_URL,
            EngineErrorMapper.map(IllegalStateException("ERROR: [youtube] No player URL available; please report this issue")).code
        )
        assertEquals(
            EngineErrorCode.RATE_LIMITED,
            EngineErrorMapper.map(IllegalStateException("HTTP Error 429: Too Many Requests")).code
        )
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
