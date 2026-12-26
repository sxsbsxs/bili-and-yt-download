package com.sxsbsxs.biliandyt.worker

import android.annotation.SuppressLint

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sxsbsxs.biliandyt.data.db.AppDatabase
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.DownloadEngineRegistry
import com.sxsbsxs.biliandyt.engine.EnginePhase
import com.sxsbsxs.biliandyt.engine.EngineResult
import com.sxsbsxs.biliandyt.engine.EngineErrorMapper
import com.sxsbsxs.biliandyt.engine.ResumableFileDownloader
import com.sxsbsxs.biliandyt.storage.SafDownloadStorage
import com.sxsbsxs.biliandyt.storage.MediaStoreDownloadStorage
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpConcurrencyGate
import java.io.File
import com.sxsbsxs.biliandyt.security.SafeLog
import com.sxsbsxs.biliandyt.diagnostics.DownloadLogStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Durable task executor. WorkManager owns scheduling and rescheduling across process death;
 * Room remains the source of truth for task state and byte progress.
 */
class DownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID)
            ?: return Result.failure(workDataOf(KEY_ERROR_CODE to "MISSING_TASK_ID"))

        setForeground(createForegroundInfo())
        val repository = DownloadRepository(
            AppDatabase.getInstance(applicationContext).downloadTaskDao()
        )
        val task = repository.claimQueuedForDownload(taskId)
            ?: repository.claimInterruptedForWorker(taskId)
            ?: return Result.success()

        val engine = DownloadEngineRegistry.get(task.engineType)
        if (engine == null) {
            repository.transition(
                task.id,
                DownloadStatus.FAILED,
                ENGINE_UNAVAILABLE,
                EngineErrorMapper.map(IllegalStateException(ENGINE_UNAVAILABLE)).userMessage
            )
            return Result.failure(workDataOf(KEY_ERROR_CODE to ENGINE_UNAVAILABLE))
        }

        DownloadLogStore.append(
            applicationContext,
            task.id,
            "任务开始执行：${task.engineType} / ${task.sourceType}"
        )
        return try {
            val downloadBlock: suspend () -> EngineResult = {
                engine.download(task) { progress ->
                    if (progress.phase == EnginePhase.MERGING) {
                        val current = repository.getTask(task.id)
                        if (current?.status == DownloadStatus.DOWNLOADING) {
                            repository.transition(task.id, DownloadStatus.MERGING)
                        }
                    }
                    repository.updateProgress(
                        task.id,
                        progress.downloadedBytes,
                        progress.totalBytes,
                        progress.bytesPerSecond,
                        progress.progressPercent
                    )
                    setProgress(
                        workDataOf(
                            KEY_PROGRESS to (repository.getTask(task.id)?.progress ?: 0f),
                            KEY_DOWNLOADED_BYTES to progress.downloadedBytes,
                            KEY_TOTAL_BYTES to (progress.totalBytes ?: -1L)
                        )
                    )
                }
            }

            val limit = AppSettingsStore(applicationContext)
                .youtubeSettings.first().maxConcurrentDownloads
            val result = YtDlpConcurrencyGate.withPermit(limit, downloadBlock)

            val current = repository.getTask(task.id)
            if (current != null && current.status in setOf(
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.MERGING
                )
            ) {
                if (result.requiresMerge && current.status == DownloadStatus.DOWNLOADING) {
                    repository.transition(task.id, DownloadStatus.MERGING)
                }
                // Engines publish media before returning (SAF or MediaStore on Android 10+).
                // A content:// result is already final and must never be copied a second time.
                val alreadyPublished = result.outputPath.startsWith("content://")
                val stagedFile = if (alreadyPublished) null else File(result.outputPath)
                val finalOutputPath = if (alreadyPublished) {
                    result.outputPath
                } else {
                    val selectedTree = AppSettingsStore(applicationContext).downloadTreeUri.first()
                    when {
                        !selectedTree.isNullOrBlank() -> SafDownloadStorage.copyIntoTree(
                            applicationContext,
                            Uri.parse(selectedTree),
                            stagedFile!!
                        ).toString()
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> MediaStoreDownloadStorage.copyIntoDownloads(
                            applicationContext,
                            stagedFile!!
                        ).toString()
                        else -> result.outputPath
                    }
                }
                // Complete the database row only if pause/cancel/delete has not won
                // the race while the output was being published.
                val completed = repository.completeIfActive(task.id, finalOutputPath)
                if (completed) {
                    val completionSettings = AppSettingsStore(applicationContext).youtubeSettings.first()
                    if (!completionSettings.incognito) {
                        DownloadLogStore.append(applicationContext, task.id, "任务已完成，文件已发布。")
                    }
                    if (!alreadyPublished && finalOutputPath != result.outputPath) stagedFile?.delete()
                    if (completionSettings.incognito) {
                        // YTDLnis-style incognito: keep the downloaded file but leave
                        // no task history entry or diagnostics log behind.
                        repository.delete(task.id)
                        DownloadLogStore.clear(applicationContext, task.id)
                    }
                    if (completionSettings.notifyOnCompletion && !completionSettings.incognito) {
                        notifyDownloadCompleted(task.id, task.title ?: "视频")
                    }
                } else {
                    deletePublishedOutput(finalOutputPath)
                    if (!alreadyPublished && finalOutputPath != result.outputPath) stagedFile?.delete()
                }
                val downloadDirectory = File(
                    applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir,
                    "downloads"
                )
                ResumableFileDownloader.cleanupTaskFiles(downloadDirectory, task.id)
            } else {
                // A pause/cancel/delete can race with the final engine callback. Never leave a
                // completed but untracked file behind when the user action wins that race.
                val downloadDirectory = File(
                    applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir,
                    "downloads"
                ).canonicalFile
                deletePublishedOutput(result.outputPath)
                ResumableFileDownloader.cleanupTaskFiles(downloadDirectory, task.id)
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            // Pausing preserves partial files; cancelling/deleting discards them.
            val current = repository.getTask(task.id)
            if (current == null || current.status == DownloadStatus.CANCELLED) {
                val downloadDirectory = File(
                    applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir,
                    "downloads"
                )
                ResumableFileDownloader.cleanupTaskFiles(downloadDirectory, task.id)
                if (current?.status == DownloadStatus.CANCELLED &&
                    AppSettingsStore(applicationContext).youtubeSettings.first().incognito
                ) {
                    repository.delete(task.id)
                    DownloadLogStore.clear(applicationContext, task.id)
                }
            }
            throw cancelled
        } catch (failure: Exception) {
            val cleanupEnabled = runCatching {
                AppSettingsStore(applicationContext).youtubeSettings.first().cleanupPartialFiles
            }.getOrDefault(false)
            if (cleanupEnabled) {
                val downloadDirectory = File(
                    applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir,
                    "downloads"
                )
                ResumableFileDownloader.cleanupTaskFiles(downloadDirectory, task.id)
            }

            val current = repository.getTask(task.id)
            if (current != null && current.status in setOf(
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.MERGING
                )
            ) {
                val mappedError = EngineErrorMapper.map(failure)
                SafeLog.e(
                    "DownloadWorker",
                    "Task execution failed: " + task.id + " [" + mappedError.code.name + "]",
                    failure
                )
                DownloadLogStore.append(
                    applicationContext,
                    task.id,
                    "任务失败 [${mappedError.code.name}]：${mappedError.userMessage} ${mappedError.diagnosticMessage}"
                )
                repository.transition(
                    task.id,
                    DownloadStatus.FAILED,
                    mappedError.code.name,
                    SafeLog.redact(mappedError.userMessage + " " + mappedError.diagnosticMessage)
                )
                val failureSettings = AppSettingsStore(applicationContext).youtubeSettings.first()
                if (failureSettings.incognito) {
                    repository.delete(task.id)
                    DownloadLogStore.clear(applicationContext, task.id)
                }
            }
            Result.failure(
                workDataOf(KEY_ERROR_CODE to failure.javaClass.simpleName.take(80))
            )
        }
    }

    private fun deletePublishedOutput(path: String) {
        if (path.startsWith("content://")) {
            runCatching {
                applicationContext.contentResolver.delete(Uri.parse(path), null, null)
            }.onFailure {
                SafeLog.w("DownloadWorker", "Unable to remove an unpublished media file: " + it.javaClass.simpleName)
            }
            return
        }
        val downloadDirectory = File(
            applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir,
            "downloads"
        ).canonicalFile
        val output = File(path).canonicalFile
        if (output.path.startsWith(downloadDirectory.path + File.separator) && output.isFile) {
            output.delete()
        }
    }

    @SuppressLint("NotificationPermission")
    private fun notifyDownloadCompleted(taskId: String, title: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "download_completed"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "下载完成", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "下载任务完成提醒"
                    setShowBadge(false)
                }
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(applicationContext, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(applicationContext)
        }
        val notification = builder
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("下载完成")
            .setContentText(title.take(120).ifBlank { "视频已保存" })
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(taskId.hashCode(), notification) }
    }

    private fun createForegroundInfo(): ForegroundInfo {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "下载任务",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "显示正在执行的下载任务"
                    setShowBadge(false)
                }
            )
        }

        val notificationBuilder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(applicationContext, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(applicationContext)
        }
        val notification = notificationBuilder
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("正在处理下载任务")
            .setContentText("下载在后台运行")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_TASK_ID = "download_task_id"
        const val KEY_ERROR_CODE = "error_code"
        const val KEY_PROGRESS = "progress"
        const val KEY_DOWNLOADED_BYTES = "downloaded_bytes"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val ENGINE_UNAVAILABLE = "ENGINE_UNAVAILABLE"
        const val UNIQUE_WORK_PREFIX = "download-task-"
        private const val CHANNEL_ID = "download_tasks"
        private const val NOTIFICATION_ID = 4107
    }
}
