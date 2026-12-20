package com.sxsbsxs.biliandyt.storage

import androidx.annotation.RequiresApi
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File

/** Publishes completed staged files to the public Downloads collection on Android 10+. */
object MediaStoreDownloadStorage {
    private const val DIRECTORY_NAME = "BiliAndYtDownload"

    fun copyIntoDownloads(context: Context, source: File, relativeDirectory: String? = null): Uri {
        require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "公共下载目录需要 Android 10 或更新版本。"
        }
        require(source.isFile && source.canRead() && source.length() > 0L) {
            "待保存的媒体文件不存在或为空。"
        }
        val resolver = context.contentResolver
        val subPath = relativeDirectory.orEmpty().replace('\\', '/')
            .split('/')
            .filter(String::isNotBlank)
            .onEach { segment ->
                require(segment != "." && segment != ".." && !segment.contains(':')) {
                    "保存目录包含无效路径片段。"
                }
            }
            .joinToString("/")
        val subdirectories = relativeDirectory.orEmpty().replace('\\', '/').split('/').filter(String::isNotBlank)
        require(subdirectories.all { it != "." && it != ".." && !it.contains(':') }) {
            "保存目录包含无效路径片段。"
        }
        val relativePath = Environment.DIRECTORY_DOWNLOADS + "/" + DIRECTORY_NAME + "/" +
            subdirectories.joinToString("/") + if (subdirectories.isEmpty()) "" else "/" +
            (if (subPath.isBlank()) "" else "$subPath/")
        val displayName = uniqueDisplayName(context, source.name, relativePath)
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(source.extension.lowercase())
            ?: "application/octet-stream"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("无法在公共下载目录创建文件。")
        try {
            val expected = source.length()
            val output = resolver.openOutputStream(target, "w")
                ?: throw IllegalStateException("无法写入公共下载目录。")
            source.inputStream().use { input ->
                output.use { sink ->
                    val copied = input.copyTo(sink, 64 * 1024)
                    sink.flush()
                    check(copied == expected) { "公共下载目录文件复制长度不一致。" }
                }
            }
            val actual = resolver.query(
                target,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
            check(actual == null || actual == expected) { "公共下载目录文件大小校验失败。" }
            val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            check(resolver.update(target, ready, null, null) == 1) {
                "无法发布已复制的媒体文件。"
            }
            return target
        } catch (failure: Exception) {
            runCatching { resolver.delete(target, null, null) }
            throw IllegalStateException("保存到公共下载目录失败：${failure.message ?: "未知存储错误"}", failure)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun uniqueDisplayName(context: Context, requested: String, relativePath: String): String {
        val resolver = context.contentResolver
        fun exists(name: String): Boolean = resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(name, relativePath),
            null
        )?.use { it.moveToFirst() } ?: false

        if (!exists(requested)) return requested
        val extension = requested.substringAfterLast('.', "").takeIf(String::isNotBlank)
        val base = if (extension == null) requested else requested.removeSuffix(".$extension")
        var suffix = 1
        while (suffix < 10_000) {
            val candidate = if (extension == null) "$base ($suffix)" else "$base ($suffix).$extension"
            if (!exists(candidate)) return candidate
            suffix += 1
        }
        error("公共下载目录中存在过多同名文件。")
    }
}
