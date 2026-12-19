package com.sxsbsxs.biliandyt.domain.media

data class MediaMetadata(
    val id: String?,
    val webpageUrl: String,
    val title: String,
    val description: String?,
    val uploader: String?,
    val uploaderUrl: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Long?,
    val liveStatus: String?,
    val extractor: String,
    val formats: List<FormatInfo>,
    val subtitles: Map<String, List<SubtitleTrack>> = emptyMap(),
    val chapters: List<MediaChapter> = emptyList(),
    val extractorKey: String? = null,
    val webpageUrlDomain: String? = null,
    val artists: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val uploadDate: String? = null,
    val viewCount: Long? = null,
    val likeCount: Long? = null,
    val ageLimit: Int? = null,
    val availability: String? = null,
    val isLive: Boolean = false
) {
    init {
        require(webpageUrl.startsWith("http://") || webpageUrl.startsWith("https://"))
        require(title.isNotBlank())
    }
}

data class SubtitleTrack(
    val language: String,
    val name: String?,
    val url: String,
    val extension: String?,
    val isAutomatic: Boolean = false
)

data class MediaChapter(
    val title: String,
    val startSeconds: Double,
    val endSeconds: Double
) {
    init {
        require(startSeconds >= 0 && endSeconds >= startSeconds)
    }
}
