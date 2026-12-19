package com.sxsbsxs.biliandyt.domain

import com.sxsbsxs.biliandyt.data.db.DownloadTaskDao
import com.sxsbsxs.biliandyt.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DownloadRepository(private val dao: DownloadTaskDao) {
    private val mutex = Mutex()

    fun observeTasks(): Flow<List<DownloadTask>> = dao.observeAll()
    suspend fun getTask(id: String) = dao.getById(id)
    suspend fun getQueuedTasks() = dao.getQueued()

    /** Atomically claims a queued task so duplicate schedulers cannot start it twice. */
    suspend fun claimQueuedForDownload(id: String): DownloadTask? = mutex.withLock {
        val claimed = dao.claimQueued(id, System.currentTimeMillis())
        if (claimed == 1) dao.getById(id) else null
    }

    /**
     * A WorkManager retry may restart the same unique work after process death while Room still
     * says DOWNLOADING. Reclaiming is safe because unique work is keyed by task ID.
     */
    suspend fun claimInterruptedForWorker(id: String): DownloadTask? = mutex.withLock {
        val claimed = dao.reclaimInterrupted(id, System.currentTimeMillis())
        if (claimed == 1) dao.getById(id) else null
    }

    suspend fun create(task: DownloadTask) = mutex.withLock { dao.insert(task) }

    suspend fun transition(
        id: String,
        target: DownloadStatus,
        errorCode: String? = null,
        errorMessage: String? = null
    ): DownloadTask = mutex.withLock {
        val current = requireNotNull(dao.getById(id)) { "Download task not found: $id" }
        DownloadStateMachine.transition(current.status, target)
        val now = System.currentTimeMillis()
        current.copy(
            status = target,
            errorCode = if (target == DownloadStatus.FAILED) errorCode else null,
            errorMessage = if (target == DownloadStatus.FAILED) errorMessage?.take(500) else null,
            speed = if (target == DownloadStatus.DOWNLOADING) current.speed else 0L,
            updatedAt = now,
            completedAt = if (target == DownloadStatus.COMPLETED) now else current.completedAt
        ).also { dao.update(it) }
    }

    suspend fun updateProgress(
        id: String,
        downloadedBytes: Long,
        totalBytes: Long?,
        bytesPerSecond: Long
    ) = mutex.withLock {
        require(downloadedBytes >= 0 && (totalBytes == null || totalBytes >= 0))
        val current = requireNotNull(dao.getById(id))
        check(current.status == DownloadStatus.DOWNLOADING) {
            "Progress update outside DOWNLOADING state"
        }
        val total = totalBytes?.takeIf { it > 0L }
        val percent = total?.let {
            (downloadedBytes.toDouble() / it * 100.0).coerceIn(0.0, 100.0).toFloat()
        } ?: current.progress
        dao.update(
            current.copy(
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                progress = percent,
                speed = bytesPerSecond.coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateOutputPath(id: String, path: String) = mutex.withLock {
        val current = requireNotNull(dao.getById(id))
        dao.update(current.copy(outputPath = path, updatedAt = System.currentTimeMillis()))
    }

    suspend fun recoverInterruptedTasks(): Int = mutex.withLock {
        val interrupted = dao.getInterrupted()
        interrupted.forEach { task ->
            DownloadStateMachine.transition(task.status, DownloadStatus.QUEUED)
            dao.update(
                task.copy(
                    status = DownloadStatus.QUEUED,
                    speed = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        interrupted.size
    }

    suspend fun delete(id: String) = mutex.withLock { dao.deleteById(id) }
}
