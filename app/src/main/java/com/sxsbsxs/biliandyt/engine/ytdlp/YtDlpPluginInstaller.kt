package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import java.io.File

/** Installs app-bundled yt-dlp plugins into app-private storage. */
object YtDlpPluginInstaller {
    @Volatile private var installedRoot: String? = null

    @Synchronized
    fun install(context: Context): List<File> {
        val appContext = context.applicationContext
        val root = File(appContext.filesDir, "ytdlp-plugin-roots")
        val rootPath = root.absolutePath
        if (installedRoot != rootPath || !root.isDirectory) {
            root.deleteRecursively()
            check(root.mkdirs()) { "无法创建 yt-dlp 插件目录" }
            appContext.assets.list("yt_dlp_plugins").orEmpty().forEach { plugin ->
                copyAssetTree(appContext, "yt_dlp_plugins/$plugin", File(root, plugin))
            }
            installedRoot = rootPath
        }
        return root.listFiles()
            ?.filter { it.isDirectory && File(it, "yt_dlp_plugins").isDirectory }
            .orEmpty()
    }

    private fun copyAssetTree(context: Context, assetPath: String, target: File) {
        val children = context.assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.let { if (!it.exists()) check(it.mkdirs()) }
            context.assets.open(assetPath).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            return
        }
        if (!target.exists()) check(target.mkdirs())
        children.forEach { child ->
            copyAssetTree(context, "$assetPath/$child", File(target, child))
        }
    }
}
