package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.domain.media.FormatInfo
import com.sxsbsxs.biliandyt.domain.media.MediaKind
import org.json.JSONObject

/** Parses actual yt-dlp format objects using YTDLnis-style normalization. */
object YtDlpFormatParser {
    fun parse(info: JSONObject): List<FormatInfo> {
        val formats = info.optJSONArray("formats") ?: return emptyList()
        val seenIds = HashSet<String>()
        return buildList {
            for (index in 0 until formats.length()) {
                val item = formats.optJSONObject(index) ?: continue
                val format = parseOne(item) ?: continue
                if (seenIds.add(format.id)) add(format)
            }
        }
    }

    fun parseFormatsArray(formats: org.json.JSONArray): List<FormatInfo> =
        parse(JSONObject().put("formats", formats))

    private fun parseOne(item: JSONObject): FormatInfo? {
        val id = item.optString("format_id").takeIf(String::isNotBlank)
            ?: item.optString("itag").takeIf(String::isNotBlank)
            ?: return null
        val note = item.optString("format_note").takeIf { it.isNotBlank() && it != "null" }
            ?: item.optString("format").takeIf { it.isNotBlank() && it != "null" }
        if (note?.contains("storyboard", ignoreCase = true) == true) return null

        val rawVideoCodec = item.optString("vcodec")
        val rawAudioCodec = item.optString("acodec")
        val videoCodec = rawVideoCodec.takeIf { it.isNotBlank() && it != "none" && it != "null" }
        val audioCodec = rawAudioCodec.takeIf { it.isNotBlank() && it != "none" && it != "null" }
        val videoExt = item.optString("video_ext").takeIf { it.isNotBlank() && it != "none" }
        val audioExt = item.optString("audio_ext").takeIf { it.isNotBlank() && it != "none" }
        val kind = when {
            videoCodec != null && audioCodec != null -> MediaKind.VIDEO_AUDIO
            videoCodec != null || videoExt != null -> MediaKind.VIDEO_ONLY
            audioCodec != null || audioExt != null -> MediaKind.AUDIO_ONLY
            else -> MediaKind.UNKNOWN
        }

        val width = item.optInt("width", 0).takeIf { it > 0 }
        val height = item.optInt("height", 0).takeIf { it > 0 }
        val resolution = item.optString("resolution").takeIf { it.isNotBlank() && it != "null" }
            ?: if (width != null && height != null) "\${width}x\${height}" else null
        val qualityLabel = buildList {
            note?.let { add(it.trim()) }
            if (kind == MediaKind.AUDIO_ONLY && none { it.contains("audio only", true) }) add("audio only")
            resolution?.takeIf { it != "audio only" && none { value -> value.contains(it, true) } }?.let(::add)
        }.joinToString(" · ").ifBlank { resolution ?: "未知画质" }

        val extension = item.optString("ext").takeIf { it.isNotBlank() && it != "null" }
            ?: item.optString("container").takeIf { it.isNotBlank() && it != "null" }
            ?: "unknown"
        val exactSize = item.optLong("filesize", -1L).takeIf { it > 0L }
        val approximateSize = item.optLong("filesize_approx", -1L).takeIf { it > 0L }
            ?: item.optLong("content_length", -1L).takeIf { it > 0L }
        val bitrate = item.optDouble("tbr", Double.NaN).takeIf { it.isFinite() && it > 0 }
            ?.let { (it * 1000).toLong() }
            ?: item.optDouble("bitrate", Double.NaN).takeIf { it.isFinite() && it > 0 }?.toLong()

        return FormatInfo(
            id = id,
            engine = item.optString("extractor_key").ifBlank { "yt-dlp" },
            extension = extension,
            container = item.optString("container").takeIf { it.isNotBlank() && it != "null" } ?: extension,
            videoCodec = videoCodec,
            audioCodec = audioCodec,
            width = width,
            height = height,
            fps = item.optDouble("fps", Double.NaN).takeIf { it.isFinite() && it > 0 }?.toFloat(),
            bitrate = bitrate,
            fileSize = exactSize ?: approximateSize,
            qualityLabel = qualityLabel,
            kind = kind,
            protocol = item.optString("protocol").takeIf { it.isNotBlank() && it != "null" },
            requiresLogin = item.optBoolean("requires_login") || item.optBoolean("has_drm"),
            drmProtected = item.optBoolean("has_drm") || item.optBoolean("drm"),
            note = note,
            fileSizeApprox = exactSize == null && approximateSize != null,
            language = item.optString("language").takeIf { it.isNotBlank() && it != "null" },
            audioSampleRate = item.optInt("asr", 0).takeIf { it > 0 }
        )
    }
}
