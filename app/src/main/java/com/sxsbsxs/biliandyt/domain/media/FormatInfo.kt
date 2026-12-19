package com.sxsbsxs.biliandyt.domain.media

enum class MediaKind { VIDEO_AUDIO, VIDEO_ONLY, AUDIO_ONLY, UNKNOWN }

data class FormatInfo(
    val id: String,
    val engine: String,
    val extension: String,
    val container: String?,
    val videoCodec: String?,
    val audioCodec: String?,
    val width: Int?,
    val height: Int?,
    val fps: Float?,
    val bitrate: Long?,
    val fileSize: Long?,
    val qualityLabel: String,
    val kind: MediaKind,
    val protocol: String?,
    val requiresLogin: Boolean = false,
    val drmProtected: Boolean = false,
    val note: String? = null,
    val fileSizeApprox: Boolean = false,
    val language: String? = null,
    val audioSampleRate: Int? = null
) {
    init {
        require(id.isNotBlank() && engine.isNotBlank())
        require(width == null || width > 0)
        require(height == null || height > 0)
        require(bitrate == null || bitrate >= 0)
        require(fileSize == null || fileSize >= 0)
    }

    val isSelectable get() = !drmProtected
    val isDash get() = protocol.equals("dash", true) ||
        protocol.equals("http_dash_segments", true) ||
        kind == MediaKind.VIDEO_ONLY || kind == MediaKind.AUDIO_ONLY
}
