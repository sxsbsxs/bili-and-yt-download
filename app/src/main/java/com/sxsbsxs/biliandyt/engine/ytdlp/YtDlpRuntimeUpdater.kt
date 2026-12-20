package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import com.chaquo.python.Python
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class YtDlpRuntimeUpdateResult(
    val ytDlpVersion: String,
    val ejsVersion: String,
    val changed: Boolean
)

/**
 * Installs verified pure-Python wheels into app-private storage. The override is activated
 * before ytdlp_runner is imported on the next process start; the bundled AAR remains untouched.
 */
object YtDlpRuntimeUpdater {
    private const val MAX_WHEEL_BYTES = 40L * 1024 * 1024
    private const val MAX_EXTRACTED_BYTES = 160L * 1024 * 1024

    fun activate(context: Context, python: Python): Boolean {
        val app = context.applicationContext
        val runtimeRoot = File(app.filesDir, "ytdlp-runtime")
        val backup = File(app.filesDir, "ytdlp-runtime.previous")
        // Recover a process interruption between the two same-filesystem renames.
        if (!runtimeRoot.exists() && backup.exists()) {
            check(backup.renameTo(runtimeRoot)) { "无法恢复上一次 yt-dlp 运行时更新备份。" }
        } else if (runtimeRoot.exists() && backup.exists()) {
            backup.deleteRecursively()
        }
        val installedVersion = runCatching {
            JSONObject(File(runtimeRoot, "runtime-versions.json").readText())
                .optString("yt_dlp")
                .takeIf(String::isNotBlank)
        }.getOrNull()
        if (installedVersion == null ||
            compareVersions(installedVersion, YtDlpRunnerPatcher.runtimeVersion) < 0
        ) {
            runtimeRoot.deleteRecursively()
            return false
        }
        val sitePackages = File(runtimeRoot, "site-packages")
        if (!File(sitePackages, "yt_dlp/__init__.py").isFile) return false
        val builtins = python.getModule("builtins")
        builtins.callAttr(
            "exec",
            """
            import sys
            for _name in list(sys.modules):
                if (_name == "yt_dlp" or _name.startswith("yt_dlp.") or
                    _name == "yt_dlp_ejs" or _name.startswith("yt_dlp_ejs.") or
                    _name == "ytdlp_runner"):
                    del sys.modules[_name]
            """.trimIndent()
        )
        val sysPath = python.getModule("sys").get("path")
        sysPath?.callAttr("insert", 0, sitePackages.absolutePath)
        return true
    }

    /** Disables and removes an override if the next-start import/compatibility check rejects it. */
    fun rollbackActivation(context: Context, python: Python) {
        val app = context.applicationContext
        val sitePackages = File(app.filesDir, "ytdlp-runtime/site-packages").absolutePath
        val builtins = python.getModule("builtins")
        builtins.callAttr(
            "exec",
            """
            import sys
            try:
                sys.path.remove("$sitePackages")
            except ValueError:
                pass
            for _name in list(sys.modules):
                if (_name == "yt_dlp" or _name.startswith("yt_dlp.") or
                    _name == "yt_dlp_ejs" or _name.startswith("yt_dlp_ejs.") or
                    _name == "ytdlp_runner"):
                    del sys.modules[_name]
            """.trimIndent()
        )
        File(app.filesDir, "ytdlp-runtime").deleteRecursively()
    }

    /** Version currently active after the last successful app restart; falls back to the bundled runtime. */
    fun currentVersion(context: Context): String {
        val manifest = File(context.applicationContext.filesDir, "ytdlp-runtime/runtime-versions.json")
        val installed = runCatching {
            JSONObject(manifest.readText())
                .optString("yt_dlp")
                .takeIf(String::isNotBlank)
        }.getOrNull()
        val bundled = YtDlpRunnerPatcher.runtimeVersion
        return if (installed != null && compareVersions(installed, bundled) >= 0) installed else bundled
    }

    /** Returns the latest yt-dlp version from the same trusted PyPI metadata used by update(). */
    fun latestAvailableVersion(): String = fetchWheelMetadata("yt-dlp").version

