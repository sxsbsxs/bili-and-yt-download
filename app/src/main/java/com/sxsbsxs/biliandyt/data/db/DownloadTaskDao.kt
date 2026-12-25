package com.sxsbsxs.biliandyt.data.db

import androidx.room.*
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadTaskDao {
    @Query("SELECT * FROM download_tasks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadTask>>

    @Query("SELECT * FROM download_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadTask?

    @Query("SELECT * FROM download_tasks WHERE status = 'QUEUED' ORDER BY createdAt ASC")
    suspend fun getQueued(): List<DownloadTask>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(task: DownloadTask)

    @Transaction
    suspend fun insertAll(tasks: List<DownloadTask>) {
        tasks.forEach { insert(it) }
    }

    @Query(
        "UPDATE download_tasks SET status = 'DOWNLOADING', speed = 0, updatedAt = :updatedAt " +
            "WHERE id = :id AND status = 'QUEUED'"
    )
    suspend fun claimQueued(id: String, updatedAt: Long): Int

    @Query(
        "UPDATE download_tasks SET status = 'DOWNLOADING', speed = 0, updatedAt = :updatedAt " +
            "WHERE id = :id AND status IN ('DOWNLOADING', 'MERGING')"
    )
    suspend fun reclaimInterrupted(id: String, updatedAt: Long): Int

    @Query(
        "UPDATE download_tasks SET status = 'COMPLETED', outputPath = :outputPath, progress = 100, speed = 0, " +
            "errorCode = NULL, errorMessage = NULL, updatedAt = :completedAt, completedAt = :completedAt " +
            "WHERE id = :id AND status IN ('DOWNLOADING', 'MERGING')"
    )
    suspend fun completeIfActive(id: String, outputPath: String, completedAt: Long): Int

    @Update
    suspend fun update(task: DownloadTask)

    @Query("UPDATE download_tasks SET scheduledAt = :scheduledAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateScheduledAt(id: String, scheduledAt: Long?, updatedAt: Long)

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        "SELECT * FROM download_tasks " +
            "WHERE status IN ('DOWNLOADING', 'MERGING', 'FETCHING_INFO')"
    )
    suspend fun getInterrupted(): List<DownloadTask>
}
