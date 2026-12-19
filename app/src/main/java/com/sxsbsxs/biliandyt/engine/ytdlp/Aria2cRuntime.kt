package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import android.system.Os
import com.chaquo.python.Python
import java.io.File

/** Exposes the ABI-specific aria2c binary to yt-dlp subprocesses. */
object Aria2cRuntime {
    fun install(context: Context): File {
        val appContext = context.applicationContext
        val nativeBinary = File(appContext.applicationInfo.nativeLibraryDir, "libaria2c.so")
        check(nativeBinary.isFile && nativeBinary.canExecute()) {
            "当前 ABI 安装包没有可执行的 aria2c 原生文件"
        }

        val binDirectory = File(appContext.filesDir, "bin")
        if (!binDirectory.isDirectory) check(binDirectory.mkdirs())
        val command = File(binDirectory, "aria2c")
        if (command.exists() || command.isSymbolicLink()) command.delete()
        Os.symlink(nativeBinary.absolutePath, command.absolutePath)

        val environment = Python.getInstance().getModule("os").get("environ")
            ?: error("Python os.environ 不可用")
        val oldPath = runCatching { environment.get("PATH").toString() }
            .getOrDefault(System.getenv("PATH").orEmpty())
        val newPath = listOf(binDirectory.absolutePath, oldPath)
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(File.pathSeparator)
        environment.callAttr("__setitem__", "PATH", newPath)
        return command
    }

    private fun File.isSymbolicLink(): Boolean =
        runCatching { Os.readlink(absolutePath); true }.getOrDefault(false)
}
