package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import android.system.Os
import com.chaquo.python.Python
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/** Makes the bundled YTDLnis ffmpeg/ffprobe executables available to yt-dlp subprocesses. */
object YtDlpFfmpegRuntime {
    private const val FFMPEG_BINARY = "libffmpeg.so"
    private const val FFPROBE_BINARY = "libffprobe.so"
    private const val RESOURCE_BUNDLE = "libffmpeg.zip.so"
    private const val VERIFY_TIMEOUT_SECONDS = 15L

    @Volatile
    private var verifiedVersion: String? = null

    @Synchronized
    fun install(context: Context): File {
        val appContext = context.applicationContext
        val nativeDirectory = File(appContext.applicationInfo.nativeLibraryDir)
        val ffmpeg = File(nativeDirectory, FFMPEG_BINARY)
        val ffprobe = File(nativeDirectory, FFPROBE_BINARY)
        check(ffmpeg.isFile && ffmpeg.canExecute() && ffprobe.isFile && ffprobe.canExecute()) {
            "应用内置 FFmpeg/ffprobe 缺失或不可执行，请安装包含当前设备 ABI 的完整 APK。"
        }

        val resourceDirectory = File(appContext.noBackupFilesDir, "ffmpeg-runtime")
        val resourceBundle = File(nativeDirectory, RESOURCE_BUNDLE)
        check(resourceBundle.isFile) { "应用内置 FFmpeg 证书与字体资源缺失，请重新安装完整 APK。" }
        extractResources(resourceBundle, resourceDirectory)

        val commandDirectory = File(appContext.filesDir, "bin").apply {
            if (!isDirectory) check(mkdirs()) { "无法创建 FFmpeg 命令目录" }
        }
        link(ffmpeg, File(commandDirectory, "ffmpeg"))
        link(ffprobe, File(commandDirectory, "ffprobe"))

        val values = buildChildEnvironment(
            nativeDirectory = nativeDirectory,
            commandDirectory = commandDirectory,
            resourceDirectory = resourceDirectory,
            currentPath = System.getenv("PATH").orEmpty(),
            currentLdLibraryPath = System.getenv("LD_LIBRARY_PATH").orEmpty()
        )
        // Os.setenv changes the real process environment, so both the in-process
        // Python runtime and every child process spawned by yt-dlp see the paths.
        values.forEach { (key, value) ->
            runCatching { Os.setenv(key, value, true) }
            Python.getInstance().getModule("os").get("environ")
                ?.callAttr("__setitem__", key, value)
        }
        verify(ffmpeg)
        return ffmpeg
    }

    /** Runs the bundled ffmpeg once so a broken ABI/dependency fails with a precise reason. */
    @Synchronized
    fun verify(ffmpeg: File): String {
        verifiedVersion?.let { return it }
        val output = runCatching {
            val process = ProcessBuilder(ffmpeg.absolutePath, "-version")
                .redirectErrorStream(true)
                .start()
            val text = process.inputStream.bufferedReader().use { reader -> reader.readText() }
            if (!process.waitFor(VERIFY_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                throw IllegalStateException("执行超时")
            }
            if (process.exitValue() != 0) {
                throw IllegalStateException("退出码 ${process.exitValue()}")
            }
            text
        }.getOrElse { failure ->
            throw IllegalStateException(
                "应用内置 FFmpeg 无法运行：${failure.message}。请安装包含当前设备 ABI 的完整 APK。",
                failure
            )
        }
        check(output.contains("ffmpeg version")) {
            "应用内置 FFmpeg 输出异常：${output.take(200)}"
        }
        val version = output.lineSequence()
            .firstOrNull { it.startsWith("ffmpeg version") }
            ?.trim()
            ?: "ffmpeg version unknown"
        verifiedVersion = version
        return version
    }

    internal fun buildChildEnvironment(
        nativeDirectory: File,
        commandDirectory: File,
        resourceDirectory: File,
        currentPath: String,
        currentLdLibraryPath: String
    ): Map<String, String> = buildMap {
        put("PATH", prependPath(commandDirectory.absolutePath, currentPath))
        put("LD_LIBRARY_PATH", prependPath(nativeDirectory.absolutePath, currentLdLibraryPath))
        val certificate = File(resourceDirectory, "usr/etc/tls/cert.pem")
        if (certificate.isFile) put("SSL_CERT_FILE", certificate.absolutePath)
        val fonts = File(resourceDirectory, "usr/etc/fonts")
        if (fonts.isDirectory) put("FONTCONFIG_PATH", fonts.absolutePath)
    }

    private fun prependPath(directory: String, existing: String): String =
        (listOf(directory) + existing.split(File.pathSeparator))
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(File.pathSeparator)

    internal fun extractResources(bundle: File, targetDirectory: File) {
        val signature = "${bundle.length()}-${bundle.lastModified()}"
        val marker = File(targetDirectory, ".bundle-signature")
        if (marker.isFile && marker.readText() == signature &&
            File(targetDirectory, "usr/etc").isDirectory
        ) return

        targetDirectory.deleteRecursively()
        check(targetDirectory.mkdirs()) { "无法创建 FFmpeg 资源目录" }
        val canonicalRoot = targetDirectory.canonicalPath + File.separator
        ZipFile(bundle).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                val output = File(targetDirectory, entry.name)
                check(output.canonicalPath.startsWith(canonicalRoot)) {
                    "FFmpeg 资源包包含不安全路径"
                }
                if (entry.isDirectory) {
                    check(output.isDirectory || output.mkdirs()) { "无法解压 FFmpeg 资源目录" }
                } else {
                    check(output.parentFile?.isDirectory == true || output.parentFile?.mkdirs() == true) {
                        "无法创建 FFmpeg 资源父目录"
                    }
                    zip.getInputStream(entry).use { input ->
                        output.outputStream().use { outputStream -> input.copyTo(outputStream) }
                    }
                }
            }
        }
        marker.writeText(signature)
    }

    private fun link(target: File, command: File) {
        if (command.exists() || command.isSymbolicLink()) command.delete()
        Os.symlink(target.absolutePath, command.absolutePath)
    }

    private fun File.isSymbolicLink(): Boolean =
        runCatching { Os.readlink(absolutePath); true }.getOrDefault(false)
}
