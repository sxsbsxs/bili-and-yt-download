package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.domain.media.MediaMetadata

data class YtDlpBatchProbeResult(
    val sourceUrl: String,
    val media: MediaMetadata?,
    val error: String?
)

object YtDlpBatchSelection {
    fun successfulFor(
        selectedUrls: Collection<String>,
        results: List<YtDlpBatchProbeResult>
    ): List<YtDlpBatchProbeResult> {
        val selected = selectedUrls.toHashSet()
        return results
            .filter { it.sourceUrl in selected && it.media != null && it.error.isNullOrBlank() }
            .distinctBy { it.sourceUrl }
    }
}
