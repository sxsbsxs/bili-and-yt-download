package com.sxsbsxs.biliandyt.engine

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sxsbsxs.biliandyt.data.model.*
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.domain.media.MediaMetadata
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpBatchProbeResult
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpBatchSelection
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpFormatChoices
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpProbeOptions
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistEntry
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.bilibili.BiliLinkParser
import com.sxsbsxs.biliandyt.engine.bilibili.BiliMediaInfo
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliCollectionEntry
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliQualityCatalog
import com.sxsbsxs.biliandyt.worker.DownloadWorker
import com.sxsbsxs.biliandyt.diagnostics.DownloadLogStore
import kotlinx.coroutines.flow.first
import java.io.File
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Engine-independent task façade. WorkManager owns execution lifetime; Room owns task state.
 * Concrete engines are registered separately and are never selected by this class.
 */
class DownloadManager(
    context: Context,
    private val repository: DownloadRepository
) {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)
    private val settingsStore = AppSettingsStore(appContext)

    suspend fun registerEngine(engine: DownloadEngine) {
        DownloadEngineRegistry.register(engine)
        for (task in repository.getQueuedTasks().filter { it.engineType == engine.engineType }) {
            schedule(task.id)
        }
    }

    /** Compatibility API for callers that submit exactly one URL. */
    suspend fun enqueue(input: String): DownloadTask {
        val links = LinkInputParser.extractUrls(input)
        require(links.size == 1) {
            "识别到 " + links.size + " 条链接；请使用批量入口，避免静默丢弃其他链接。"
        }
        return enqueueAll(links.single()).single()
    }

    /** Every extracted link is persisted and scheduled as an independent task. */
    suspend fun enqueueAll(
        input: String,
        quality: String? = null,
        formatSelector: String? = null,
        mediaMetadata: MediaMetadata? = null,
        audioOnly: Boolean = false
    ): List<DownloadTask> {
        val links = LinkInputParser.extractUrls(input)
        require(links.isNotEmpty()) {
            "没有识别到有效链接。请粘贴视频网址、B站分享文字、BV号或av号。"
        }
        if (formatSelector != null) {
            require(formatSelector.length <= 256 &&
                formatSelector.matches(Regex("(audio:)?[A-Za-z0-9._-]{1,64}(\\+[A-Za-z0-9._-]{1,64})?"))) {
                "媒体格式选择器无效"
            }
            require(links.size == 1) { "单个视频的格式选择不能用于批量链接。" }
            require(YtDlpProbeOptions.isSafeHttpUrl(links.single())) {
                "格式选择只允许有效的 HTTP 或 HTTPS 媒体地址。"
            }
            require(!BiliLinkParser.isBilibiliUrl(links.single())) {
                "Bilibili 格式仍应使用 B站原生解析器。"
            }
        }
        if (mediaMetadata != null) {
            require(links.size == 1) { "实时媒体信息不能应用到批量链接。" }
            require(YtDlpProbeOptions.isSafeHttpUrl(links.single())) {
                "媒体解析结果只允许应用于有效的 HTTP 或 HTTPS 地址。"
            }
            require(!BiliLinkParser.isBilibiliUrl(links.single())) {
                "Bilibili 媒体必须使用 B站原生解析器。"
            }
            require(YtDlpProbeOptions.isSafeHttpUrl(mediaMetadata.webpageUrl)) {
                "媒体解析结果中的源地址无效。"
            }
            if (formatSelector != null) {
                require(YtDlpFormatChoices.from(mediaMetadata.formats).any { it.selector == formatSelector }) {
                    "所选格式不属于本次解析结果，请重新解析视频。"
                }
            }
        }
        if (audioOnly) {
            require(links.size == 1) { "仅音频选择不能用于批量链接。" }
            require(mediaMetadata == null) { "仅音频任务不能应用视频格式解析结果。" }
            if (formatSelector != null) {
                require(formatSelector.startsWith("audio:")) { "仅音频任务只能使用音频格式选择器。" }
            }
        }
        val tasks = links.map { newTask(it, quality, formatSelector, mediaMetadata, audioOnly) }
        repository.createAll(tasks)
        for (task in tasks) schedule(task.id)
        return tasks
    }

    /**
     * Enqueues selected multi-link results and seeds task rows with the metadata already fetched.
     * Bilibili URLs remain on their native engine and are never passed through yt-dlp.
     */
    suspend fun enqueueParsedBatch(
        selectedUrls: List<String>,
        parsedResults: List<YtDlpBatchProbeResult>,
        quality: String = "BEST"
    ): List<DownloadTask> {
        val urls = selectedUrls.distinct()
        require(urls.isNotEmpty()) { "请至少选择一条解析成功的链接。" }
        require(urls.size <= 100) { "一次最多加入 100 条任务，请分批处理。" }

        val successfulResults = YtDlpBatchSelection.successfulFor(urls, parsedResults)
            .associateBy { it.sourceUrl }
        val tasks = urls.map { sourceUrl ->
            if (BiliLinkParser.isBilibiliUrl(sourceUrl)) {
                newTask(sourceUrl, quality, null, null)
            } else {
                require(YtDlpProbeOptions.isSafeHttpUrl(sourceUrl)) {
                    "批量任务包含无效或不安全的链接。"
                }
                val media = successfulResults[sourceUrl]?.media
                    ?: throw IllegalArgumentException("链接尚未成功解析，不能加入队列：$sourceUrl")
                require(YtDlpProbeOptions.isSafeHttpUrl(media.webpageUrl)) {
                    "媒体解析结果中的源地址无效。"
                }
                newTask(sourceUrl, quality, null, media)
            }
        }

        repository.createAll(tasks)
        for (task in tasks) schedule(task.id)
        return tasks
    }

    suspend fun enqueueYoutubePlaylist(
        entries: List<YtDlpPlaylistEntry>,
        quality: String? = null
    ): List<DownloadTask> {
        require(entries.isNotEmpty()) { "请至少选择一条播放列表视频。" }
        val uniqueEntries = entries.distinctBy { it.id }
        require(uniqueEntries.size <= 500) { "一次最多加入 500 条播放列表任务，请分批选择。" }
        val now = System.currentTimeMillis()
        val tasks = uniqueEntries.map { entry ->
            require(YtDlpProbeOptions.isSafeHttpUrl(entry.webpageUrl)) {
                "播放列表包含无效或不安全的视频地址。"
            }
            require(entry.id.length <= 220 && entry.id.matches(Regex("[A-Za-z0-9._:-]{1,220}"))) {
                "播放列表包含无效的视频标识。"
            }
            DownloadTask(
                id = UUID.randomUUID().toString(),
                sourceUrl = entry.webpageUrl,
                normalizedUrl = entry.webpageUrl,
                title = entry.title,
                coverUrl = entry.thumbnailUrl,
                uploader = entry.uploader,
                sourceType = if (YtDlpProbeOptions.isYoutubeUrl(entry.webpageUrl)) {
                    SourceType.YOUTUBE
                } else {
                    SourceType.OTHER
                },
                engineType = EngineType.YT_DLP,
                status = DownloadStatus.QUEUED,
                quality = quality,
                format = entry.formatSelector,
                createdAt = now,
                updatedAt = now
            )
        }
        repository.createAll(tasks)
        for (task in tasks) schedule(task.id)
        return tasks
    }

    suspend fun enqueueBilibiliPages(
        urls: List<String>,
        quality: String,
        mediaInfo: BiliMediaInfo
    ): List<DownloadTask> {
        require(urls.isNotEmpty()) { "请至少选择一个B站分P。" }
        val links = urls.flatMap { LinkInputParser.extractUrls(it) }
            .distinctBy { identityForBatch(it) }
        require(links.isNotEmpty() && links.size <= 100) { "B站分P列表无效或超过单次任务上限。" }
        require(links.all(BiliLinkParser::isBilibiliUrl)) { "分P列表包含非B站链接。" }
        val selectedQn = quality.toIntOrNull()
            ?: BiliQualityCatalog.fromSelection(quality)?.qn
            ?: throw IllegalArgumentException("B站画质选择无效，请重新解析视频。")
        require(mediaInfo.qualities.any { it.qn == selectedQn }) {
            "该画质不属于本次B站解析结果，请重新解析视频。"
        }
        val tasks = links.map { link ->
            val linkedBvid = Regex("BV[0-9A-Za-z]{10}").find(link)?.value
            val linkedAid = Regex("(?i)(?:/av|[?&]aid=)(\\d+)").find(link)?.groupValues?.get(1)?.toLongOrNull()
            require(
                (linkedBvid != null && linkedBvid.equals(mediaInfo.bvid, ignoreCase = true)) ||
                    (linkedAid != null && linkedAid == mediaInfo.aid)
            ) {
                "所选分P链接与本次B站视频信息不匹配，请重新解析。"
            }
            val pageNumber = runCatching {
                URI(link).rawQuery.orEmpty().split("&")
                    .firstOrNull { it.substringBefore("=") == "p" }
                    ?.substringAfter("=", "")?.toIntOrNull()
            }.getOrNull() ?: 1
            val page = mediaInfo.pages.firstOrNull { it.page == pageNumber }
                ?: throw IllegalArgumentException("所选分P P$pageNumber 已不在当前解析结果中，请重新解析。")
            val displayTitle = if (mediaInfo.pages.size > 1) {
                "${mediaInfo.title} - P${page.page} ${page.part}".trim()
            } else mediaInfo.title
            newTask(link, quality, null, null).copy(
                title = displayTitle,
                coverUrl = mediaInfo.coverUrl,
                uploader = mediaInfo.uploader,
                quality = normalizeBilibiliQuality(quality)
            )
        }
        return persistAndSchedule(tasks)
    }

    suspend fun enqueueBilibiliCollection(
        entries: List<BiliCollectionEntry>,
        quality: String,
        uploader: String?
    ): List<DownloadTask> {
        require(entries.isNotEmpty()) { "请至少选择一条B站合集视频。" }
        val unique = entries.distinctBy { it.aid }
        val normalizedQuality = normalizeBilibiliQuality(quality)
        val expanded = unique.flatMap { entry ->
            val bvid = entry.bvid?.takeIf(String::isNotBlank)
            if (bvid != null) {
                require(bvid.matches(Regex("BV[0-9A-Za-z]{10}"))) {
                    "合集包含无效的B站BV号。"
                }
            }
            (1..entry.pageCount.coerceAtLeast(1)).map { page ->
                val videoId = bvid ?: "av${entry.aid}"
                val url = buildString {
                    append("https://www.bilibili.com/video/")
                    append(videoId)
                    if (page > 1) append("?p=$page")
                }
                val displayTitle = if (entry.pageCount > 1) {
                    "${entry.title} - P$page"
                } else {
                    entry.title
                }
                Triple(entry, url, displayTitle)
            }
        }
        require(expanded.isNotEmpty()) { "B站合集没有可下载的视频。" }
        require(expanded.size <= 500) {
            "所选合集展开后超过500个下载任务，请减少勾选范围后分批下载。"
        }
        val now = System.currentTimeMillis()
        val tasks = expanded.map { (entry, url, displayTitle) ->
            DownloadTask(
                id = UUID.randomUUID().toString(),
                sourceUrl = url,
                normalizedUrl = url,
                title = displayTitle,
                coverUrl = entry.cover,
                uploader = uploader,
                sourceType = SourceType.BILIBILI,
                engineType = EngineType.BILIBILI_NATIVE,
                status = DownloadStatus.QUEUED,
                quality = normalizedQuality,
                createdAt = now,
                updatedAt = now
            )
        }
        return persistAndSchedule(tasks)
    }

    private suspend fun persistAndSchedule(tasks: List<DownloadTask>): List<DownloadTask> {
        require(tasks.isNotEmpty()) { "没有可加入队列的任务。" }
        repository.createAll(tasks)
        for (task in tasks) schedule(task.id)
        return tasks
    }

    private fun normalizeBilibiliQuality(value: String?): String? {
        if (value.isNullOrBlank()) return value
        val qn = value.toIntOrNull() ?: return value
        return BiliQualityCatalog.fromQn(qn)?.label ?: value
    }

    private fun identityForBatch(url: String): String =
        LinkInputParser.extractUrls(url).firstOrNull() ?: url

    private fun newTask(
        normalized: String,
        quality: String?,
        formatSelector: String?,
        mediaMetadata: MediaMetadata?,
        audioOnly: Boolean = false
    ): DownloadTask {
        val host = runCatching { URI(normalized).host.orEmpty().lowercase() }.getOrDefault("")
        val source = when {
            BiliLinkParser.isBilibiliUrl(normalized) -> SourceType.BILIBILI
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ->
                SourceType.YOUTUBE
            else -> SourceType.OTHER
        }
        val selectedFormat = mediaMetadata?.let { metadata ->
            YtDlpFormatChoices.from(metadata.formats).firstOrNull { it.selector == formatSelector }
        }
        val selectedCodec = selectedFormat?.primaryFormat?.let { selected ->
            listOfNotNull(selected.videoCodec, selected.audioCodec).joinToString(" + ")
                .takeIf(String::isNotBlank)
        }
        val now = System.currentTimeMillis()
        return DownloadTask(
            id = UUID.randomUUID().toString(),
            sourceUrl = normalized,
            normalizedUrl = normalized,
            title = mediaMetadata?.title,
            coverUrl = mediaMetadata?.thumbnailUrl,
            uploader = mediaMetadata?.uploader,
            sourceType = source,
            engineType = if (source == SourceType.BILIBILI) EngineType.BILIBILI_NATIVE else EngineType.YT_DLP,
            status = DownloadStatus.QUEUED,
            quality = selectedFormat?.primaryFormat?.height?.let { "${it}P" }
                ?: if (source == SourceType.BILIBILI) normalizeBilibiliQuality(quality) else quality,
            format = formatSelector ?: if (audioOnly) "audio:bestaudio" else null,
            codec = selectedCodec,
            createdAt = now,
            updatedAt = now
        )
    }

    suspend fun pause(id: String) {
        repository.transition(id, DownloadStatus.PAUSED)
        workManager.cancelUniqueWork(workName(id))
    }

    suspend fun resume(id: String) {
        repository.transition(id, DownloadStatus.QUEUED)
        repository.updateScheduledAt(id, null)
        schedule(id)
    }

    suspend fun cancel(id: String) {
        repository.transition(id, DownloadStatus.CANCELLED)
        workManager.cancelUniqueWork(workName(id))
    }

    suspend fun retry(id: String) {
        repository.transition(id, DownloadStatus.QUEUED)
        repository.updateScheduledAt(id, null)
        schedule(id)
    }

    /** Schedules a queued or paused task to start at an absolute time in the future. */
    suspend fun scheduleAt(id: String, atMillis: Long) {
        val task = repository.getTask(id) ?: throw IllegalArgumentException("找不到要定时的任务")
        require(atMillis >= System.currentTimeMillis()) { "定时时间必须晚于当前时间。" }
        if (task.status == DownloadStatus.PAUSED) {
            repository.transition(id, DownloadStatus.QUEUED)
        } else {
            require(task.status == DownloadStatus.QUEUED) { "只有等待中或已暂停的任务可以定时开始。" }
        }
        repository.updateScheduledAt(id, atMillis)
        workManager.cancelUniqueWork(workName(id))
        schedule(id, ExistingWorkPolicy.REPLACE)
    }

    /** Clears a pending schedule and starts a queued/paused task immediately. */
    suspend fun startNow(id: String) {
        val task = repository.getTask(id) ?: throw IllegalArgumentException("找不到要开始的任务")
        if (task.status == DownloadStatus.PAUSED) {
            repository.transition(id, DownloadStatus.QUEUED)
        } else {
            require(task.status == DownloadStatus.QUEUED) { "只有等待中或已暂停的任务可以立即开始。" }
        }
        repository.updateScheduledAt(id, null)
        workManager.cancelUniqueWork(workName(id))
        schedule(id, ExistingWorkPolicy.REPLACE)
    }

    suspend fun delete(id: String, deleteOutputFile: Boolean) {
        val task = repository.getTask(id) ?: return
        workManager.cancelUniqueWork(workName(id))
        if (task.status !in setOf(DownloadStatus.COMPLETED, DownloadStatus.CANCELLED)) {
            repository.transition(id, DownloadStatus.CANCELLED)
        }
        if (deleteOutputFile && !task.outputPath.isNullOrBlank()) {
            val output = task.outputPath
            if (output.startsWith("content://", ignoreCase = true)) {
                val uri = Uri.parse(output)
                try {
                    appContext.contentResolver.delete(uri, null, null)
                } catch (failure: Exception) {
                    throw IllegalStateException("无法删除公共媒体库或所选目录中的文件，请检查目录授权。", failure)
                }
            } else {
                val downloadDirectory = File(
                    appContext.getExternalFilesDir(null) ?: appContext.filesDir,
                    "downloads"
                ).canonicalFile
                val file = File(output).canonicalFile
                require(file.path.startsWith(downloadDirectory.path + File.separator)) {
                    "下载文件路径不在应用管理的下载目录内，已拒绝删除。"
                }
                if (file.exists() && (!file.isFile || !file.delete())) {
                    throw IllegalStateException("无法删除下载文件")
                }
            }
        }
        repository.delete(id)
        DownloadLogStore.clear(appContext, id)
        // The task row is deleted unconditionally, so stale partial files can never be
        // resumed. Clean them even if the worker had not yet acknowledged cancellation.
        val directory = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "downloads")
        ResumableFileDownloader.cleanupTaskFiles(directory, id)
    }

    /**
     * WorkManager persists its own work graph. Do not blindly rewrite DOWNLOADING rows on every
     * Activity launch: a still-running worker could otherwise lose its state underneath it.
     * Interrupted workers are reclaimed atomically by DownloadWorker when WorkManager retries.
     */
    suspend fun recoverAfterProcessStart() {
        for (task in repository.getQueuedTasks()) schedule(task.id)
    }

    suspend fun refreshQueuedNetworkConstraints() {
        for (task in repository.getQueuedTasks()) {
            schedule(task.id, ExistingWorkPolicy.REPLACE)
        }
    }

    /**
     * Remove partial files from terminal tasks and orphan partials older than seven days.
     * Queued, active, merging, and paused tasks are protected to preserve resume data.
     */
    suspend fun cleanupTemporaryFiles(staleAfterMillis: Long = 7L * 24 * 60 * 60 * 1000): Int {
        require(staleAfterMillis >= 24L * 60 * 60 * 1000) {
            "临时文件保留期限不能少于一天。"
        }
        val directory = File(
            appContext.getExternalFilesDir(null) ?: appContext.filesDir,
            "downloads"
        )
        if (!directory.isDirectory) return 0

        val tasks = repository.observeTasks().first()
        val tasksById = tasks.associateBy { it.id }
        val protectedStatuses = setOf(
            DownloadStatus.PENDING,
            DownloadStatus.FETCHING_INFO,
            DownloadStatus.READY,
            DownloadStatus.QUEUED,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PAUSED,
            DownloadStatus.MERGING
        )
        val protectedIds = tasks.filter { it.status in protectedStatuses }.mapTo(mutableSetOf()) { it.id }
        var deleted = 0

        tasks.filter {
            it.status in setOf(DownloadStatus.FAILED, DownloadStatus.CANCELLED, DownloadStatus.COMPLETED)
        }.forEach { task ->
            val before = directory.listFiles().orEmpty().count { isTaskPartialFile(it, task.id) }
            ResumableFileDownloader.cleanupTaskFiles(directory, task.id)
            val after = directory.listFiles().orEmpty().count { isTaskPartialFile(it, task.id) }
            deleted += (before - after).coerceAtLeast(0)
        }

        val staleBefore = System.currentTimeMillis() - staleAfterMillis
        directory.listFiles().orEmpty().forEach { file ->
            if (!file.isFile || !isTemporaryPartial(file) || file.lastModified() >= staleBefore) return@forEach
            val idPrefix = file.name.take(36).takeIf {
                it.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
            }
            if (idPrefix != null) {
                if (idPrefix in protectedIds) return@forEach
                val task = tasksById[idPrefix]
                if (task != null && task.status !in setOf(
                        DownloadStatus.FAILED,
                        DownloadStatus.CANCELLED,
                        DownloadStatus.COMPLETED
                    )
                ) return@forEach
            }
            if (file.delete()) deleted++
        }
        return deleted
    }

    private fun isTaskPartialFile(file: File, taskId: String): Boolean =
        (file.name.startsWith("$taskId.") || file.name.startsWith("$taskId-")) &&
            isTemporaryPartial(file)

    private fun isTemporaryPartial(file: File): Boolean =
        file.name.endsWith(".part") ||
            file.name.endsWith(".part.meta") ||
            file.name.endsWith(".part.meta.tmp") ||
            file.name.endsWith(".ytdl") ||
            file.name.endsWith(".ytdl.part") ||
            file.name.endsWith(".temp") ||
            file.name.endsWith(".temp.part") ||
            file.name.contains(".part-Frag", ignoreCase = true) ||
            file.name.contains(".range-") ||
            file.name.contains(".ranges.tmp")

    private suspend fun schedule(
        taskId: String,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP
    ) {
        val task = repository.getTask(taskId) ?: return
        val youtubeSettings = settingsStore.youtubeSettings.first()
        val networkType = if (youtubeSettings.wifiOnly || !youtubeSettings.meteredNetworks) {
            NetworkType.UNMETERED
        } else {
            NetworkType.CONNECTED
        }

        val requestBuilder = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_TASK_ID to taskId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(networkType)
                    .build()
            )
            .addTag(TAG_DOWNLOAD)
            .addTag(workName(taskId))
        val delayMillis = task.scheduledAt?.minus(System.currentTimeMillis())?.coerceAtLeast(0L) ?: 0L
        if (delayMillis > 0L) requestBuilder.setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
        val request = requestBuilder.build()

        workManager.enqueueUniqueWork(
            workName(taskId),
            policy,
            request
        )
    }

    private fun workName(id: String) = DownloadWorker.UNIQUE_WORK_PREFIX + id

    private companion object {
        const val TAG_DOWNLOAD = "download-task"
    }
}
