package com.sxsbsxs.biliandyt.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sxsbsxs.biliandyt.data.db.AppDatabase
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.data.subscriptions.ObserveSource
import com.sxsbsxs.biliandyt.data.subscriptions.ObserveSourceLogic
import com.sxsbsxs.biliandyt.data.subscriptions.ObserveSourceStore
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.DownloadManager
import com.sxsbsxs.biliandyt.engine.bilibili.BiliLinkParser
import com.sxsbsxs.biliandyt.engine.ytdlp.ObserveSourceChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class ObserveSourcesWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val store = ObserveSourceStore(applicationContext)
        val targets = store.load().filter { it.enabled }.take(MAX_SOURCES_PER_RUN)
        if (targets.isEmpty()) return@withContext Result.success()

        val checker = ObserveSourceChecker(applicationContext)
        val repository = DownloadRepository(AppDatabase.getInstance(applicationContext).downloadTaskDao())
        val manager = DownloadManager(applicationContext, repository)
        val defaultQuality = AppSettingsStore(applicationContext).defaultQuality.first()

        val updates = mutableMapOf<String, ObserveSource>()
        var checked = 0
        var autoQueued = 0
        for (source in targets) {
            runCatching {
                val info = checker.fetchLatest(source.url, limit = 30)
                val entries = info.entries
                val currentIds = entries.map { it.id }.filter(String::isNotBlank)
                val now = System.currentTimeMillis()
                val title = source.title.ifBlank { info.title.take(60) }
                if (source.knownIds.isEmpty()) {
                    updates[source.id] = source.copy(title = title, knownIds = currentIds.take(500), lastCheckedAt = now)
                } else {
                    val newIds = ObserveSourceLogic.findNewIds(source.knownIds, currentIds).toSet()
                    val newEntries = entries.filter { it.id in newIds }
                    var queuedHere = 0
                    if (source.autoDownload) {
                        newEntries.map { it.webpageUrl }.distinct().take(20).forEach { url ->
                            val selector = if (source.audioOnly && !BiliLinkParser.isBilibiliUrl(url)) {
                                "audio:bestaudio"
                            } else null
                            runCatching { manager.enqueueAll(url, defaultQuality, selector, null).size }
                                .onSuccess { queuedHere += it }
                        }
                    }
                    checked++
                    autoQueued += queuedHere
                    updates[source.id] = source.copy(
                        title = title,
                        knownIds = ObserveSourceLogic.mergeKnownIds(source.knownIds, currentIds),
                        lastCheckedAt = now,
                        lastNewCount = newIds.size
                    )
                }
            }
        }
        if (updates.isNotEmpty()) {
            store.update { latest -> latest.map { updates[it.id] ?: it } }
        }
        val prefs = applicationContext.getSharedPreferences("observe_prefs", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong("last_bg_run_at", now)
            .putString("last_bg_summary", "后台检查完成 · 新入队 $autoQueued 条")
            .apply()
        Result.success()
    }

    private companion object {
        const val MAX_SOURCES_PER_RUN = 20
    }
}

object ObserveSourceScheduler {
    private const val UNIQUE_WORK = "observe_sources_periodic"
    private const val PREFS = "observe_prefs"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("bg_enabled", false)

    fun intervalHours(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("interval_hours", 24).coerceIn(6, 24)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("bg_enabled", enabled).apply()
        sync(context)
    }

    fun setIntervalHours(context: Context, hours: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("interval_hours", hours.coerceIn(6, 24)).apply()
        sync(context)
    }

    fun sync(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!isEnabled(context)) {
            workManager.cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<ObserveSourcesWorker>(
            intervalHours(context).toLong(), TimeUnit.HOURS
        ).setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        ).build()
        workManager.enqueueUniquePeriodicWork(UNIQUE_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
