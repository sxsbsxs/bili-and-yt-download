package com.sxsbsxs.biliandyt.engine

import java.io.File
import java.io.FileOutputStream
import java.util.Properties
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ResumableFileDownloaderTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun storesOnlyUrlFingerprintInResumeMetadata() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("complete"))
        val target = temporaryFolder.newFile("task-private.part")
        val sourceUrl = server.url("/media?token=private-signed-value").toString()

        ResumableFileDownloader(okhttp3.OkHttpClient()).download(
            urls = listOf(sourceUrl),
            target = target,
            expectedBytes = 8L,
            referer = "https://www.bilibili.com/",
            baseOffset = 0L,
            totalBytes = 8L,
            onProgress = {}
        )

        val properties = Properties().apply {
            File(target.parentFile, target.name + ".meta").inputStream().use(::load)
        }
        val stored = properties.getProperty("url")
        assertEquals(64, stored.length)
        assertEquals(false, stored.contains("private-signed-value"))
    }

    @Test
    fun cleanupRemovesOnlyFilesBelongingToRequestedTask() {
        val firstPart = temporaryFolder.newFile("task-a.video.part")
        val firstFragment = temporaryFolder.newFile("task-a-video.mp4.part-Frag0")
        val secondPart = temporaryFolder.newFile("task-b.video.part")

        ResumableFileDownloader.cleanupTaskFiles(temporaryFolder.root, "task-a")

        assertEquals(false, firstPart.exists())
        assertEquals(false, firstFragment.exists())
        assertEquals(true, secondPart.exists())
    }

    @Test
    fun resumesPartialFileWithRangeAndIfRangeValidator() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .addHeader("Content-Range", "bytes 4-9/10")
                .addHeader("ETag", "\"v1\"")
                .setBody("efghij")
        )
        val target = temporaryFolder.newFile("task.durl-0.part")
        target.writeText("abcd")
        val metadata = Properties().apply {
            setProperty("url", server.url("/media").toString())
            setProperty("etag", "\"v1\"")
        }
        FileOutputStream(File(target.parentFile, target.name + ".meta")).use {
            metadata.store(it, "test")
        }

        ResumableFileDownloader(okhttp3.OkHttpClient()).download(
            urls = listOf(server.url("/media").toString()),
            target = target,
            expectedBytes = 10L,
            referer = "https://www.bilibili.com/",
            baseOffset = 0L,
            totalBytes = 10L,
            onProgress = {}
        )

        val request = server.takeRequest()
        assertEquals("bytes=4-", request.getHeader("Range"))
        assertEquals("\"v1\"", request.getHeader("If-Range"))
        assertEquals("abcdefghij", target.readText())
    }

    @Test
    fun truncatesInsteadOfAppendingWhenServerIgnoresRange() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("abcdefghij"))
        val target = temporaryFolder.newFile("task.video.part")
        target.writeText("abcd")
        val sourceUrl = server.url("/media").toString()
        val metadata = Properties().apply {
            // A valid URL association is required before existing partial bytes may be resumed.
            setProperty("url", sourceUrl)
        }
        FileOutputStream(File(target.parentFile, target.name + ".meta")).use {
            metadata.store(it, "test")
        }

        ResumableFileDownloader(okhttp3.OkHttpClient()).download(
            urls = listOf(sourceUrl),
            target = target,
            expectedBytes = 10L,
            referer = "https://www.bilibili.com/",
            baseOffset = 0L,
            totalBytes = 10L,
            onProgress = {}
        )

        assertEquals("bytes=4-", server.takeRequest().getHeader("Range"))
        assertEquals("abcdefghij", target.readText())
    }

    @Test
    fun triesBackupUrlAfterPrimaryFailure() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(MockResponse().setResponseCode(200).setBody("complete"))
        val target = temporaryFolder.newFile("task.audio.part")

        ResumableFileDownloader(okhttp3.OkHttpClient()).download(
            urls = listOf(server.url("/primary").toString(), server.url("/backup").toString()),
            target = target,
            expectedBytes = 8L,
            referer = "https://www.bilibili.com/",
            baseOffset = 0L,
            totalBytes = 8L,
            onProgress = {}
        )

        assertEquals("/primary", server.takeRequest().path)
        assertEquals("/backup", server.takeRequest().path)
        assertEquals("complete", target.readText())
    }
}
