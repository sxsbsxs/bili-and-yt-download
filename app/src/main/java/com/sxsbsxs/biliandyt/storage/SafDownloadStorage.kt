package com.sxsbsxs.biliandyt.storage

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import java.io.File

/**
 * SAF bridge for engines that require seekable filesystem paths (yt-dlp/FFmpeg).
 * Downloads are completed in the app-private staging directory, then copied to the
 * persisted user-selected tree before the task is marked complete.
 */
object SafDownloadStorage {
    fun copyIntoTree(context: Context, treeUri: Uri, source: File): Uri {
        require(source.isFile && source.canRead() && source.length() > 0L) {
            "待保存的媒体文件不存在或为空。"
        }
        val resolver = context.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId)
        // Task IDs are part of engine output names. Replacing an older copy from a
        // retried task keeps deletion deterministic and avoids accumulating "(1)" files.
        deleteByName(context, treeUri, source.name)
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
                    input.copyTo(it, DEFAULT_BUFFER_SIZE)
                    it.flush()
                }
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
