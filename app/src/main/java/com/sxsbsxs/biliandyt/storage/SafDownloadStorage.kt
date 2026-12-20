package com.sxsbsxs.biliandyt.storage

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import android.provider.OpenableColumns
import java.io.File

/**
 * SAF bridge for engines that require seekable filesystem paths (yt-dlp/FFmpeg).
 * Downloads are completed in the app-private staging directory, then copied to the
 * persisted user-selected tree before the task is marked complete.
 */
object SafDownloadStorage {
    fun copyIntoTree(context: Context, treeUri: Uri, source: File, relativeDirectory: String? = null): Uri {
        require(source.isFile && source.canRead() && source.length() > 0L) {
            "待保存的媒体文件不存在或为空。"
        }
        val expectedLength = source.length()
        val resolver = context.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        var parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId)
        val segments = relativeDirectory.orEmpty().replace('\\', '/')
            .split('/')
            .filter { it.isNotBlank() && it != "." }
        segments.forEach { segment ->
            require(segment != "." && segment != ".." && !segment.contains(':')) {
                "保存目录包含无效路径片段。"
            }
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                DocumentsContract.getDocumentId(parentUri)
            )
            val existingDirectory = resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                var found: Uri? = null
                while (cursor.moveToNext()) {
                    if (idColumn >= 0 && nameColumn >= 0 && mimeColumn >= 0 &&
                        cursor.getString(nameColumn) == segment &&
                        cursor.getString(mimeColumn) == DocumentsContract.Document.MIME_TYPE_DIR
                    ) {
                        found = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idColumn))
                        break
                    }
                }
                found
            }
            parentUri = existingDirectory
                ?: DocumentsContract.createDocument(
                    resolver,
                    parentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    segment
                )
                ?: throw IllegalStateException("无法在所选目录创建子文件夹：$segment")
        }
        // Never delete by display name here: different tasks may legitimately have
        // identical titles. Each completed task stores its own exact document URI.
        val targetName = source.name
        val extension = source.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
        val targetUri = DocumentsContract.createDocument(resolver, parentUri, mime, targetName)
            ?: throw IllegalStateException("无法在所选目录创建文件，请检查目录权限。")
        try {
            source.inputStream().use { input ->
                val output = resolver.openOutputStream(targetUri, "w")
                    ?: throw IllegalStateException("无法写入所选目录。")
                output.use {
                    val copied = input.copyTo(it, DEFAULT_BUFFER_SIZE)
                    it.flush()
                    check(copied == expectedLength) { "媒体文件复制长度不一致。" }
                }
            }
            val reportedLength = runCatching {
                resolver.query(targetUri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
                }
            }.getOrNull()
            check(reportedLength == null || reportedLength == expectedLength) {
                "目标目录中的文件大小校验失败。"
            }
            return targetUri
        } catch (failure: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, targetUri) }
            throw IllegalStateException("保存到所选目录失败：${failure.message ?: "未知存储错误"}", failure)
        }
    }

    fun deleteByName(context: Context, treeUri: Uri, displayName: String): Boolean {
        if (displayName.isBlank()) return false
        val resolver = context.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
        resolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                if (idIndex < 0 || nameIndex < 0 || cursor.getString(nameIndex) != displayName) continue
                val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idIndex))
                return DocumentsContract.deleteDocument(resolver, documentUri)
            }
        }
        return false
    }

}
