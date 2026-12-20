package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import com.chaquo.python.Python

/** Installs the compatibility adapter into the embedded yt-dlp-android runner module. */
object YtDlpRunnerPatcher {
    @Volatile private var installed = false
    @Volatile var runtimeVersion: String = "未知"
        private set

    @Synchronized
    fun install(context: Context, python: Python) {
        if (installed) return
        val source = context.applicationContext.assets.open("ytdlp_runner_patch.py")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        require(source.contains("APP_YTDLP_RUNNER_PATCH_VERSION = 5")) {
            "yt-dlp runner patch asset is invalid"
        }
        // Put an independently verified app-private wheel override ahead of the bundled
        // AAR packages before importing the runner or yt_dlp modules.
        YtDlpRuntimeUpdater.activate(context.applicationContext, python)
        val runner = python.getModule("ytdlp_runner")
        python.getModule("builtins").callAttr("exec", source, runner.get("__dict__"))
        check(runner.get("APP_YTDLP_RUNNER_PATCH_VERSION")?.toString() == "5") {
            "yt-dlp runner patch was not installed"
        }
        runtimeVersion = runCatching {
            python.getModule("yt_dlp.version").get("__version__")?.toString() ?: "未知"
        }.getOrDefault("未知")
        installed = true
    }
}
