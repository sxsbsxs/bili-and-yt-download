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

        val overrideActive = runCatching {
            YtDlpRuntimeUpdater.activate(context.applicationContext, python)
        }.getOrDefault(false)
        try {
            installPatch(source, python)
        } catch (overrideFailure: Exception) {
            if (!overrideActive) throw overrideFailure
            // A newer upstream wheel may change private runner APIs. Remove it and retry
            // against the bundled AAR so a bad component update cannot disable downloads.
            runCatching {
                YtDlpRuntimeUpdater.rollbackActivation(context.applicationContext, python)
            }.onFailure { overrideFailure.addSuppressed(it) }
            try {
                installPatch(source, python)
            } catch (bundledFailure: Exception) {
                bundledFailure.addSuppressed(overrideFailure)
                throw bundledFailure
            }
        }
        installed = true
    }

    private fun installPatch(source: String, python: Python) {
        val runner = python.getModule("ytdlp_runner")
        python.getModule("builtins").callAttr("exec", source, runner.get("__dict__"))
        check(runner.get("APP_YTDLP_RUNNER_PATCH_VERSION")?.toString() == "5") {
            "yt-dlp runner patch was not installed"
        }
        runtimeVersion = runCatching {
            python.getModule("yt_dlp.version").get("__version__")?.toString() ?: "未知"
        }.getOrDefault("未知")
    }
}
