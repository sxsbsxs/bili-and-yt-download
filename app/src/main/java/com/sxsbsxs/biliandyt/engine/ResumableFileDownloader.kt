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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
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
        onProgress: suspend (EngineProgress) -> Unit,
        maxConnections: Int = 1,
        maxRetries: Int = 3,
        maxBytesPerSecond: Long = 0L
    ) {
        require(urls.isNotEmpty()) { "媒体流没有可用下载地址" }
        val rateLimiter = maxBytesPerSecond.takeIf { it > 0L }?.let(::DownloadRateLimiter)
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

        if (expectedBytes >= RANGE_CHUNK_BYTES * 2 && maxConnections > 1 && target.length() == 0L) {
            try {
                downloadParallelRanges(
                    urls = urls.distinct(),
                    target = target,
                    expectedBytes = expectedBytes,
                    referer = referer,
                    baseOffset = baseOffset,
                    totalBytes = totalBytes,
                    maxConnections = maxConnections.coerceIn(1, MAX_CONNECTIONS),
                    onProgress = onProgress,
                    rateLimiter = rateLimiter
                )
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: IOException) {
                // Some CDN nodes reject Range requests or throttle large fan-outs.
                // Discard incomplete range parts and retry through the proven sequential path.
                cleanupRangeParts(target)
            }
        }

        var lastFailure: IOException? = null
        repeat(maxRetries.coerceIn(0, 20) + 1) {
            for (url in urls.distinct()) {
                try {
                    downloadFromUrl(url, target, expectedBytes, referer, baseOffset, totalBytes, onProgress, rateLimiter)
                    return
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: IOException) {
                    lastFailure = failure
                }
            }
        }
        throw lastFailure ?: IOException("所有媒体流地址均下载失败")
    }

    private suspend fun downloadParallelRanges(
        urls: List<String>,
        target: File,
        expectedBytes: Long,
        referer: String,
        baseOffset: Long,
        totalBytes: Long?,
        maxConnections: Int,
        onProgress: suspend (EngineProgress) -> Unit,
        rateLimiter: DownloadRateLimiter?
    ) = coroutineScope {
        val primaryUrl = urls.first()
        val metadata = readMetadata(target)
        val currentFingerprint = fingerprintUrl(primaryUrl)
        if (metadata.getProperty(KEY_URL) != null &&
            metadata.getProperty(KEY_URL) != currentFingerprint
        ) {
            cleanupRangeParts(target)
        }
        saveMetadata(target, primaryUrl, null, null)

        val chunkCount = minOf(
            maxConnections.toLong(),
            ((expectedBytes + RANGE_CHUNK_BYTES - 1L) / RANGE_CHUNK_BYTES).coerceAtLeast(1L)
        ).toInt()
        val chunkSize = (expectedBytes + chunkCount - 1L) / chunkCount
        val semaphore = Semaphore(maxConnections)
        val completedBytes = AtomicLong(0L)
        val startedAt = System.nanoTime()

        (0 until chunkCount).map { index ->
            async {
                val start = index * chunkSize
                val end = minOf(expectedBytes - 1L, start + chunkSize - 1L)
                val expectedChunkBytes = end - start + 1L
                val part = rangePart(target, index)

                if (part.isFile && part.length() == expectedChunkBytes) {
                    completedBytes.addAndGet(expectedChunkBytes)
                } else {
                    part.delete()
                    val temporary = File(part.parentFile, part.name + ".tmp")
                    var lastFailure: IOException? = null
                    var downloaded = false
                    for (url in urls) {
                        try {
                            semaphore.withPermit {
                                withContext(Dispatchers.IO) {
                                    val request = Request.Builder()
                                        .url(url)
                                        .header("User-Agent", USER_AGENT)
                                        .header("Referer", referer)
                                        .header("Accept", "*/*")
                                        .header("Accept-Encoding", "identity")
                                        .header("Range", "bytes=$start-$end")
                                        .get()
                                        .build()
                                    client.newCall(request).execute().use { response ->
                                        if (response.code == 200) {
                                            throw RangeUnsupportedException("服务器不支持分段 Range 下载")
                                        }
                                        if (response.code != 206) {
                                            throw IOException("分段请求失败：HTTP ${response.code}")
                                        }
                                        val range = ContentRange.parse(response.header("Content-Range"))
                                        if (range == null || range.start != start || range.end != end ||
                                            (range.total != null && range.total != expectedBytes)
                                        ) {
                                            throw RangeUnsupportedException("服务器返回的 Content-Range 不匹配")
                                        }
                                        val body = response.body
                                            ?: throw IOException("分段响应为空")
                                        FileOutputStream(temporary, false).use { output ->
                                            body.byteStream().use { input ->
                                                val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 8)
                                                while (true) {
                                                    currentCoroutineContext().ensureActive()
                                                    val count = input.read(buffer)
                                                    if (count < 0) break
                                                    rateLimiter?.throttle(count)
                                                    output.write(buffer, 0, count)
                                                }
                                            }
                                            output.fd.sync()
                                        }
                                        val actualChunkBytes = temporary.length()
                                        if (actualChunkBytes != expectedChunkBytes) {
                                            temporary.delete()
                                            throw EOFException(
                                                "分段长度不完整：已下载 $actualChunkBytes / $expectedChunkBytes 字节"
                                            )
                                        }
                                        if (part.exists()) part.delete()
                                        check(temporary.renameTo(part)) { "无法保存下载分段" }
                                    }
                                }
                            }
                            downloaded = true
                            break
                        } catch (cancelled: CancellationException) {
                            temporary.delete()
                            throw cancelled
                        } catch (unsupported: RangeUnsupportedException) {
                            temporary.delete()
                            throw unsupported
                        } catch (failure: IOException) {
                            temporary.delete()
                            lastFailure = failure
                        }
                    }
                    if (!downloaded) {
                        throw lastFailure ?: IOException("所有媒体地址的分段请求均失败")
                    }
                    completedBytes.addAndGet(expectedChunkBytes)
                }

                val current = completedBytes.get()
                val elapsed = ((System.nanoTime() - startedAt) / 1_000_000_000.0).coerceAtLeast(0.001)
                onProgress(
                    EngineProgress(
                        downloadedBytes = baseOffset + current,
                        totalBytes = totalBytes,
                        bytesPerSecond = (current / elapsed).toLong()
                    )
                )
            }
        }.awaitAll()

        val assembled = File(target.parentFile, target.name + ".ranges.tmp")
        FileOutputStream(assembled, false).use { output ->
            for (index in 0 until chunkCount) {
                rangePart(target, index).inputStream().use { input -> input.copyTo(output) }
            }
            output.fd.sync()
        }
        if (target.exists()) target.delete()
        check(assembled.renameTo(target)) { "无法组装并行下载分段" }
        cleanupRangeParts(target)
        metadataFile(target).delete()
        onProgress(
            EngineProgress(
                downloadedBytes = baseOffset + target.length(),
                totalBytes = totalBytes,
                bytesPerSecond = 0L
            )
        )
    }

    private fun rangePart(target: File, index: Int): File =
        File(target.parentFile, target.name + ".range-" + index.toString().padStart(3, '0') + ".part")

    private fun cleanupRangeParts(target: File) {
        target.parentFile?.listFiles()
            ?.filter {
                it.name.startsWith(target.name + ".range-") ||
                    it.name.startsWith(target.name + ".ranges.tmp")
            }
            ?.forEach { it.delete() }
        metadataFile(target).delete()
    }

    private class DownloadRateLimiter(private val bytesPerSecond: Long) {
        private var nextAvailableAtNanos = 0L

        @Synchronized
        private fun reserve(bytes: Int): Long {
            val now = System.nanoTime()
            val start = maxOf(now, nextAvailableAtNanos)
            val duration = (bytes.toLong() * 1_000_000_000L / bytesPerSecond).coerceAtLeast(1L)
            nextAvailableAtNanos = start + duration
            return (start - now).coerceAtLeast(0L)
        }

        suspend fun throttle(bytes: Int) {
            if (bytes <= 0) return
            val waitNanos = reserve(bytes)
            if (waitNanos > 0L) delay((waitNanos + 999_999L) / 1_000_000L)
        }
    }

    private class RangeUnsupportedException(message: String) : IOException(message)

    private suspend fun downloadFromUrl(
        url: String,
        target: File,
        expectedBytes: Long,
        referer: String,
        baseOffset: Long,
        totalBytes: Long?,
        onProgress: suspend (EngineProgress) -> Unit,
        rateLimiter: DownloadRateLimiter?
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
                                        rateLimiter?.throttle(count)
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

    private data class ContentRange(val start: Long, val end: Long, val total: Long?) {
        companion object {
            private val pattern = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")
            fun parse(value: String?): ContentRange? {
                val match = value?.let(pattern::matchEntire) ?: return null
                return ContentRange(
                    start = match.groupValues[1].toLongOrNull() ?: return null,
                    end = match.groupValues[2].toLongOrNull() ?: return null,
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
        private const val RANGE_CHUNK_BYTES = 1024L * 1024L
        private const val MAX_CONNECTIONS = 256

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
                            file.name.contains(".part-Frag", ignoreCase = true) ||
                            file.name.contains(".range-") ||
                            file.name.contains(".ranges.tmp"))
                }
                ?.forEach { it.delete() }
        }
    }
}
