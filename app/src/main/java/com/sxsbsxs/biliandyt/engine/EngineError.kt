package com.sxsbsxs.biliandyt.engine

import com.sxsbsxs.biliandyt.engine.bilibili.BiliApiErrorKind
import com.sxsbsxs.biliandyt.engine.bilibili.BiliApiException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class EngineErrorCode {
    AUTH_REQUIRED, COOKIE_EXPIRED, BOT_CHECK, GEO_BLOCKED, DRM_UNSUPPORTED,
    FORMAT_UNAVAILABLE, YOUTUBE_PLAYER_URL, RATE_LIMITED, NETWORK, FFMPEG, STORAGE,
    PARSE_FAILED, ENGINE_UNAVAILABLE, UNKNOWN
}

data class EngineError(
    val code: EngineErrorCode,
    val userMessage: String,
    val diagnosticMessage: String
)

object EngineErrorMapper {
    fun map(failure: Throwable): EngineError {
        val code = when (failure) {
            is BiliApiException -> when (failure.kind) {
                BiliApiErrorKind.AUTH_REQUIRED -> EngineErrorCode.AUTH_REQUIRED
                BiliApiErrorKind.ACCESS_DENIED -> EngineErrorCode.FORMAT_UNAVAILABLE
                BiliApiErrorKind.NOT_FOUND, BiliApiErrorKind.API_ERROR -> EngineErrorCode.PARSE_FAILED
                BiliApiErrorKind.RATE_LIMITED -> EngineErrorCode.RATE_LIMITED
            }
            is SocketTimeoutException, is UnknownHostException, is ConnectException -> EngineErrorCode.NETWORK
            is IOException -> {
                val message = failure.message.orEmpty().lowercase()
                if (message.contains("no space") || message.contains("storage") ||
                    message.contains("disk full") || message.contains("存储")
                ) EngineErrorCode.STORAGE else EngineErrorCode.NETWORK
            }
            else -> classifyMessage(failure.message.orEmpty())
        }
        return EngineError(code, userMessage(code), failure.message.orEmpty().take(500))
    }

    private fun classifyMessage(message: String): EngineErrorCode {
        val value = message.lowercase()
        return when {
            "sign in to confirm" in value || "captcha" in value || "bot check" in value ->
                EngineErrorCode.BOT_CHECK
            "not available in your country" in value || "geo restriction" in value ||
                "地区限制" in value -> EngineErrorCode.GEO_BLOCKED
            "private video" in value || "members-only" in value || "member-only" in value ->
                EngineErrorCode.AUTH_REQUIRED
            "no player url available" in value || "no player response" in value ->
                EngineErrorCode.YOUTUBE_PLAYER_URL
            "requested format is not available" in value || "format is not available" in value ->
                EngineErrorCode.FORMAT_UNAVAILABLE
            "too many requests" in value || "http error 429" in value ||
                "rate limit" in value || "频繁" in value -> EngineErrorCode.RATE_LIMITED
            "ffmpeg" in value || "mux" in value || "封装" in value || "合并" in value -> EngineErrorCode.FFMPEG
            "drm" in value -> EngineErrorCode.DRM_UNSUPPORTED
            "geo" in value || "地区限制" in value -> EngineErrorCode.GEO_BLOCKED
            "cookie" in value && ("expired" in value || "过期" in value) -> EngineErrorCode.COOKIE_EXPIRED
            "login" in value || "未登录" in value || "登录态" in value -> EngineErrorCode.AUTH_REQUIRED
            "412" in value || "rate limit" in value || "频繁" in value -> EngineErrorCode.RATE_LIMITED
            "format" in value || "画质" in value || "轨道" in value -> EngineErrorCode.FORMAT_UNAVAILABLE
            "unsupported url" in value || "no suitable extractor" in value ||
                "解析" in value || "cid" in value || "bvid" in value || "av号" in value ->
                EngineErrorCode.PARSE_FAILED
            "engine_unavailable" in value -> EngineErrorCode.ENGINE_UNAVAILABLE
            else -> EngineErrorCode.UNKNOWN
        }
    }

    private fun userMessage(code: EngineErrorCode): String = when (code) {
        EngineErrorCode.AUTH_REQUIRED -> "需要登录或登录状态已失效。请在对应站点重新登录后重试。"
        EngineErrorCode.COOKIE_EXPIRED -> "登录凭证已过期。请重新登录或更新 Cookie。"
        EngineErrorCode.BOT_CHECK -> "站点要求人工验证，当前无法继续解析。"
        EngineErrorCode.GEO_BLOCKED -> "该内容存在地区限制，当前网络环境无法访问。"
        EngineErrorCode.DRM_UNSUPPORTED -> "该媒体受 DRM 保护，本应用不提供绕过或解密。"
        EngineErrorCode.FORMAT_UNAVAILABLE -> "当前账号或视频没有提供所选格式/画质，请重新选择可用格式。"
        EngineErrorCode.YOUTUBE_PLAYER_URL -> "YouTube 播放器接口没有返回媒体地址。请先检查 YouTube 登录 Cookie 与网络；如果问题持续，进入「设置 → 更新与组件」检查并安装 yt-dlp 更新，再重新解析。可在失败详情中查看原始诊断信息。"
        EngineErrorCode.RATE_LIMITED -> "请求过于频繁或暂时受到限制，请稍后重试。"
        EngineErrorCode.NETWORK -> "网络连接失败或超时，请检查网络后重试。"
        EngineErrorCode.FFMPEG -> "音视频封装失败，请检查媒体流完整性和设备兼容性。"
        EngineErrorCode.STORAGE -> "存储空间不足或没有写入权限，请检查保存位置。"
        EngineErrorCode.PARSE_FAILED -> "视频信息解析失败，链接可能失效或站点接口发生变化。"
        EngineErrorCode.ENGINE_UNAVAILABLE -> "当前下载引擎未能启动，请检查应用安装包或更新版本。"
        EngineErrorCode.UNKNOWN -> "下载失败，保留了诊断信息；请检查链接和网络后重试。"
    }
}
