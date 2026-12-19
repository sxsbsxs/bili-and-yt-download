package com.sxsbsxs.biliandyt.engine.ytdlp

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Builds a bounded YTDLnis-style ytsearch request from a plain text query. */
object YtDlpSearchQuery {
    fun normalize(query: String): String {
        val normalized = query.trim()
        require(normalized.length in 2..160) {
            "搜索词长度必须为 2 到 160 个字符。"
        }
        require(normalized.none { it.isISOControl() }) {
            "搜索词不能包含控制字符。"
        }
        return normalized
    }

    fun toYoutubeSearchTarget(query: String): String {
        val normalized = normalize(query)
        val escaped = normalized
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        return "ytsearch25:\"$escaped\""
    }

    fun toYoutubeResultsUrl(query: String): String {
        val normalized = normalize(query)
        val encoded = URLEncoder.encode(normalized, StandardCharsets.UTF_8.name())
        return "https://www.youtube.com/results?search_query=$encoded"
    }
}
