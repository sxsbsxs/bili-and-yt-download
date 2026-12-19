package com.sxsbsxs.biliandyt.engine

import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Properties
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Resumable single-resource transfer used by the native Bilibili engine.
 *
 * Partial bytes are kept in app-private files. Range is paired with If-Range only for the same
 * URL validator; if a CDN ignores Range and returns 200, the partial file is truncated instead
 * of appending a second copy of the resource. Coroutine cancellation closes the active OkHttp call.
 */
internal class ResumableFileDownloader(private val client: OkHttpClient) {
    suspend fun download(
        urls: List<String>,
        target: File,
        expectedBytes: Long,
        referer: String,
        baseOffset: Long,
        totalBytes: Long?,
        onProgress: suspend (EngineProgress) -> Unit
    ) {
        require(urls.isNotEmpty()) { "媒体流没有可用下载地址" }
        target.parentFile?.let { check(it.isDirectory || it.mkdirs()) { "无法创建临时下载目录" } }
        if (expectedBytes > 0L && target.length() == expectedBytes) {
            onProgress(
                EngineProgress(
                    downloadedBytes = baseOffset + target.length(),
                    totalBytes = totalBytes,
                    bytesPerSecond = 0L
                )
            )
            return
        }

        var lastFailure: IOException? = null
        for (url in urls.distinct()) {
            try {
                downloadFromUrl(url, target, expectedBytes, referer, baseOffset, totalBytes, onProgress)
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: IOException) {
                lastFailure = failure
            }
        }
        throw lastFailure ?: IOException("所有媒体流地址均下载失败")
    }

