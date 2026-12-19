package com.sxsbsxs.biliandyt.engine

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sxsbsxs.biliandyt.data.model.*
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.worker.DownloadWorker
import com.sxsbsxs.biliandyt.engine.bilibili.BiliLinkParser
import java.io.File
import java.net.URI
import java.util.UUID

/**
 * Engine-independent task façade. WorkManager owns execution lifetime; Room owns task state.
 * Concrete engines are registered separately and are never selected by this class.
 */
class DownloadManager(
    context: Context,
    private val repository: DownloadRepository
) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    suspend fun registerEngine(engine: DownloadEngine) {
        DownloadEngineRegistry.register(engine)
        repository.getQueuedTasks()
            .filter { it.engineType == engine.engineType }
            .forEach { schedule(it.id) }
    }

    suspend fun enqueue(url: String): DownloadTask {
        val normalized = BiliLinkParser.extractInputUrl(url)
        require(normalized.startsWith("https://") || normalized.startsWith("http://")) {
            "请输入有效的 http/https 视频链接"
        }
        val host = runCatching { URI(normalized).host.orEmpty().lowercase() }.getOrDefault("")
        val source = when {
            BiliLinkParser.isBilibiliUrl(normalized) -> SourceType.BILIBILI
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ->
                SourceType.YOUTUBE
            else -> SourceType.OTHER
        }
        val now = System.currentTimeMillis()
        val task = DownloadTask(
            id = UUID.randomUUID().toString(),
            sourceUrl = normalized,
            normalizedUrl = normalized,
            sourceType = source,
            engineType = if (source == SourceType.BILIBILI) {
                EngineType.BILIBILI_NATIVE
            } else {
                EngineType.YT_DLP
            },
            status = DownloadStatus.QUEUED,
            createdAt = now,
            updatedAt = now
        )
        repository.create(task)
        schedule(task.id)
        return task
    }

    suspend fun pause(id: String) {
        repository.transition(id, DownloadStatus.PAUSED)
        workManager.cancelUniqueWork(workName(id))
    }

    suspend fun resume(id: String) {
        repository.transition(id, DownloadStatus.QUEUED)
        schedule(id)
    }

    suspend fun cancel(id: String) {
        repository.transition(id, DownloadStatus.CANCELLED)
        workManager.cancelUniqueWork(workName(id))
    }

    suspend fun retry(id: String) {
        repository.transition(id, DownloadStatus.QUEUED)
        schedule(id)
    }

    suspend fun delete(id: String, deleteOutputFile: Boolean) {
        val task = repository.getTask(id) ?: return
        workManager.cancelUniqueWork(workName(id))
        if (task.status !in setOf(DownloadStatus.COMPLETED, DownloadStatus.CANCELLED)) {
            repository.transition(id, DownloadStatus.CANCELLED)
        }
        if (deleteOutputFile && !task.outputPath.isNullOrBlank()) {
            val file = File(task.outputPath).canonicalFile
            if (file.isFile && !file.delete()) {
                throw IllegalStateException("无法删除下载文件")
            }
        }
        repository.delete(id)
    }

    /**
     * WorkManager persists its own work graph. Do not blindly rewrite DOWNLOADING rows on every
     * Activity launch: a still-running worker could otherwise lose its state underneath it.
     * Interrupted workers are reclaimed atomically by DownloadWorker when WorkManager retries.
     */
    suspend fun recoverAfterProcessStart() {
        repository.getQueuedTasks().forEach { schedule(it.id) }
    }

    private fun schedule(taskId: String) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_TASK_ID to taskId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag(TAG_DOWNLOAD)
            .addTag(workName(taskId))
            .build()

        workManager.enqueueUniqueWork(
            workName(taskId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    private fun workName(id: String) = DownloadWorker.UNIQUE_WORK_PREFIX + id

    private companion object {
        const val TAG_DOWNLOAD = "download-task"
    }
}
