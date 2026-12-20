package com.sxsbsxs.biliandyt.engine.ytdlp.model

data class YtDlpPlaylistInfo(
    val id: String?,
    val title: String,
    val uploader: String?,
    val totalEntries: Int,
    val entries: List<YtDlpPlaylistEntry>,
    val extractor: String = "yt-dlp",
    val sourceUrl: String? = null
)

data class YtDlpPlaylistFormatOption(
    val selector: String,
    val label: String,
    val detail: String
)

data class YtDlpPlaylistEntry(
    val id: String,
    val webpageUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val durationSeconds: Long?,
    val uploader: String?,
    val formatSelector: String? = null,
    val formatSummary: String? = null,
    val formatOptions: List<YtDlpPlaylistFormatOption> = emptyList()
)
