package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import java.io.File

/**
 * Locates the ABI-matched QuickJS-NG executable packaged in the APK's native library
 * directory. It is passed explicitly to yt-dlp so the EJS challenge solver does not
 * depend on a device-wide Deno or Node installation.
 */
object YtDlpJavaScriptRuntime {
    private const val EXECUTABLE_NAME = "libqjs.so"

    fun quickJsPath(context: Context): String {
        val nativeDirectory = context.applicationContext.applicationInfo.nativeLibraryDir
            ?.takeIf(String::isNotBlank)
            ?: throw IllegalStateException(
                "无法找到应用的原生库目录，YouTube JavaScript 验证环境不可用。请重新安装完整 APK。"
            )
        val executable = File(nativeDirectory, EXECUTABLE_NAME)
        check(executable.isFile && executable.canRead() && executable.canExecute()) {
            "应用内置的 QuickJS-NG 运行时缺失或不可执行。请安装包含 arm64-v8a 或 x86_64 运行时的完整 APK。"
        }
        return executable.absolutePath
    }

    fun pythonOptions(path: String): Map<String, Any> =
        mapOf("quickjs" to mapOf("path" to path))

    fun commandArgument(path: String): String = "quickjs:$path"
}
