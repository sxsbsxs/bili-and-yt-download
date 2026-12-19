package com.sxsbsxs.biliandyt.engine.bilibili

import com.sxsbsxs.biliandyt.engine.LinkInputParser
import java.net.URI

/** Bilibili-specific URL normalization and host classification. */
object BiliLinkParser {
    private val bvidPattern = Regex("""(?i)BV[0-9A-Za-z]{10}""")
    private val aidPattern = Regex("""(?i)\bav(\d+)\b""")

    fun extractInputUrls(input: String): List<String> =
        LinkInputParser.extractUrls(input).filter(::isBilibiliUrl)

    fun extractInputUrl(input: String): String =
        extractInputUrls(input).firstOrNull()
            ?: bvidPattern.find(input)?.value?.let { "https://www.bilibili.com/video/$it" }
            ?: aidPattern.find(input)?.groupValues?.getOrNull(1)?.let {
                "https://www.bilibili.com/video/av$it"
            }
            ?: throw IllegalArgumentException("没有识别到B站视频链接。请粘贴分享文字、视频网址、BV号或av号")

    fun isBilibiliUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "bilibili.com" || host.endsWith(".bilibili.com") ||
            host == "b23.tv" || host.endsWith(".b23.tv") ||
            host == "bili2233.cn" || host.endsWith(".bili2233.cn") ||
            host == "bili2233.ch" || host.endsWith(".bili2233.ch")
    }
}
