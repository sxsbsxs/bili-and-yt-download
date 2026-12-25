package com.sxsbsxs.biliandyt.domain

import com.sxsbsxs.biliandyt.data.db.DownloadTaskDao
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.data.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRepositoryTest {
    @Test
    fun taskCanBeCreatedObservedAndReadBack() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        val task = task()

        repository.create(task)

        assertEquals(task, repository.getTask(task.id))
        assertEquals(listOf(task), repository.observeTasks().let { dao.tasks.value })
    }

    @Test
    fun pauseAndQueueTransitionsPreserveProgressAndByteCounts() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        repository.create(task(status = DownloadStatus.DOWNLOADING))
        repository.updateProgress("task-1", 45L, 100L, 8L)

        repository.transition("task-1", DownloadStatus.PAUSED)
        val paused = repository.transition("task-1", DownloadStatus.QUEUED)

        assertEquals(45L, paused.downloadedBytes)
        assertEquals(45f, paused.progress)
        assertEquals(0L, paused.speed)
    }

    @Test
    fun failedTaskRetainsReadableErrorAndRetryCanQueue() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        repository.create(task(status = DownloadStatus.DOWNLOADING))

        val failed = repository.transition(
            "task-1",
            DownloadStatus.FAILED,
            errorCode = "NETWORK",
            errorMessage = "连接超时"
        )
        val queued = repository.transition("task-1", DownloadStatus.QUEUED)

        assertEquals("NETWORK", failed.errorCode)
        assertEquals("连接超时", failed.errorMessage)
        assertNull(queued.errorCode)
        assertNull(queued.errorMessage)
    }

    @Test
    fun processRecoveryRequeuesInterruptedTasksWithoutResettingProgress() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        repository.create(task(status = DownloadStatus.DOWNLOADING).copy(
            downloadedBytes = 512L,
            totalBytes = 1024L,
            progress = 50f,
            speed = 32L
        ))
        repository.create(task(id = "task-2", status = DownloadStatus.QUEUED))

        assertEquals(1, repository.recoverInterruptedTasks())
        val recovered = repository.getTask("task-1")
        assertNotNull(recovered)
        assertEquals(DownloadStatus.QUEUED, recovered!!.status)
        assertEquals(512L, recovered.downloadedBytes)
        assertEquals(50f, recovered.progress)
        assertEquals(0L, recovered.speed)
        assertEquals(DownloadStatus.QUEUED, repository.getTask("task-2")!!.status)
    }

    @Test
    fun queuedTaskCanOnlyBeClaimedOnce() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        repository.create(task(status = DownloadStatus.QUEUED))

        val first = repository.claimQueuedForDownload("task-1")
        val second = repository.claimQueuedForDownload("task-1")

        assertNotNull(first)
        assertEquals(DownloadStatus.DOWNLOADING, first!!.status)
        assertNull(second)
    }

    @Test
    fun interruptedWorkerCanReclaimItsPersistedRunningTask() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        repository.create(task(status = DownloadStatus.DOWNLOADING).copy(
            downloadedBytes = 768L,
            progress = 75f,
            speed = 128L
        ))

        val reclaimed = repository.claimInterruptedForWorker("task-1")

        assertNotNull(reclaimed)
        assertEquals(DownloadStatus.DOWNLOADING, reclaimed!!.status)
        assertEquals(768L, reclaimed.downloadedBytes)
        assertEquals(75f, reclaimed.progress)
        assertEquals(0L, reclaimed.speed)
    }

    @Test
    fun completionPublishesOutputOnlyWhileTaskIsActive() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        repository.create(task(status = DownloadStatus.DOWNLOADING))

        assertTrue(repository.completeIfActive("task-1", "content://media/external/downloads/1"))
        val completed = repository.getTask("task-1")!!
        assertEquals(DownloadStatus.COMPLETED, completed.status)
        assertEquals("content://media/external/downloads/1", completed.outputPath)
        assertEquals(100f, completed.progress)
        assertEquals(0L, completed.speed)

        repository.create(task(id = "task-2", status = DownloadStatus.PAUSED))
        assertEquals(false, repository.completeIfActive("task-2", "content://media/external/downloads/2"))
        assertEquals(DownloadStatus.PAUSED, repository.getTask("task-2")!!.status)
    }

    @Test
    fun scheduledStartTimeCanBeSetAndCleared() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        repository.create(task())

        repository.updateScheduledAt("task-1", 9_999L)
        assertEquals(9_999L, repository.getTask("task-1")!!.scheduledAt)

        repository.updateScheduledAt("task-1", null)
        assertNull(repository.getTask("task-1")!!.scheduledAt)
    }

    @Test
    fun progressCannotBeWrittenWhenTaskIsPaused() = runBlocking {
        val dao = InMemoryDownloadTaskDao()
        val repository = DownloadRepository(dao)
        repository.create(task(status = DownloadStatus.PAUSED))

        val rejected = runCatching {
            repository.updateProgress("task-1", 10L, 100L, 1L)
        }.isFailure

        assertTrue(rejected)
        assertEquals(0L, repository.getTask("task-1")!!.downloadedBytes)
    }

    private fun task(
        id: String = "task-1",
        status: DownloadStatus = DownloadStatus.QUEUED
    ) = DownloadTask(
        id = id,
        sourceUrl = "https://example.com/video",
        normalizedUrl = "https://example.com/video",
        sourceType = SourceType.OTHER,
        engineType = EngineType.YT_DLP,
        status = status,
        createdAt = 1L,
        updatedAt = 1L
    )

    private class InMemoryDownloadTaskDao : DownloadTaskDao {
        val tasks = MutableStateFlow<List<DownloadTask>>(emptyList())

        override fun observeAll(): Flow<List<DownloadTask>> = tasks
        override suspend fun getById(id: String): DownloadTask? =
            tasks.value.firstOrNull { it.id == id }

        override suspend fun getQueued(): List<DownloadTask> =
            tasks.value.filter { it.status == DownloadStatus.QUEUED }

        override suspend fun insert(task: DownloadTask) {
            require(getById(task.id) == null)
            tasks.value = tasks.value + task
        }

        override suspend fun update(task: DownloadTask) {
            tasks.value = tasks.value.map { if (it.id == task.id) task else it }
        }

        override suspend fun updateScheduledAt(id: String, scheduledAt: Long?, updatedAt: Long) {
            val current = getById(id) ?: return
            update(current.copy(scheduledAt = scheduledAt, updatedAt = updatedAt))
        }

        override suspend fun claimQueued(id: String, updatedAt: Long): Int {
            val current = getById(id) ?: return 0
            if (current.status != DownloadStatus.QUEUED) return 0
            update(current.copy(status = DownloadStatus.DOWNLOADING, speed = 0L, updatedAt = updatedAt))
            return 1
        }

        override suspend fun reclaimInterrupted(id: String, updatedAt: Long): Int {
            val current = getById(id) ?: return 0
            if (current.status !in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.MERGING)) {
                return 0
            }
            update(current.copy(status = DownloadStatus.DOWNLOADING, speed = 0L, updatedAt = updatedAt))
            return 1
        }

        override suspend fun completeIfActive(id: String, outputPath: String, completedAt: Long): Int {
            val current = getById(id) ?: return 0
            if (current.status !in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.MERGING)) return 0
            update(
                current.copy(
                    status = DownloadStatus.COMPLETED,
                    outputPath = outputPath,
                    progress = 100f,
                    speed = 0L,
                    errorCode = null,
                    errorMessage = null,
                    updatedAt = completedAt,
                    completedAt = completedAt
                )
            )
            return 1
        }

        override suspend fun deleteById(id: String) {
            tasks.value = tasks.value.filterNot { it.id == id }
        }

        override suspend fun getInterrupted(): List<DownloadTask> =
            tasks.value.filter {
                it.status in setOf(
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.MERGING,
                    DownloadStatus.FETCHING_INFO
                )
            }
    }
}
