package com.sxsbsxs.biliandyt

import android.app.Application
import com.sxsbsxs.biliandyt.engine.DownloadEngineRegistry
import com.sxsbsxs.biliandyt.engine.bilibili.BiliDownloadEngine
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpDownloadEngine
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import com.sxsbsxs.biliandyt.security.CookieVault

class BiliAndYtApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val cookieVault = CookieVault(this)
        DownloadEngineRegistry.register(BiliDownloadEngine(this, cookieVault))
        runCatching { YtDlp.init(this) }
        DownloadEngineRegistry.register(YtDlpDownloadEngine(this, cookieVault))
    }
}
