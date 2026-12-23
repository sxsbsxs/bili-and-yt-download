package com.sxsbsxs.biliandyt

import android.app.Application
import android.os.Build
import android.util.Log
import androidx.work.Configuration
import com.sxsbsxs.biliandyt.engine.DownloadEngineRegistry
import com.sxsbsxs.biliandyt.engine.bilibili.BiliDownloadEngine
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpDownloadEngine
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpRunnerPatcher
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
        // The dedicated WebView process must initialize its data-directory suffix
        // before any WebView/Chromium runtime is touched. Keep download engines,
        // Python and token services in the default app process only.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            Application.getProcessName().endsWith(":incognito_process")
        ) return

        val cookieVault = CookieVault(this)
        DownloadEngineRegistry.register(BiliDownloadEngine(this, cookieVault))
        runCatching { YtDlp.init(this) }
            .onSuccess {
                ytDlpInitializationError = null
                runCatching {
                    YtDlpRunnerPatcher.install(this, Python.getInstance())
                    if (WebPoTokenMinter.supportsWebView) {
                        WebPoTokenMinter.initialize(this)
                        WebPoTokenServer.start()
                        WebPoTokenServer.exposeToPython(Python.getInstance())
                    }
                }.onFailure { failure ->
                    Log.e(TAG, "yt-dlp embedded runner patch failed", failure)
                    ytDlpInitializationError = "yt-dlp 运行器适配失败：" + (failure.message ?: failure.javaClass.simpleName)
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
        private const val MAX_DOWNLOAD_WORKERS = 10
    }
}
