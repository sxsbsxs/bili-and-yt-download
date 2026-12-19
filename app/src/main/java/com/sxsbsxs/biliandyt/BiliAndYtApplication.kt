package com.sxsbsxs.biliandyt

import android.app.Application
import com.sxsbsxs.biliandyt.engine.DownloadEngineRegistry
import com.sxsbsxs.biliandyt.engine.bilibili.BiliDownloadEngine
import com.sxsbsxs.biliandyt.security.CookieVault

class BiliAndYtApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DownloadEngineRegistry.register(
            BiliDownloadEngine(
                context = this,
                cookieVault = CookieVault(this)
            )
        )
    }
}
