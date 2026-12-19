package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistEntry
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistInfo
import org.json.JSONObject
import java.net.URI

object YtDlpPlaylistParser {
    const val MAX_ENTRIES = 500

    fun parse(info: JSONObject): YtDlpPlaylistInfo {
        val sourceEntries = info.optJSONArray("entries")
            ?: throw IllegalStateException("这个链接没有返回 YouTube 播放列表。")
        val total = sourceEntries.length()
        require(total > 0) { "播放列表为空，或当前账号无法访问其中的内容。" }

        val entries = buildList {
            for (index in 0 until minOf(total, MAX_ENTRIES)) {
                val item = sourceEntries.optJSONObject(index) ?: continue
                val rawUrl = item.optString("webpage_url").takeIf(String::isNotBlank)
                    ?: item.optString("url").takeIf {
                        it.startsWith("https://") || it.startsWith("http://")
                    }
                val validUrl = rawUrl?.takeIf(::isYoutubeUrl)
                if (rawUrl != null && validUrl == null) continue
                val suppliedId = item.optString("id").takeIf { VIDEO_ID.matches(it) }
                    ?: item.optString("url").takeIf { VIDEO_ID.matches(it) }
                val id = suppliedId ?: validUrl?.let(::videoIdFromUrl) ?: continue
                val pageUrl = validUrl ?: "https://www.youtube.com/watch?v=$id"

                add(
                    YtDlpPlaylistEntry(
                        id = id,
                        webpageUrl = pageUrl,
                        title = item.optString("title").takeIf(String::isNotBlank)
                            ?: "YouTube 视频 ${index + 1}",
                        thumbnailUrl = item.optString("thumbnail").takeIf(String::isNotBlank),
                        durationSeconds = item.optDouble("duration", Double.NaN)
                            .takeIf { it.isFinite() && it >= 0 }?.toLong(),
                        uploader = item.optString("uploader").takeIf(String::isNotBlank)
                            ?: item.optString("channel").takeIf(String::isNotBlank)
                    )
                )
            }
        }.distinctBy { it.id }

        require(entries.isNotEmpty()) { "播放列表返回了条目，但没有可识别的视频地址。" }
        return YtDlpPlaylistInfo(
            id = info.optString("id").takeIf(String::isNotBlank),
            title = info.optString("title").takeIf(String::isNotBlank) ?: "YouTube 播放列表",
            uploader = info.optString("uploader").takeIf(String::isNotBlank)
                ?: info.optString("channel").takeIf(String::isNotBlank),
            totalEntries = total,
            entries = entries
        )
    }

    private val VIDEO_ID = Regex("[A-Za-z0-9_-]{6,64}")

    private fun isYoutubeUrl(value: String): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        val host = uri.host.orEmpty().lowercase()
        return (scheme == "http" || scheme == "https") &&
            (host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com"))
    }

    private fun videoIdFromUrl(value: String): String? {
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        val queryId = uri.rawQuery.orEmpty().split("&")
            .firstOrNull { it.substringBefore("=") == "v" }
            ?.substringAfter("=", "")
            ?.takeIf { VIDEO_ID.matches(it) }
        if (queryId != null) return queryId
        return uri.path.orEmpty().substringAfterLast('/')
            .takeIf { VIDEO_ID.matches(it) }
    }
}
