package com.sxsbsxs.biliandyt.engine.bilibili

import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliCollectionEntry
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliCollectionPage
import org.json.JSONObject

object BiliCollectionParser {
    fun parseArchives(root: JSONObject, page: Int, pageSize: Int): BiliCollectionPage {
        require(page >= 1 && pageSize > 0)
        val data = root.optJSONObject("data") ?: root
        val list = data.optJSONArray("archives") ?: data.optJSONArray("list") ?: data.optJSONArray("medias")
        val entries = buildList {
            if (list != null) {
                for (index in 0 until list.length()) {
                    val item = list.optJSONObject(index) ?: continue
                    val archive = item.optJSONObject("archive") ?: item
                    val aid = archive.optLong("aid", archive.optLong("id", 0L))
                    if (aid <= 0L) continue
                    add(BiliCollectionEntry(
                        aid = aid,
                        bvid = archive.optString("bvid").takeIf(String::isNotBlank),
                        title = archive.optString("title").ifBlank { "B站视频 $aid" },
                        cover = archive.optString("pic").ifBlank { archive.optString("cover") }.takeIf(String::isNotBlank),
                        durationSeconds = durationSeconds(archive),
                        pageCount = archive.optInt("videos", 1).coerceAtLeast(1)
                    ))
                }
            }
        }
        val pageObject = data.optJSONObject("page")
        val info = data.optJSONObject("info")
        val total = pageObject?.optInt("total", -1)?.takeIf { it >= 0 }
            ?: pageObject?.optInt("count", -1)?.takeIf { it >= 0 }
            ?: info?.optInt("media_count", -1)?.takeIf { it >= 0 }
            ?: data.optInt("total", -1).takeIf { it >= 0 }
            ?: data.optInt("media_count", -1).takeIf { it >= 0 }
        val hasMore = data.optBoolean("has_more", false) ||
            (total != null && page * pageSize < total) ||
            (total == null && entries.size >= pageSize)
        return BiliCollectionPage(entries, page, pageSize, total, hasMore)
    }

    private fun durationSeconds(item: JSONObject): Long {
        val seconds = item.optLong("duration", 0L).coerceAtLeast(0L)
        if (seconds > 0L) return seconds
        val parts = item.optString("duration").split(':').mapNotNull(String::toLongOrNull)
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0L
        }
    }
}