    fun update(context: Context): YtDlpRuntimeUpdateResult {
        val app = context.applicationContext
        val ytDlp = fetchWheelMetadata("yt-dlp")
        val ejsVersion = requiredEjsVersion(ytDlp)
        val ejs = fetchWheelMetadata("yt-dlp-ejs", ejsVersion)
        val active = File(app.filesDir, "ytdlp-runtime")
        val installedManifest = File(active, "runtime-versions.json")
        val current = runCatching {
            JSONObject(installedManifest.readText())
        }.getOrNull()
        if (current != null &&
            current.optString("yt_dlp") == ytDlp.version &&
            current.optString("yt_dlp_ejs") == ejs.version
        ) {
            return YtDlpRuntimeUpdateResult(ytDlp.version, ejs.version, false)
        }

        val cache = File(app.cacheDir, "ytdlp-runtime-update").apply {
            check(isDirectory || mkdirs()) { "无法创建 yt-dlp 更新缓存。" }
        }
        val ytWheel = withRetry { downloadWheelOnce(ytDlp, cache) }
        val ejsWheel = withRetry { downloadWheelOnce(ejs, cache) }
        val staging = File(app.filesDir, "ytdlp-runtime.next")
        val backup = File(app.filesDir, "ytdlp-runtime.previous")
        staging.deleteRecursively()
        check(staging.mkdirs()) { "无法创建 yt-dlp 运行时暂存目录。" }
        try {
            val sitePackages = File(staging, "site-packages")
            check(sitePackages.mkdirs()) { "无法创建 Python site-packages 目录。" }
            extractWheel(ytWheel, sitePackages)
            extractWheel(ejsWheel, sitePackages)
            check(File(sitePackages, "yt_dlp/__init__.py").isFile) {
                "yt-dlp wheel 缺少核心模块，更新已取消。"
            }
            File(staging, "runtime-versions.json").writeText(
                JSONObject()
                    .put("yt_dlp", ytDlp.version)
                    .put("yt_dlp_ejs", ejs.version)
                    .toString(),
                Charsets.UTF_8
            )
            backup.deleteRecursively()
            if (active.exists()) check(active.renameTo(backup)) { "无法备份当前 yt-dlp 运行时。" }
            if (!staging.renameTo(active)) {
                if (backup.exists()) backup.renameTo(active)
                error("无法原子切换 yt-dlp 运行时目录。")
            }
            backup.deleteRecursively()
            return YtDlpRuntimeUpdateResult(ytDlp.version, ejs.version, true)
        } catch (failure: Exception) {
            staging.deleteRecursively()
            if (!active.exists() && backup.exists()) backup.renameTo(active)
            throw failure
        } finally {
            ytWheel.delete()
            ejsWheel.delete()
        }
    }

    private data class WheelMetadata(
        val packageName: String,
        val version: String,
        val url: String,
        val sha256: String,
        val filename: String
    )

