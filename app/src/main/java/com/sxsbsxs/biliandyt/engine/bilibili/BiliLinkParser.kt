package com.sxsbsxs.biliandyt.engine.bilibili

import java.net.URI

/** Extracts official Bilibili share URLs from the full text copied by the mobile app. */
object BiliLinkParser {
    private val urlPattern = Regex("""https?://[^\\s<>"']+""", RegexOption.IGNORE_CASE)
    private val bvidPattern = Regex("""BV[0-9A-Za-z]{10}""")
    private val aidPattern = Regex("""(?i)\\bav(\\d+)\\b""")

    fun extractInputUrl(input: String): String {
        val raw = input.trim()
        val url = urlPattern.find(raw)?.value
            ?.trimEnd('，', '。', '！', '？', ',', '.', ';', ')', '）', '】', ']', '>')
        if (!url.isNullOrBlank()) return url
        bvidPattern.find(raw)?.value?.let { return "https://www.bilibili.com/video/" + it }
        aidPattern.find(raw)?.groupValues?.getOrNull(1)?.let {
            return "https://www.bilibili.com/video/av" + it
        }
        throw IllegalArgumentException("没有识别到视频链接。请粘贴完整分享文字、视频网址、BV号或av号")
    }

    fun isBilibiliUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "bilibili.com" || host.endsWith(".bilibili.com") ||
            host == "b23.tv" || host == "bili2233.cn" || host.endsWith(".bili2233.cn") ||
            host == "bili2233.ch" || host.endsWith(".bili2233.ch")
    }
}
