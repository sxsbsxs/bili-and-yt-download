package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistEntry
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistInfo
import org.json.JSONObject
import java.net.URI

class YtDlpNotPlaylistException(message: String) : IllegalArgumentException(message)

object YtDlpPlaylistParser {
    const val MAX_ENTRIES = 500
    private val ENTRY_ID = Regex("[A-Za-z0-9._-]{1,160}")
    private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{6,64}")

    fun parse(info: JSONObject, fallbackUrl: String): YtDlpPlaylistInfo {
        val sourceEntries = info.optJSONArray("entries")
            ?: throw YtDlpNotPlaylistException("这个地址不是播放列表。")
        val reportedTotal = listOf(
            info.optInt("playlist_count", 0),
            info.optInt("n_entries", 0),
            info.optInt("playlist_size", 0),
            sourceEntries.length()
        ).maxOrNull()?.coerceAtLeast(sourceEntries.length()) ?: sourceEntries.length()
        require(sourceEntries.length() > 0) {
            "播放列表没有可访问的条目，或当前账号无法查看内容。"
        }

        val extractor = info.optString("extractor_key").takeIf(String::isNotBlank)
            ?: info.optString("extractor").takeIf(String::isNotBlank)
            ?: info.optString("ie_key").takeIf(String::isNotBlank)
            ?: "yt-dlp"
        val playlistTitle = info.optString("playlist_title").takeIf(String::isNotBlank)
            ?: info.optString("title").takeIf(String::isNotBlank)
            ?: "播放列表"

        val entries = buildList {
            for (index in 0 until minOf(sourceEntries.length(), MAX_ENTRIES)) {
                val item = sourceEntries.optJSONObject(index) ?: continue
                val itemExtractor = item.optString("extractor_key").ifBlank { extractor }
                val rawUrl = sequenceOf(
                    item.optString("webpage_url"),
                    item.optString("original_url"),
                    item.optString("url")
                ).firstOrNull { it.startsWith("http://", true) || it.startsWith("https://", true) }
                val webpageUrl = rawUrl?.takeIf(::isSafeHttpUrl)
                    ?: youtubeUrlFromId(item, itemExtractor)
                    ?: continue

                val rawId = item.optString("id").takeIf { ENTRY_ID.matches(it) }
                    ?: idFromUrl(webpageUrl)
                    ?: "item-\${webpageUrl.hashCode().toUInt().toString(16)}"
                val thumbnail = item.optString("thumbnail").takeIf(String::isNotBlank)
                    ?: item.optJSONArray("thumbnails")?.let { thumbs ->
                        thumbs.optJSONObject(thumbs.length() - 1)?.optString("url")
                            ?.takeIf(String::isNotBlank)
                    }
                add(
                    YtDlpPlaylistEntry(
                        id = "$itemExtractor:$rawId",
                        webpageUrl = webpageUrl,
                        title = item.optString("title").takeIf(String::isNotBlank)
                            ?: "视频 \${index + 1}",
                        thumbnailUrl = thumbnail,
                        durationSeconds = item.optDouble("duration", Double.NaN)
                            .takeIf { it.isFinite() && it >= 0 }?.toLong(),
                        uploader = sequenceOf(
                            item.optString("artist"),
                            item.optString("uploader"),
                            item.optString("channel"),
                            item.optString("creator")
                        ).firstOrNull(String::isNotBlank)
                    )
                )
            }
        }.distinctBy { it.webpageUrl }

        require(entries.isNotEmpty()) {
            "播放列表包含条目，但 yt-dlp 没有返回有效的视频地址。"
        }
        return YtDlpPlaylistInfo(
            id = info.optString("id").takeIf(String::isNotBlank),
            title = playlistTitle,
            uploader = sequenceOf(
                info.optString("uploader"),
                info.optString("channel"),
                info.optString("artist")
            ).firstOrNull(String::isNotBlank),
            totalEntries = maxOf(reportedTotal, entries.size),
            entries = entries,
            extractor = extractor,
            sourceUrl = fallbackUrl
        )
    }

    private fun isSafeHttpUrl(value: String): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) &&
            !uri.host.isNullOrBlank() && uri.userInfo == null
    }

    private fun youtubeUrlFromId(item: JSONObject, extractor: String): String? {
        if (!extractor.contains("youtube", true)) return null
        val id = item.optString("id").takeIf { YOUTUBE_ID.matches(it) }
            ?: item.optString("url").takeIf { YOUTUBE_ID.matches(it) }
            ?: return null
        return "https://www.youtube.com/watch?v=$id"
    }

    private fun idFromUrl(value: String): String? =
        runCatching {
            URI(value).path.orEmpty().trimEnd('/').substringAfterLast('/')
                .takeIf(String::isNotBlank)
        }.getOrNull()
}
