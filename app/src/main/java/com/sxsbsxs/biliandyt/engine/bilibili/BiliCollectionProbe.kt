package com.sxsbsxs.biliandyt.engine.bilibili

import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliCollectionEntry
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliCollectionKind
import com.sxsbsxs.biliandyt.security.CookieVault
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.net.URI
import java.util.concurrent.TimeUnit

data class BiliCollectionInfo(
    val title: String, val uploader: String?, val kind: BiliCollectionKind,
    val totalEntries: Int, val entries: List<BiliCollectionEntry>
)

class BiliCollectionProbe(
    cookieVault: CookieVault,
    client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build()
) {
    private val api = BiliApi(client, cookieVault)

    suspend fun probe(sourceUrl: String): BiliCollectionInfo =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val uri = runCatching { URI(sourceUrl) }.getOrNull()
                ?: throw IllegalArgumentException("B站合集链接无效")
            val host = uri.host.orEmpty().lowercase()
            require(host == "space.bilibili.com" || host.endsWith(".bilibili.com")) {
                "B站合集请使用UP主空间合集、系列或收藏夹链接。"
            }
            val parts = uri.path.orEmpty().split('/').filter(String::isNotBlank)
            val query = uri.rawQuery.orEmpty().split("&").filter(String::isNotBlank)
                .associate { it.substringBefore("=") to it.substringAfter("=", "") }
            val mid = parts.firstOrNull()?.toLongOrNull() ?: query["mid"]?.toLongOrNull()
            val pathListId = Regex("/lists/(\\d+)").find(uri.path.orEmpty())?.groupValues?.get(1)?.toLongOrNull()
            val sid = query["sid"]?.toLongOrNull() ?: query["season_id"]?.toLongOrNull()
                ?: query["series_id"]?.toLongOrNull() ?: pathListId
            val pathMlid = Regex("/mlid/(\\d+)", RegexOption.IGNORE_CASE)
                .find(uri.path.orEmpty())?.groupValues?.get(1)?.toLongOrNull()
                ?: Regex("/ml(\\d+)(?:/|$)", RegexOption.IGNORE_CASE)
                    .find(uri.path.orEmpty())?.groupValues?.get(1)?.toLongOrNull()
            val mlid = query["media_id"]?.toLongOrNull()
                ?: query["fid"]?.toLongOrNull()
                ?: pathMlid

            when {
                mlid != null -> probeFavorite(mlid)
                mid != null && sid != null && (uri.path.orEmpty().contains("seriesdetail") ||
                    query["type"] == "series" || query.containsKey("series_id")) -> probeSeries(mid, sid)
                mid != null && sid != null -> probeSeason(mid, sid)
                else -> throw IllegalArgumentException(
                    "暂不支持此B站列表地址。请粘贴UP主空间中的合集/系列链接，或收藏夹详情链接。"
                )
            }
        }

    private fun probeSeason(mid: Long, seasonId: Long): BiliCollectionInfo {
        val entries = mutableListOf<BiliCollectionEntry>()
        var total: Int? = null
        var title = "B站视频合集 $seasonId"
        var pageNumber = 1
        while (pageNumber <= MAX_COLLECTION_PAGES && entries.size < MAX_COLLECTION_ENTRIES) {
            val root = api.requestJson(
                endpoint("x/polymer/web-space/seasons_archives_list")
                    .addQueryParameter("mid", mid.toString())
                    .addQueryParameter("season_id", seasonId.toString())
                    .addQueryParameter("sort_reverse", "false")
                    .addQueryParameter("page_num", pageNumber.toString())
                    .addQueryParameter("page_size", "100")
                    .build()
            )
            val data = root.optJSONObject("data")
            val meta = data?.optJSONObject("meta")
            title = meta?.optString("name")?.takeIf(String::isNotBlank) ?: title
            val parsed = BiliCollectionParser.parseArchives(root, pageNumber, 100)
            total = parsed.total ?: total
            entries += parsed.entries
            if (parsed.entries.isEmpty() || !parsed.hasMore) break
            pageNumber++
        }
        require(entries.isNotEmpty()) { "B站合集为空，或当前账号没有权限访问。" }
        return BiliCollectionInfo(
            title = title,
            uploader = "UP主 $mid",
            kind = BiliCollectionKind.SEASON,
            totalEntries = total ?: entries.size,
            entries = entries.distinctBy { it.aid }.take(MAX_COLLECTION_ENTRIES)
        )
    }

    private fun probeSeries(mid: Long, seriesId: Long): BiliCollectionInfo {
        val entries = mutableListOf<BiliCollectionEntry>()
        var total: Int? = null
        var title = "B站视频系列 $seriesId"
        var pageNumber = 1
        while (pageNumber <= MAX_COLLECTION_PAGES && entries.size < MAX_COLLECTION_ENTRIES) {
            val root = api.requestJson(
                endpoint("x/series/archives")
                    .addQueryParameter("mid", mid.toString())
                    .addQueryParameter("series_id", seriesId.toString())
                    .addQueryParameter("only_normal", "true")
                    .addQueryParameter("sort", "desc")
                    .addQueryParameter("pn", pageNumber.toString())
                    .addQueryParameter("ps", "100")
                    .build()
            )
            val data = root.optJSONObject("data")
            val meta = data?.optJSONObject("meta")
            title = meta?.optString("name")?.takeIf(String::isNotBlank) ?: title
            val parsed = BiliCollectionParser.parseArchives(root, pageNumber, 100)
            total = parsed.total ?: total
            entries += parsed.entries
            if (parsed.entries.isEmpty() || !parsed.hasMore) break
            pageNumber++
        }
        require(entries.isNotEmpty()) { "B站视频系列为空，或当前账号没有权限访问。" }
        return BiliCollectionInfo(
            title = title,
            uploader = "UP主 $mid",
            kind = BiliCollectionKind.SERIES,
            totalEntries = total ?: entries.size,
            entries = entries.distinctBy { it.aid }.take(MAX_COLLECTION_ENTRIES)
        )
    }

    private fun probeFavorite(mediaId: Long): BiliCollectionInfo {
        val all = mutableListOf<BiliCollectionEntry>()
        var total = 0
        var title = "B站收藏夹 $mediaId"
        var uploader: String? = null
        var pageNumber = 1
        while (pageNumber <= 25 && all.size < MAX_FAVORITE_ENTRIES) {
            val root = api.requestJson(endpoint("x/v3/fav/resource/list")
                .addQueryParameter("media_id", mediaId.toString()).addQueryParameter("pn", pageNumber.toString())
                .addQueryParameter("ps", "20").addQueryParameter("platform", "web").build())
            val data = root.optJSONObject("data") ?: error("B站收藏夹响应缺少data字段")
            val info = data.optJSONObject("info")
            title = info?.optString("title")?.takeIf(String::isNotBlank) ?: title
            uploader = info?.optJSONObject("upper")?.optString("name")
                ?: info?.optString("upper")?.takeIf(String::isNotBlank)
            total = info?.optInt("media_count", total) ?: total
            val parsed = BiliCollectionParser.parseArchives(root, pageNumber, 20)
            all += parsed.entries
            if (parsed.entries.isEmpty() || !parsed.hasMore) break
            pageNumber++
        }
        require(all.isNotEmpty()) { "收藏夹为空，或当前账号没有权限访问。" }
        return BiliCollectionInfo(title, uploader, BiliCollectionKind.FAVORITE,
            total.takeIf { it > 0 } ?: all.size,
            all.distinctBy { it.aid }.take(MAX_FAVORITE_ENTRIES))
    }

    private fun endpoint(path: String) = HttpUrl.Builder().scheme("https")
        .host("api.bilibili.com").addPathSegments(path)

    private companion object {
        const val MAX_FAVORITE_ENTRIES = 500
        const val MAX_COLLECTION_ENTRIES = 500
        const val MAX_COLLECTION_PAGES = 5
    }
}
