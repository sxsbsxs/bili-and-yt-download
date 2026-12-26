package com.sxsbsxs.biliandyt.engine.ytdlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class YtDlpFfmpegRuntimeTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun childEnvironmentPrependsNativeToolsAndConfiguresResources() {
        val native = temporary.newFolder("native")
        val commands = temporary.newFolder("bin")
        val resources = temporary.newFolder("runtime")
        val certificate = File(resources, "usr/etc/tls/cert.pem").apply {
            parentFile!!.mkdirs()
            writeText("certificate")
        }
        val fonts = File(resources, "usr/etc/fonts").apply { mkdirs() }

        val first = YtDlpFfmpegRuntime.buildChildEnvironment(
            nativeDirectory = native,
            commandDirectory = commands,
            resourceDirectory = resources,
            currentPath = "/system/bin",
            currentLdLibraryPath = "/vendor/lib"
        )
        val second = YtDlpFfmpegRuntime.buildChildEnvironment(
            nativeDirectory = native,
            commandDirectory = commands,
            resourceDirectory = resources,
            currentPath = first.getValue("PATH"),
            currentLdLibraryPath = first.getValue("LD_LIBRARY_PATH")
        )

        assertEquals("${commands.absolutePath}:/system/bin", first.getValue("PATH"))
        assertEquals("${native.absolutePath}:/vendor/lib", first.getValue("LD_LIBRARY_PATH"))
        assertEquals(certificate.absolutePath, first.getValue("SSL_CERT_FILE"))
        assertEquals(fonts.absolutePath, first.getValue("FONTCONFIG_PATH"))
        assertEquals(first, second)
    }

    @Test
    fun resourceBundleIsExtractedWithCertificateAndFonts() {
        val bundle = temporary.newFile("libffmpeg.zip.so")
        zip(bundle, mapOf(
            "usr/etc/tls/cert.pem" to "certificate",
            "usr/etc/fonts/fonts.conf" to "<fontconfig/>"
        ))
        val target = File(temporary.root, "runtime")

        YtDlpFfmpegRuntime.extractResources(bundle, target)

        assertEquals("certificate", File(target, "usr/etc/tls/cert.pem").readText())
        assertEquals("<fontconfig/>", File(target, "usr/etc/fonts/fonts.conf").readText())
        assertTrue(File(target, ".bundle-signature").isFile)
    }

    @Test
    fun resourceBundleRejectsPathTraversal() {
        val bundle = temporary.newFile("libffmpeg.zip.so")
        zip(bundle, mapOf("../outside.txt" to "blocked"))
        val target = File(temporary.root, "runtime")
        val outside = File(temporary.root, "outside.txt")

        val failure = runCatching { YtDlpFfmpegRuntime.extractResources(bundle, target) }
            .exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertTrue(failure!!.message!!.contains("不安全路径"))
        assertFalse(outside.exists())
    }

    private fun zip(file: File, entries: Map<String, String>) {
        ZipOutputStream(file.outputStream()).use { output ->
            entries.forEach { (name, content) ->
                output.putNextEntry(ZipEntry(name))
                output.write(content.toByteArray())
                output.closeEntry()
            }
        }
    }
}
