package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import android.system.Os
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * gdl：随 APK 分发的 Go 多连接 HTTP 下载器。
 *
 * yt-dlp 仅按可执行文件名识别外部下载器（curl/wget/aria2c/…），因此这里把
 * nativeLibraryDir 里的 libgdl.so 软链成 `curl`，由 CurlFD 驱动；
 * gdl 本身实现了 curl 的相关参数方言（-o/--header/--cookie/--continue-at/
 * --retry/--limit-rate/--proxy/--insecure/-V）。
 */
object GoDownloaderRuntime {
    private const val BINARY = "libgdl.so"
    private const val WRAPPER = "curl"
    private const val VERIFY_TIMEOUT_SECONDS = 15L

    @Volatile
    private var verifiedVersion: String? = null

    @Synchronized
    fun install(context: Context): File {
        val appContext = context.applicationContext
        val native = File(appContext.applicationInfo.nativeLibraryDir, BINARY)
        check(native.isFile && native.canExecute()) {
            "应用内置 Go 下载器缺失或不可执行，请安装包含当前设备 ABI 的完整 APK。"
        }
        val commandDirectory = File(appContext.filesDir, "bin").apply {
            if (!isDirectory) check(mkdirs()) { "无法创建命令目录" }
        }
        val wrapper = File(commandDirectory, WRAPPER)
        if (wrapper.exists() || isSymbolicLink(wrapper)) wrapper.delete()
        Os.symlink(native.absolutePath, wrapper.absolutePath)
        verify(wrapper)
        return wrapper
    }

    /** 真正执行一次 `-V`，让 yt-dlp 的可用性探测与用户看到的结果一致。 */
    @Synchronized
    fun verify(executable: File): String {
        verifiedVersion?.let { return it }
        val output = runCatching {
            val process = ProcessBuilder(executable.absolutePath, "-V")
                .redirectErrorStream(true)
                .start()
            val text = process.inputStream.bufferedReader().use { reader -> reader.readText() }
            if (!process.awaitExitCompat(VERIFY_TIMEOUT_SECONDS)) {
                process.destroyCompat(force = true)
                throw IllegalStateException("执行超时")
            }
            if (process.exitValue() != 0) {
                throw IllegalStateException("退出码 ${process.exitValue()}")
            }
            text
        }.getOrElse { failure ->
            throw IllegalStateException(
                "应用内置 Go 下载器无法运行：${failure.message}。请安装包含当前设备 ABI 的完整 APK。",
                failure
            )
        }
        val firstLine = output.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            ?: throw IllegalStateException("应用内置 Go 下载器没有输出")
        check(firstLine.startsWith("curl ")) {
            "应用内置 Go 下载器版本信息异常：${firstLine.take(120)}"
        }
        verifiedVersion = firstLine
        return firstLine
    }

    private fun isSymbolicLink(file: File): Boolean =
        runCatching { Os.readlink(file.absolutePath); true }.getOrDefault(false)
}
