package com.sxsbsxs.biliandyt.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.data.model.SourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppDatabaseTest {
    private lateinit var database: AppDatabase
    private lateinit var dao: DownloadTaskDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.downloadTaskDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertsReadsAndEmitsTaskChanges() = runBlocking {
        val item = task("persisted")
        dao.insert(item)
        assertEquals(item, dao.getById(item.id))
        assertEquals(listOf(item), dao.observeAll().first())
    }

    @Test
    fun queueAndInterruptedQueriesReturnOnlyMatchingStates() = runBlocking {
        dao.insert(task("queued", DownloadStatus.QUEUED))
        dao.insert(task("running", DownloadStatus.DOWNLOADING))
        dao.insert(task("merging", DownloadStatus.MERGING))
        dao.insert(task("complete", DownloadStatus.COMPLETED))
        assertEquals(listOf("queued"), dao.getQueued().map { it.id })
        assertEquals(setOf("running", "merging"), dao.getInterrupted().map { it.id }.toSet())
    }

    @Test
    fun queuedTaskClaimIsAtomicAndChangesStateOnce() = runBlocking {
        dao.insert(task("claim-once", DownloadStatus.QUEUED))
        assertEquals(1, dao.claimQueued("claim-once", 100L))
        assertEquals(0, dao.claimQueued("claim-once", 200L))
        assertEquals(DownloadStatus.DOWNLOADING, dao.getById("claim-once")!!.status)
        assertEquals(0L, dao.getById("claim-once")!!.speed)
    }

    @Test
    fun workerCanReclaimInterruptedDownloadAfterRestart() = runBlocking {
        dao.insert(task("interrupted", DownloadStatus.DOWNLOADING)
            .copy(downloadedBytes = 1024L, progress = 60f, speed = 90L))
        assertEquals(1, dao.reclaimInterrupted("interrupted", 300L))
        val restored = dao.getById("interrupted")!!
        assertEquals(DownloadStatus.DOWNLOADING, restored.status)
        assertEquals(1024L, restored.downloadedBytes)
        assertEquals(60f, restored.progress, 0.001f)
        assertEquals(0L, restored.speed)
    }

    @Test
    fun scheduledStartTimeRoundTripsThroughDatabase() = runBlocking {
        val item = task("scheduled")
        dao.insert(item)
        dao.updateScheduledAt(item.id, 1_700_000_000_000L, 500L)
        val updated = dao.getById(item.id)!!
        assertEquals(1_700_000_000_000L, updated.scheduledAt)
        assertEquals(500L, updated.updatedAt)
    }

    @Test
    fun updatesAndDeletesAreReflectedInRoomFlow() = runBlocking {
        val item = task("mutable")
        dao.insert(item)
        val updated = item.copy(status = DownloadStatus.PAUSED, downloadedBytes = 4096L, progress = 25f)
        dao.update(updated)
        assertEquals(updated, dao.getById(item.id))
        dao.deleteById(item.id)
        assertNull(dao.getById(item.id))
        assertEquals(emptyList<DownloadTask>(), dao.observeAll().first())
    }

    @Test
    fun fileBackedDatabaseRetainsTaskAfterDatabaseReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "room-reopen-test.db"
        context.deleteDatabase(databaseName)
        val firstOpen = Room.databaseBuilder(context, AppDatabase::class.java, databaseName)
            .allowMainThreadQueries().build()
        val expected = task("survives-reopen", DownloadStatus.PAUSED)
            .copy(downloadedBytes = 8192L, progress = 40f)
        firstOpen.downloadTaskDao().insert(expected)
        firstOpen.close()
        val secondOpen = Room.databaseBuilder(context, AppDatabase::class.java, databaseName)
            .allowMainThreadQueries().build()
        try {
            assertEquals(expected, secondOpen.downloadTaskDao().getById(expected.id))
        } finally {
            secondOpen.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun task(id: String, status: DownloadStatus = DownloadStatus.QUEUED) = DownloadTask(
        id = id,
        sourceUrl = "https://example.org/$id",
        normalizedUrl = "https://example.org/$id",
        sourceType = SourceType.OTHER,
        engineType = EngineType.YT_DLP,
        status = status,
        createdAt = id.hashCode().toLong(),
        updatedAt = id.hashCode().toLong()
    )
}
