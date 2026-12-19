package com.sxsbsxs.biliandyt.engine

import com.sxsbsxs.biliandyt.engine.bilibili.BiliLinkParser
import java.net.URI
import java.util.Locale

/** Extracts every HTTP(S) media URL from pasted text and share messages. */
object LinkInputParser {
    private val schemePattern = Regex("(?i)https?://")
    private val bareHostPattern = Regex("""(?i)(?:(?:www|m|space)\.)?(?:bilibili\.com|b23\.tv|bili2233\.(?:cn|ch)|youtube\.com|youtu\.be)/[^\s<>()\[\]{}]+""")
    private val bvidPattern = Regex("""(?i)BV[0-9A-Za-z]{10}""")
    private val aidPattern = Regex("""(?i)\bav(\d+)\b""")
    private val trailingPunctuation = setOf(
        '.', ',', ';', ':', '!', '?', '，', '。', '；', '：', '！', '？', '、',
        ')', '）', ']', '】', '》', '」', '』', '}', '>'
    )
    private const val MAX_LINKS = 100

    fun extractUrls(input: String): List<String> {
        if (input.isBlank()) return emptyList()
        val extracted = mutableListOf<Pair<Int, String>>()
        val starts = schemePattern.findAll(input).toList()

        starts.forEachIndexed { index, match ->
            val nextStart = starts.getOrNull(index + 1)?.range?.first ?: input.length
            var end = nextStart
            for (position in match.range.first until nextStart) {
                val char = input[position]
                if (char.isWhitespace() || char == '<' || char == '>' || char == '"' || char == '\'') {
                    end = position
                    break
                }
                if (char.code > 0x7e) {
                    end = position
                    break
                }
            }
            val candidate = input.substring(match.range.first, end)
                .trim()
                .trimEnd { it in trailingPunctuation }
            validateHttpUrl(candidate)?.let { extracted += match.range.first to it }
        }

        bareHostPattern.findAll(input).forEach { match ->
            val previous = input.getOrNull(match.range.first - 1)
            if (previous == ':' || previous == '/' || previous == '@') return@forEach
            val nonAscii = match.value.indexOfFirst { it.code > 0x7e }
            val token = if (nonAscii >= 0) match.value.substring(0, nonAscii) else match.value
            val candidate = "https://" + token.trimEnd { it in trailingPunctuation }
            validateHttpUrl(candidate)?.let { extracted += match.range.first to it }
        }

        val knownBiliIds = extracted.mapNotNull { bilibiliIdentity(it.second) }.toMutableSet()
        bvidPattern.findAll(input).forEach { match ->
            val bvid = match.value
            val baseIdentity = "bvid:${bvid.uppercase(Locale.ROOT)}"
            val alreadyCoveredByUrl = knownBiliIds.any {
                it == baseIdentity || it.startsWith("$baseIdentity:p")
            }
            if (!alreadyCoveredByUrl && knownBiliIds.add(baseIdentity)) {
                extracted += match.range.first to "https://www.bilibili.com/video/$bvid"
            }
        }
        aidPattern.findAll(input).forEach { match ->
            val aid = match.groupValues.getOrNull(1) ?: return@forEach
            val baseIdentity = "aid:$aid"
            val alreadyCoveredByUrl = knownBiliIds.any {
                it == baseIdentity || it.startsWith("$baseIdentity:p")
            }
            if (!alreadyCoveredByUrl && knownBiliIds.add(baseIdentity)) {
                extracted += match.range.first to "https://www.bilibili.com/video/av$aid"
            }
        }

        val unique = LinkedHashMap<String, String>()
        extracted.sortedBy { it.first }.forEach { (_, url) ->
            unique.putIfAbsent(identity(url), url)
        }
        require(unique.size <= MAX_LINKS) { "一次最多处理 $MAX_LINKS 条链接，请分批粘贴。" }
        return unique.values.toList()
    }

    private fun validateHttpUrl(value: String): String? {
        if (value.isBlank()) return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank() || uri.userInfo != null) return null
        return value
    }

    private fun identity(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull()
        bilibiliIdentity(url)?.let { return it }
        return buildString {
            append(uri?.scheme?.lowercase(Locale.ROOT) ?: "https")
            append("://")
            append(uri?.host?.lowercase(Locale.ROOT).orEmpty())
            append(uri?.rawPath.orEmpty().ifBlank { "/" })
            uri?.rawQuery?.let { append('?').append(it) }
        }
    }

    private fun bilibiliIdentity(url: String): String? {
        if (!BiliLinkParser.isBilibiliUrl(url)) return null
        val page = runCatching {
            URI(url).rawQuery.orEmpty().split("&")
                .firstOrNull { it.substringBefore("=") == "p" }
                ?.substringAfter("=", "")?.toIntOrNull()
        }.getOrNull()
        bvidPattern.find(url)?.value?.let {
            return "bvid:${it.uppercase(Locale.ROOT)}" + (page?.let { p -> ":p$p" } ?: "")
        }
        aidPattern.find(url)?.groupValues?.getOrNull(1)?.let {
            return "aid:$it" + (page?.let { p -> ":p$p" } ?: "")
        }
        return null
    }
}
