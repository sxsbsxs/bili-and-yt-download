package com.sxsbsxs.biliandyt.diagnostics

import android.content.Context
import com.sxsbsxs.biliandyt.security.SafeLog
import java.io.File

/**
 * Per-task download log kept in app-private storage. Lines are redacted before
 * they are persisted so a shared log cannot leak cookies or signed URLs.
 */
object DownloadLogStore {
    private const val MAX_FILE_BYTES = 256 * 1024
    private const val MAX_LINE_CHARS = 400

    fun logFile(context: Context, taskId: String): File =
        File(File(context.applicationContext.filesDir, "logs"), "$taskId.log")

    @Synchronized
    fun append(context: Context, taskId: String, line: String) {
        val sanitized = sanitize(line)
        if (sanitized.isBlank()) return
        runCatching {
            val file = logFile(context, taskId)
            file.parentFile?.mkdirs()
            if (file.length() > MAX_FILE_BYTES) {
                val tail = file.readText().takeLast(MAX_FILE_BYTES / 2)
                file.writeText(tail)
            }
            file.appendText(sanitized + "\n")
        }
    }

    fun sanitize(line: String): String = SafeLog.redact(line)
        .replace(Regex("""https?://\S+"""), "[URL]")
        .replace(Regex("""[\r\n]+"""), " ")
        .trim()
        .take(MAX_LINE_CHARS)

    fun read(context: Context, taskId: String): String =
        runCatching { logFile(context, taskId).takeIf { it.isFile }?.readText().orEmpty() }
            .getOrDefault("")

    fun hasLog(context: Context, taskId: String): Boolean =
        runCatching { logFile(context, taskId).let { it.isFile && it.length() > 0L } }
            .getOrDefault(false)

    fun clear(context: Context, taskId: String) {
        runCatching { logFile(context, taskId).delete() }
    }
}
