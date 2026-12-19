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
import org.junit.Assert.assertNotNull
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
    fun databaseSingletonFactoryReturnsUsableDatabase() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val singleton = AppDatabase.getInstance(context)
        assertNotNull(singleton.downloadTaskDao())
        singleton.close()
    }

    private fun task(id: String, status: DownloadStatus) = DownloadTask(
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
