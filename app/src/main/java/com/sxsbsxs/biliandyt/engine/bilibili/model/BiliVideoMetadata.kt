package com.sxsbsxs.biliandyt.engine.bilibili.model

/** Bilibili-native metadata. Keep Bilibili identifiers and page semantics out of yt-dlp models. */
data class BiliVideoMetadata(
    val aid: Long?,
    val bvid: String?,
    val title: String,
    val description: String?,
    val coverUrl: String?,
    val uploader: BiliUploader?,
    val pages: List<BiliPage>,
    val qualityOptions: List<BiliQuality>,
    val subtitles: List<BiliSubtitle>,
    val danmaku: BiliDanmakuResource?
)

data class BiliUploader(val mid: Long, val name: String, val avatarUrl: String?)

data class BiliPage(
    val page: Int,
    val cid: Long,
    val partTitle: String,
    val durationSeconds: Long,
    val width: Int?,
    val height: Int?
)

data class BiliQuality(
    val qn: Int,
    val description: String,
    val available: Boolean,
    val codecs: List<String>
)

data class BiliStreamSelection(
    val cid: Long,
    val quality: BiliQuality,
    val videoCodec: String,
    val videoUrl: String,
    val audio: BiliAudioTrack?
)

data class BiliAudioTrack(
    val id: Long,
    val description: String,
    val bandwidth: Long?,
    val codec: String?,
    val url: String
)

data class BiliSubtitle(
    val id: Long,
    val languageCode: String,
    val displayName: String,
    val url: String
)

data class BiliDanmakuResource(
    val cid: Long,
    val xmlUrl: String?
)
