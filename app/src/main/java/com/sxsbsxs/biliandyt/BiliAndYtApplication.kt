package com.sxsbsxs.biliandyt

import android.app.Application
import androidx.work.Configuration
import com.sxsbsxs.biliandyt.engine.DownloadEngineRegistry
import com.sxsbsxs.biliandyt.engine.bilibili.BiliDownloadEngine
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpDownloadEngine
import com.sxsbsxs.biliandyt.security.CookieVault
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import java.util.concurrent.Executors

class BiliAndYtApplication : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            // Match the app's selectable YouTube task limit (1..8) instead of WorkManager's
            // smaller default worker pool, which would silently cap the setting.
            .setExecutor(Executors.newFixedThreadPool(MAX_DOWNLOAD_WORKERS))
            .setMaxSchedulerLimit(MAX_DOWNLOAD_WORKERS * 2)
            .build()

    override fun onCreate() {
        super.onCreate()
        val cookieVault = CookieVault(this)
        DownloadEngineRegistry.register(BiliDownloadEngine(this, cookieVault))
        runCatching { YtDlp.init(this) }
        DownloadEngineRegistry.register(YtDlpDownloadEngine(this, cookieVault))
    }

    private companion object {
        const val MAX_DOWNLOAD_WORKERS = 8
    }
}
