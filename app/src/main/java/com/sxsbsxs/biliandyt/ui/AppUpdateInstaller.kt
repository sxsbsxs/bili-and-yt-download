package com.sxsbsxs.biliandyt.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipFile

data class AppUpdateAsset(
    val url: String,
    val name: String,
    val sha256: String
)

/** Downloads only HTTPS GitHub release APKs and verifies their SHA-256 before install. */
object AppUpdateInstaller {
    fun downloadVerified(context: Context, asset: AppUpdateAsset): File {
        require(asset.url.startsWith("https://github.com/") || asset.url.startsWith("https://objects.githubusercontent.com/")) {
            "更新文件必须来自 GitHub HTTPS 发布资源。"
        }
        require(asset.name.endsWith(".apk", ignoreCase = true)) { "发布资源不是 APK 文件。" }
        val expected = asset.sha256.removePrefix("sha256:").lowercase(Locale.ROOT)
        require(expected.matches(Regex("[a-f0-9]{64}"))) {
            "该 APK 没有可验证的 SHA-256 校验值，已阻止自动安装。"
        }

        val directory = File(context.cacheDir, "shared").apply {
            check(isDirectory || mkdirs()) { "无法创建更新缓存目录。" }
        }
        val safeName = asset.name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
        val target = File(directory, "update-$safeName")
        val partial = File(directory, target.name + ".part")
        val digest = MessageDigest.getInstance("SHA-256")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(asset.url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 45_000
                setRequestProperty("User-Agent", "BiliAndYtDownload-Android")
            }
            check(connection.responseCode in 200..299) { "下载更新失败：HTTP ${connection.responseCode}" }
            val finalUrl = connection.url.toString()
            require(finalUrl.startsWith("https://")) { "更新下载发生了不安全的 HTTP 跳转。" }
            val declaredLength = connection.contentLengthLong
            require(declaredLength in 1..(300L * 1024 * 1024)) { "APK 大小无效或超过 300 MB。" }
            connection.inputStream.use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 300L * 1024 * 1024) { "APK 超过 300 MB，已停止下载。" }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                    check(total == declaredLength) { "APK 下载不完整。" }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            check(actual == expected) { "APK SHA-256 校验失败，文件可能损坏或被篡改。" }
            ZipFile(partial).use { zip ->
                check(zip.getEntry("AndroidManifest.xml") != null) { "下载文件不是有效的 Android APK。" }
            }
            val archiveInfo = context.packageManager.getPackageArchiveInfo(partial.absolutePath, 0)
                ?: error("无法读取 APK 包信息。")
            check(archiveInfo.packageName == context.packageName) {
                "更新包的应用 ID 与当前安装版本不一致，已阻止安装。"
            }
            val currentInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val archiveVersion = if (Build.VERSION.SDK_INT >= 28) archiveInfo.longVersionCode else archiveInfo.versionCode.toLong()
            val currentVersion = if (Build.VERSION.SDK_INT >= 28) currentInfo.longVersionCode else currentInfo.versionCode.toLong()
            check(archiveVersion >= currentVersion) { "更新包版本低于当前安装版本，已阻止降级。" }
            if (target.exists()) check(target.delete()) { "无法替换旧更新文件。" }
            check(partial.renameTo(target)) { "无法保存已验证的 APK。" }
            return target
        } catch (failure: Exception) {
            partial.delete()
            throw failure
        } finally {
            connection?.disconnect()
        }
    }

    /** Returns false after opening the system permission page when install permission is missing. */
    fun launchInstaller(context: Context, apk: File): Boolean {
        require(apk.isFile && apk.canRead()) { "已验证的 APK 文件不存在。" }
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val permissionIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permissionIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = android.content.ClipData.newUri(context.contentResolver, apk.name, uri)
        }
        context.startActivity(intent)
        return true
    }
}
