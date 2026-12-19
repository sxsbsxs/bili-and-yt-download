package com.sxsbsxs.biliandyt

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.sxsbsxs.biliandyt.engine.DownloadEngineRegistry
import com.sxsbsxs.biliandyt.engine.bilibili.BiliDownloadEngine
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpDownloadEngine
import com.sxsbsxs.biliandyt.engine.ytdlp.potoken.WebPoTokenMinter
import com.sxsbsxs.biliandyt.engine.ytdlp.potoken.WebPoTokenServer
import com.sxsbsxs.biliandyt.security.CookieVault
import com.chaquo.python.Python
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import java.util.concurrent.Executors

class BiliAndYtApplication : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setExecutor(Executors.newFixedThreadPool(MAX_DOWNLOAD_WORKERS))
            .setMaxSchedulerLimit(20)
            .build()

    override fun onCreate() {
        super.onCreate()
        val cookieVault = CookieVault(this)
        DownloadEngineRegistry.register(BiliDownloadEngine(this, cookieVault))
        runCatching { YtDlp.init(this) }
            .onSuccess {
                ytDlpInitializationError = null
                runCatching {
                    if (WebPoTokenMinter.supportsWebView) {
                        WebPoTokenMinter.initialize(this)
                        WebPoTokenServer.start()
                        WebPoTokenServer.exposeToPython(Python.getInstance())
                    }
                }.onFailure { failure ->
                    Log.w(TAG, "YouTube PO Token provider bridge is unavailable", failure)
                }
            }
            .onFailure { failure ->
                ytDlpInitializationError = failure.message ?: failure.javaClass.simpleName
                Log.e(TAG, "yt-dlp runtime initialization failed", failure)
            }
        DownloadEngineRegistry.register(YtDlpDownloadEngine(this, cookieVault))
    }

    companion object {
        @Volatile
        var ytDlpInitializationError: String? = null
            private set

        private const val TAG = "BiliAndYtApplication"
        private const val MAX_DOWNLOAD_WORKERS = 8
    }
}
