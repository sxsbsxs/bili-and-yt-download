package com.sxsbsxs.biliandyt.engine.ytdlp.model

/** yt-dlp's generic media description; deliberately separate from Bilibili's P/CID model. */
data class YtDlpMediaInfo(
    val id: String,
    val webpageUrl: String,
    val title: String,
    val description: String?,
    val thumbnailUrl: String?,
    val uploader: String?,
    val durationSeconds: Long?,
    val formats: List<YtDlpFormat>
)

data class YtDlpFormat(
    val formatId: String,
    val extension: String?,
    val width: Int?,
    val height: Int?,
    val fps: Float?,
    val videoCodec: String?,
    val audioCodec: String?,
    val audioOnly: Boolean,
    val videoOnly: Boolean,
    val fileSizeBytes: Long?,
    val bitrate: Long?
)
