package com.sxsbsxs.biliandyt.engine.bilibili

import android.content.Context
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliQualityCatalog
import com.sxsbsxs.biliandyt.security.CookieVault
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

data class BiliPageChoice(val page: Int, val cid: Long, val part: String, val durationSeconds: Long)
data class BiliQualityChoice(val qn: Int, val label: String, val needLogin: Boolean)
data class BiliMediaInfo(
    val webpageUrl: String,
    val aid: Long,
    val bvid: String,
    val title: String,
    val coverUrl: String?,
    val uploader: String?,
    val currentPage: Int,
    val pages: List<BiliPageChoice>,
    val qualities: List<BiliQualityChoice>
)

class BiliMediaProbe(
    @Suppress("UNUSED_PARAMETER") context: Context,
    cookieVault: CookieVault,
    client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build()
) {
    private val api = BiliApi(client, cookieVault)

    suspend fun probe(sourceText: String): BiliMediaInfo =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val input = LinkInputParser.extractUrls(sourceText).singleOrNull()
                ?: throw IllegalArgumentException("B站视频解析一次只接受一个视频链接。")
            require(BiliLinkParser.isBilibiliUrl(input)) { "这不是受支持的B站链接。" }
            val resolved = api.resolveRedirect(input)
            val bvid = Regex("BV[0-9A-Za-z]{10}").find(resolved.toString())?.value
                ?: Regex("BV[0-9A-Za-z]{10}").find(input)?.value
            val aid = Regex("(?:^|[/=])av(\\d+)", RegexOption.IGNORE_CASE)
                .find(resolved.encodedPath + "?" + resolved.encodedQuery.orEmpty())?.groupValues?.get(1)
                ?: Regex("(?:^|[/=])av(\\d+)", RegexOption.IGNORE_CASE)
                    .find(input)?.groupValues?.get(1)
            require(bvid != null || aid != null) {
                "当前链接不是单个B站视频。合集/收藏夹链接需要走合集解析。"
            }

            val view = api.getVideoView(bvid, aid)
            val data = view.optJSONObject("data") ?: error("B站视频信息缺少data字段")
            val resolvedBvid = data.optString("bvid").ifBlank { bvid.orEmpty() }
            val resolvedAid = data.optLong("aid", aid?.toLongOrNull() ?: 0L)
            require(resolvedAid > 0L && resolvedBvid.isNotBlank()) { "B站视频标识无效" }
            val pagesJson = data.optJSONArray("pages")
            val pages = buildList {
                if (pagesJson != null) for (index in 0 until pagesJson.length()) {
                    val page = pagesJson.optJSONObject(index) ?: continue
                    val cid = page.optLong("cid")
                    if (cid <= 0L) continue
                    add(BiliPageChoice(
                        page.optInt("page", index + 1).coerceAtLeast(1),
                        cid,
                        page.optString("part").ifBlank { "P${index + 1}" },
                        page.optLong("duration").coerceAtLeast(0L)
                    ))
                }
            }.ifEmpty {
                val cid = data.optLong("cid")
                if (cid > 0L) listOf(BiliPageChoice(1, cid, data.optString("title"),
                    data.optLong("duration").coerceAtLeast(0L))) else emptyList()
            }
            require(pages.isNotEmpty()) { "B站视频没有可用分P。" }

            val originalUri = runCatching { URI(input) }.getOrNull()
            val currentPage = resolved.queryParameter("p")?.toIntOrNull()
                ?: originalUri?.rawQuery.orEmpty().split("&")
                    .firstOrNull { it.substringBefore("=") == "p" }
                    ?.substringAfter("=", "")?.toIntOrNull() ?: 1
            val pageForProbe = pages.firstOrNull { it.page == currentPage }
                ?: throw IllegalArgumentException("链接指定的P$currentPage不存在，请检查B站分P编号。")
            var playInfo: JSONObject? = null
            var lastPlayUrlFailure: Exception? = null
            for (requestedQn in listOf(127, 80, 64, 32, 16)) {
                val candidate = try {
                    api.getPlayUrl(resolvedAid, pageForProbe.cid, requestedQn).optJSONObject("data")
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    lastPlayUrlFailure = failure
                    continue
                } ?: continue
                val hasQualityList = (candidate.optJSONArray("accept_quality")?.length() ?: 0) > 0 ||
                    (candidate.optJSONArray("support_formats")?.length() ?: 0) > 0
                if (hasQualityList) {
                    playInfo = candidate
                    break
                }
            }

            val qualityNames = buildMap {
                val labels = playInfo?.optJSONArray("accept_description")
                val ids = playInfo?.optJSONArray("accept_quality")
                if (labels != null && ids != null) for (index in 0 until minOf(labels.length(), ids.length())) {
                    val qn = ids.optInt(index)
                    val label = labels.optString(index).takeIf(String::isNotBlank)
                    if (qn > 0 && label != null && BiliQualityCatalog.fromQn(qn) != null) put(qn, label)
                }
                val support = playInfo?.optJSONArray("support_formats")
                if (support != null) for (index in 0 until support.length()) {
                    val item = support.optJSONObject(index) ?: continue
                    val qn = item.optInt("quality")
                    if (qn > 0 && BiliQualityCatalog.fromQn(qn) != null) {
                        putIfAbsent(qn, item.optString("new_description").ifBlank {
                            item.optString("description")
                        }.ifBlank { BiliQualityCatalog.fromQn(qn)?.label ?: "" })
                    }
                }
            }
            val loginMap = buildMap {
                val support = playInfo?.optJSONArray("support_formats") ?: return@buildMap
                for (index in 0 until support.length()) {
                    val item = support.optJSONObject(index) ?: continue
                    put(item.optInt("quality"), item.optBoolean("need_login", false) || item.optBoolean("need_vip", false))
                }
            }
            val qualityIds = qualityNames.keys.sortedByDescending {
                BiliQualityCatalog.fromQn(it)?.minHeight ?: 0
            }
            val qualities = qualityIds.map { qn ->
                BiliQualityChoice(qn, qualityNames.getValue(qn),
                    loginMap[qn] ?: (BiliQualityCatalog.fromQn(qn)?.premium == true))
            }
            if (qualities.isEmpty()) {
                val cause = lastPlayUrlFailure
                val detail = when (cause) {
                    is BiliApiException -> cause.message
                    else -> cause?.message
                }
                throw IllegalStateException(
                    detail?.takeIf(String::isNotBlank)
                        ?: "B站没有返回可确认的可用画质列表。请检查登录状态、视频权限或稍后重试。",
                    cause
                )
            }

            BiliMediaInfo(
                resolved.toString(), resolvedAid, resolvedBvid,
                data.optString("title").ifBlank { resolvedBvid },
                data.optString("pic").takeIf { it.startsWith("http") },
                data.optJSONObject("owner")?.optString("name")?.takeIf(String::isNotBlank),
                currentPage, pages, qualities
            )
        }
}
