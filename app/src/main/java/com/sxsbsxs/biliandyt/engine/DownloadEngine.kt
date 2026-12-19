package com.sxsbsxs.biliandyt.engine

import com.sxsbsxs.biliandyt.data.model.*

enum class EnginePhase { TRANSFERRING, MERGING, POST_PROCESSING }

data class EngineProgress(
    val downloadedBytes: Long,
    val totalBytes: Long?,
    val bytesPerSecond: Long,
    val progressPercent: Float? = null,
    val phase: EnginePhase = EnginePhase.TRANSFERRING
)

data class EngineResult(val outputPath: String, val requiresMerge: Boolean = false)

interface DownloadEngine {
    val engineType: EngineType
    suspend fun download(task: DownloadTask, onProgress: suspend (EngineProgress) -> Unit): EngineResult
}