    private fun requiredEjsVersion(ytDlp: WheelMetadata): String {
        val connection = openHttps("https://pypi.org/pypi/yt-dlp/${ytDlp.version}/json")
        try {
            check(connection.responseCode in 200..299) {
                "读取 yt-dlp 依赖信息失败：HTTP ${connection.responseCode}"
            }
            val info = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                .getJSONObject("info")
            val requirements = info.optJSONArray("requires_dist")
                ?: error("yt-dlp 发布元数据没有声明 EJS 依赖，已拒绝不匹配的运行时更新。")
            val pattern = Regex("""^yt-dlp-ejs==([^;\s]+)""", RegexOption.IGNORE_CASE)
            for (index in 0 until requirements.length()) {
                val requirement = requirements.optString(index).trim()
                val match = pattern.find(requirement) ?: continue
                return match.groupValues[1]
            }
            error("yt-dlp ${ytDlp.version} 没有提供锁定的 yt-dlp-ejs 版本，已停止更新。")
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchWheelMetadata(packageName: String, requestedVersion: String? = null): WheelMetadata {
        val endpoint = if (requestedVersion.isNullOrBlank()) {
            "https://pypi.org/pypi/$packageName/json"
        } else {
            "https://pypi.org/pypi/$packageName/$requestedVersion/json"
        }
        val connection = openHttps(endpoint)
        try {
            check(connection.responseCode in 200..299) {
                "检查 $packageName 更新失败：HTTP ${connection.responseCode}"
            }
            val json = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            val version = json.getJSONObject("info").getString("version")
            if (!requestedVersion.isNullOrBlank()) {
                check(version == requestedVersion) {
                    "$packageName 返回的版本与 yt-dlp 锁定版本不一致。"
                }
            }
            val files = json.getJSONArray("urls")
            val wheel = (0 until files.length()).map { files.getJSONObject(it) }
                .firstOrNull {
                    it.optString("packagetype") == "bdist_wheel" &&
                        it.optString("filename").endsWith("py3-none-any.whl")
                } ?: error("$packageName 没有可用的通用 Python wheel。")
            val url = wheel.optString("url")
            val sha = wheel.optJSONObject("digests")?.optString("sha256").orEmpty()
            require(url.startsWith("https://files.pythonhosted.org/")) {
                "$packageName wheel 下载地址不是受信任的 PyPI 文件域名。"
            }
            require(sha.matches(Regex("[a-fA-F0-9]{64}"))) {
                "$packageName 缺少有效的 SHA-256 摘要。"
            }
            return WheelMetadata(packageName, version, url, sha.lowercase(), wheel.getString("filename"))
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadWheelOnce(metadata: WheelMetadata, cache: File): File {
        val mirrorUrl = metadata.url.replace(
            "https://files.pythonhosted.org/",
            "https://pypi.tuna.tsinghua.edu.cn/"
        )
        var lastFailure: Exception? = null
        listOf(mirrorUrl, metadata.url).distinct().forEach { candidate ->
            try {
                return downloadWheelFromUrl(metadata, candidate, cache)
            } catch (failure: Exception) {
                lastFailure = failure
            }
        }
        throw lastFailure ?: IllegalStateException("${metadata.packageName} wheel 下载失败。")
    }

    private fun downloadWheelFromUrl(metadata: WheelMetadata, url: String, cache: File): File {
        val connection = openHttps(url)
        val target = File(cache, metadata.filename)
        val partial = File(cache, metadata.filename + ".part")
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            check(connection.responseCode in 200..299) {
                "下载 ${metadata.packageName} 失败：HTTP ${connection.responseCode}"
            }
            check(connection.url.host in setOf("files.pythonhosted.org", "pypi.tuna.tsinghua.edu.cn")) {
                "${metadata.packageName} wheel 下载发生了不安全跳转。"
            }
            val length = connection.contentLengthLong
            require(length in 1..MAX_WHEEL_BYTES) { "${metadata.packageName} wheel 大小无效。" }
            connection.inputStream.use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_WHEEL_BYTES) { "${metadata.packageName} wheel 超过大小限制。" }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                    check(total == length) { "${metadata.packageName} wheel 下载不完整。" }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            check(actual == metadata.sha256) { "${metadata.packageName} SHA-256 校验失败。" }
            if (target.exists()) target.delete()
            check(partial.renameTo(target)) { "无法保存 ${metadata.packageName} wheel。" }
            return target
        } catch (failure: Exception) {
            partial.delete()
            throw failure
        } finally {
            connection.disconnect()
        }
    }

    private fun <T> withRetry(attempts: Int = 2, action: () -> T): T {
        var lastFailure: Exception? = null
        repeat(attempts.coerceAtLeast(1)) { attempt ->
            try {
                return action()
            } catch (failure: Exception) {
                if (failure is InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw failure
                }
                lastFailure = failure
                if (attempt + 1 < attempts) Thread.sleep(500L * (attempt + 1))
            }
        }
        throw lastFailure ?: IllegalStateException("运行时更新失败。")
    }

    private fun extractWheel(wheel: File, destination: File) {
        var extracted = 0L
        val root = destination.canonicalFile
        ZipInputStream(wheel.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val relative = entry.name
                require(!relative.startsWith("/") && !relative.split('/').any { it == ".." }) {
                    "wheel 包含越界路径，已拒绝安装。"
                }
                val output = File(root, relative).canonicalFile
                require(output.path == root.path || output.path.startsWith(root.path + File.separator)) {
                    "wheel 包含非法文件路径，已拒绝安装。"
                }
                if (entry.isDirectory) {
                    check(output.isDirectory || output.mkdirs()) { "无法创建 wheel 目录。" }
                } else {
                    check(output.parentFile?.isDirectory == true || output.parentFile?.mkdirs() == true) {
                        "无法创建 wheel 文件目录。"
                    }
                    FileOutputStream(output).use { sink ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            extracted += count
                            require(extracted <= MAX_EXTRACTED_BYTES) { "wheel 解压内容超过大小限制。" }
                            sink.write(buffer, 0, count)
                        }
                    }
                }
                zip.closeEntry()
            }
        }
    }

    private fun compareVersions(left: String, right: String): Int {
        val leftParts = Regex("\\d+").findAll(left).map { it.value.toLongOrNull() ?: 0L }.toList()
        val rightParts = Regex("\\d+").findAll(right).map { it.value.toLongOrNull() ?: 0L }.toList()
        for (index in 0 until maxOf(leftParts.size, rightParts.size)) {
            val leftPart = leftParts.getOrElse(index) { 0L }
            val rightPart = rightParts.getOrElse(index) { 0L }
            if (leftPart != rightPart) return leftPart.compareTo(rightPart)
        }
        return 0
    }

    private fun openHttps(value: String): HttpURLConnection {
        require(value.startsWith("https://")) { "只允许 HTTPS 更新地址。" }
        return (URL(value).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 45_000
            setRequestProperty("User-Agent", "BiliAndYtDownload-Android")
        }
    }
}
