package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.domain.media.FormatInfo
import com.sxsbsxs.biliandyt.domain.media.MediaKind

data class YtDlpFormatChoice(
    val selector: String,
    val primaryFormat: FormatInfo,
    val kind: MediaKind,
    val displayName: String,
    val detail: String
)

/** Builds yt-dlp selectors from real format IDs returned by extract_info. */
object YtDlpFormatChoices {
    fun from(formats: List<FormatInfo>): List<YtDlpFormatChoice> {
        val selectable = formats.filter {
            it.isSelectable && it.id.matches(Regex("[A-Za-z0-9._-]{1,64}"))
        }
        val bestAudioId = selectable
            .filter { it.kind == MediaKind.AUDIO_ONLY }
            .maxWithOrNull(compareBy<FormatInfo> { it.bitrate ?: 0L }.thenBy { it.fileSize ?: 0L })
            ?.id

        val choices = buildList {
            selectable.forEach { format ->
                val selector = when (format.kind) {
                    MediaKind.VIDEO_AUDIO -> format.id
                    MediaKind.VIDEO_ONLY -> bestAudioId?.let { "${format.id}+$it" } ?: format.id
                    MediaKind.AUDIO_ONLY -> "audio:${format.id}"
                    MediaKind.UNKNOWN -> null
                } ?: return@forEach

                val name = when (format.kind) {
                    MediaKind.AUDIO_ONLY -> "仅音频 · ${format.extension.uppercase()}"
                    else -> "${format.height?.let { "${it}P" } ?: format.qualityLabel} · ${format.extension.uppercase()}"
                }
                val detail = buildList {
                    add("ID ${format.id}")
                    format.videoCodec?.takeIf(String::isNotBlank)?.let { add("视频 $it") }
                    format.audioCodec?.takeIf(String::isNotBlank)?.let { add("音频 $it") }
                    format.fps?.let { add("${it.toInt()} fps") }
                    format.bitrate?.takeIf { it > 0 }?.let { add("${it / 1000} kbps") }
                    format.fileSize?.takeIf { it > 0 }?.let { add(sizeLabel(it)) }
                    if (format.kind == MediaKind.VIDEO_ONLY) {
                        if (bestAudioId != null) add("合并最佳音轨")
                        else add("仅视频流，无可用音轨")
                    }
                }.joinToString(" · ")

                add(
                    YtDlpFormatChoice(
                        selector = selector,
                        primaryFormat = format,
                        kind = format.kind,
                        displayName = name,
                        detail = detail
                    )
                )
            }
        }

        return choices
            .distinctBy { it.selector }
            .sortedWith(
                compareBy<YtDlpFormatChoice> { it.kind == MediaKind.AUDIO_ONLY }
                    .thenByDescending { it.primaryFormat.height ?: 0 }
                    .thenByDescending { it.primaryFormat.fps ?: 0f }
                    .thenByDescending { it.primaryFormat.bitrate ?: 0L }
            )
    }

    private fun sizeLabel(bytes: Long): String {
        val mb = bytes / 1024.0 / 1024.0
        return if (mb >= 1024) "%.2f GB".format(mb / 1024) else "%.0f MB".format(mb)
    }
}
