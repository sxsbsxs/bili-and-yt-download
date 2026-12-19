package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.domain.media.MediaMetadata

/** One URL's independent parse result; a failure never hides successful siblings. */
data class YtDlpBatchProbeResult(
    val sourceUrl: String,
    val media: MediaMetadata?,
    val error: String?
)