    private suspend fun downloadFromUrl(
        url: String,
        target: File,
        expectedBytes: Long,
        referer: String,
        baseOffset: Long,
        totalBytes: Long?,
        onProgress: suspend (EngineProgress) -> Unit
    ) {
        var restartedFromZero = false
        while (true) {
            currentCoroutineContext().ensureActive()
            var existing = target.length()
            if (expectedBytes > 0L && existing > expectedBytes) {
                target.delete()
                metadataFile(target).delete()
                existing = 0L
            }
            val metadata = readMetadata(target)
            val storedUrlFingerprint = metadata.getProperty(KEY_URL)
            val currentUrlFingerprint = fingerprintUrl(url)
            if (existing > 0L &&
                storedUrlFingerprint != currentUrlFingerprint &&
                storedUrlFingerprint != url
            ) {
                target.delete()
                metadataFile(target).delete()
                existing = 0L
            }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", referer)
                .header("Accept", "*/*")
                .header("Accept-Encoding", "identity")
                .apply {
                    if (existing > 0L) {
                        header("Range", "bytes=$existing-")
                        if (metadata.getProperty(KEY_URL) == currentUrlFingerprint ||
                            metadata.getProperty(KEY_URL) == url
                        ) {
                            metadata.getProperty(KEY_ETAG)
                                ?.takeIf(String::isNotBlank)
                                ?.let { header("If-Range", it) }
                                ?: metadata.getProperty(KEY_LAST_MODIFIED)
                                    ?.takeIf(String::isNotBlank)
                                    ?.let { header("If-Range", it) }
                        }
                    }
                }
                .get()
                .build()
            val call = client.newCall(request)
            val restart = coroutineScope {
                val cancellation = launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        awaitCancellation()
                    } finally {
                        call.cancel()
                    }
                }
                try {
                    withContext(Dispatchers.IO) {
                        call.execute().use { response ->
                            currentCoroutineContext().ensureActive()
                            if (response.code == 416) {
                                if (expectedBytes > 0L && existing == expectedBytes) {
                                    onProgress(
                                        EngineProgress(
                                            baseOffset + existing,
                                            totalBytes,
                                            0L
                                        )
                                    )
                                    return@use false
                                }
                                if (!restartedFromZero) return@use true
                                throw IOException("服务器拒绝续传请求（HTTP 416）")
                            }
                            if (response.code != 200 && response.code != 206) {
                                throw IOException("媒体流请求失败：HTTP " + response.code)
                            }

                            val range = ContentRange.parse(response.header("Content-Range"))
                            if (response.code == 206 && range?.start != existing) {
                                if (!restartedFromZero) return@use true
                                throw IOException("服务器返回了不匹配的Content-Range")
                            }
                            val append = existing > 0L && response.code == 206
                            val initialPartBytes = if (append) existing else 0L
                            val body = response.body ?: throw IOException("媒体流响应为空")
                            val contentLength = body.contentLength()
                            val inferredTotal = when {
                                totalBytes != null && totalBytes > 0L -> totalBytes
                                expectedBytes > 0L -> baseOffset + expectedBytes
                                range?.total != null -> baseOffset + range.total
                                contentLength >= 0L -> baseOffset + initialPartBytes + contentLength
                                else -> null
                            }
                            saveMetadata(
                                target,
                                url,
                                response.header("ETag"),
                                response.header("Last-Modified")
                            )

                            val startedAt = System.nanoTime()
                            FileOutputStream(target, append).use { output ->
                                var written = initialPartBytes
                                var lastReported = -PROGRESS_CHUNK
                                onProgress(
                                    EngineProgress(
                                        downloadedBytes = baseOffset + written,
                                        totalBytes = inferredTotal,
                                        bytesPerSecond = 0L
                                    )
                                )
                                body.byteStream().use { input ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 8)
                                    while (true) {
                                        currentCoroutineContext().ensureActive()
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        output.write(buffer, 0, count)
                                        written += count
                                        if (written - lastReported >= PROGRESS_CHUNK) {
                                            val elapsed = ((System.nanoTime() - startedAt) / 1_000_000_000.0)
                                                .coerceAtLeast(0.001)
                                            onProgress(
                                                EngineProgress(
                                                    downloadedBytes = baseOffset + written,
                                                    totalBytes = inferredTotal,
                                                    bytesPerSecond = ((written - initialPartBytes) / elapsed).toLong()
                                                )
                                            )
                                            lastReported = written
                                        }
                                    }
                                }
                                output.fd.sync()
                            }
                            val finalLength = target.length()
                            if (finalLength <= 0L) throw EOFException("媒体流没有下载到有效数据")
                            if (expectedBytes > 0L && finalLength != expectedBytes) {
                                throw EOFException(
                                    "媒体流长度不完整：已下载 $finalLength / $expectedBytes 字节"
                                )
                            }
                            val elapsed = ((System.nanoTime() - startedAt) / 1_000_000_000.0)
                                .coerceAtLeast(0.001)
                            onProgress(
                                EngineProgress(
                                    downloadedBytes = baseOffset + finalLength,
                                    totalBytes = inferredTotal,
                                    bytesPerSecond = ((finalLength - initialPartBytes) / elapsed).toLong()
                                )
                            )
                            false
                        }
                    }
                } finally {
                    withContext(NonCancellable) { cancellation.cancelAndJoin() }
                }
            }

            if (!restart) return
            if (restartedFromZero) throw IOException("媒体流服务器持续返回无效续传范围")
            target.delete()
            metadataFile(target).delete()
            restartedFromZero = true
        }
    }

    private fun fingerprintUrl(url: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun metadataFile(target: File) = File(target.parentFile, target.name + ".meta")

    private fun readMetadata(target: File): Properties = Properties().apply {
        val file = metadataFile(target)
        if (file.isFile) runCatching { FileInputStream(file).use(::load) }
    }

    private fun saveMetadata(target: File, url: String, etag: String?, lastModified: String?) {
        val properties = Properties().apply {
            setProperty(KEY_URL, fingerprintUrl(url))
            etag?.takeIf(String::isNotBlank)?.let { setProperty(KEY_ETAG, it) }
            lastModified?.takeIf(String::isNotBlank)?.let { setProperty(KEY_LAST_MODIFIED, it) }
        }
        val destination = metadataFile(target)
        val temporary = File(destination.parentFile, destination.name + ".tmp")
        FileOutputStream(temporary).use { output ->
            properties.store(output, "Resume validators; contains no authentication data")
            output.fd.sync()
        }
        if (destination.exists()) destination.delete()
        check(temporary.renameTo(destination)) { "无法保存续传校验信息" }
    }

    private data class ContentRange(val start: Long, val total: Long?) {
        companion object {
            private val pattern = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")
            fun parse(value: String?): ContentRange? {
                val match = value?.let(pattern::matchEntire) ?: return null
                return ContentRange(
                    start = match.groupValues[1].toLongOrNull() ?: return null,
                    total = match.groupValues[3].toLongOrNull()
                )
            }
        }
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
        private const val KEY_URL = "url"
        private const val KEY_ETAG = "etag"
        private const val KEY_LAST_MODIFIED = "last_modified"
        private const val PROGRESS_CHUNK = 512L * 1024L

        fun cleanupTaskFiles(directory: File, taskId: String) {
            directory.listFiles()
                ?.filter { file ->
                    (file.name.startsWith("$taskId.") || file.name.startsWith("$taskId-")) &&
                        (file.name.endsWith(".part") ||
                            file.name.endsWith(".part.meta") ||
                            file.name.endsWith(".part.meta.tmp") ||
                            file.name.endsWith(".ytdl") ||
                            file.name.endsWith(".ytdl.part") ||
                            file.name.endsWith(".temp") ||
                            file.name.endsWith(".temp.part") ||
                            file.name.contains(".part-Frag", ignoreCase = true))
                }
                ?.forEach { it.delete() }
        }
    }
}
