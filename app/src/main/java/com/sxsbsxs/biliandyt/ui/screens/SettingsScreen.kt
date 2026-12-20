package com.sxsbsxs.biliandyt.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import androidx.compose.foundation.BorderStroke
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.settings.YoutubeCommandTemplate
import com.sxsbsxs.biliandyt.data.settings.YoutubePlayerClientProfile
import com.sxsbsxs.biliandyt.data.settings.YoutubePoTokenEntry
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpRunnerPatcher
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileStore
import java.util.UUID
import com.sxsbsxs.biliandyt.ui.theme.*

private enum class SettingsPage(val title: String, val subtitle: String, val icon: ImageVector) {
    ACCOUNTS("账号与登录", "Bilibili 扫码、YouTube Cookie 与账号状态", Icons.Outlined.AccountCircle),
    DOWNLOAD("下载任务", "最高画质、并发、队列与重复下载", Icons.Outlined.Download),
    NETWORK("网络与连接", "代理、IPv4、超时、重试和流量限制", Icons.Outlined.Wifi),
    PROCESSING("媒体处理", "视频、音频、字幕、封面和元数据", Icons.Outlined.VideoFile),
    FOLDERS("保存位置与文件名", "输出目录和文件名模板", Icons.Outlined.Folder),
    ADVANCED("高级解析", "YouTube 客户端、QuickJS/EJS、PO Token 与 Extractor 参数", Icons.Outlined.Tune),
    APPEARANCE("外观", "主题模式、动态颜色和强调色", Icons.Outlined.Palette),
    UPDATING("更新与组件", "应用版本与 yt-dlp 组件说明", Icons.Outlined.Update),
    ABOUT("关于", "项目、引擎和许可信息", Icons.Outlined.Info)
}

private fun SettingsPage.searchTerms(): String = when (this) {
    SettingsPage.ACCOUNTS -> "bilibili b站 youtube cookie 登录 登出 账号 账户 授权 二维码 扫码 导入凭证"
    SettingsPage.DOWNLOAD -> "画质 清晰度 自动最佳 best quality 并发 分段数 队列 同时任务 wifi 流量 计费网络 通知 失败 临时文件 归档 重复 覆盖 跳过 下载延迟 sleep"
    SettingsPage.NETWORK -> "代理 proxy ipv4 ipv6 超时 timeout socket 重试 retry 速度 限速 缓冲 buffer 证书 tls 网络 cookies cookie User-Agent header 请求间隔"
    SettingsPage.PROCESSING -> "音频 仅音频 mp3 m4a opus wav flac 码率 编码器 format id 格式排序 容器 mp4 mkv webm 字幕 手动 自动 语言 封面 缩略图 元数据 章节 分章 keyframe 描述 sponsorblock 歌词 lrc 烧录 dearrow"
    SettingsPage.FOLDERS -> "路径 目录 保存位置 文件名 命名 模板 后缀 输出 字符 音频模板 视频模板 按站点分目录 播放列表目录"
    SettingsPage.ADVANCED -> "播放器客户端 player client web safari android tv po token botguard ejs javascript quickjs extractor 参数 格式排序 format sort 命令模板 aria2c"
    SettingsPage.APPEARANCE -> "主题 亮色 暗色 深色 oled 系统 动态颜色 壁纸 强调色 accent"
    SettingsPage.UPDATING -> "版本 更新 release github yt-dlp python 组件 runtime quickjs"
    SettingsPage.ABOUT -> "项目 github 许可 license 开源 使用说明"
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    taskCount: Int,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    accent: Color?,
    onAccentChange: (Color?) -> Unit,
    defaultQuality: String,
    onDefaultQualityChange: (String) -> Unit,
    youtubeSettings: YoutubeDownloadSettings,
    onYoutubeSettingsChange: (YoutubeDownloadSettings) -> Unit,
    youtubeCookieSaved: Boolean,
    onYoutubeLogin: () -> Unit,
    onManageYoutubeCookies: () -> Unit,
    onYoutubeCookieImported: () -> Unit,
    onClearYoutubeCookie: () -> Unit,
    biliCookieSaved: Boolean,
    onBiliLogin: () -> Unit,
    onClearBiliCookie: () -> Unit,
    onCleanupTemporaryFiles: () -> Unit
) {
    var page by remember { mutableStateOf<SettingsPage?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var confirmClearAccount by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    var checkingAppUpdate by remember { mutableStateOf(false) }
    var checkingYtDlpUpdate by remember { mutableStateOf(false) }
    var appUpdateMessage by remember { mutableStateOf("尚未检查") }
    var ytDlpUpdateMessage by remember { mutableStateOf("尚未检查") }
    var latestAppRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var latestYtDlpRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var showComponentDetails by remember { mutableStateOf(false) }
    var showAdvancedFormatOptions by remember { mutableStateOf(false) }
    var developerOptionsExpanded by remember { mutableStateOf(false) }
    var confirmDisableCertificateCheck by remember { mutableStateOf(false) }
    var showMoreMediaOptions by remember { mutableStateOf(false) }
    var showAdvancedSubtitleOptions by remember { mutableStateOf(false) }
    var showThirdPartyLicenses by remember { mutableStateOf(false) }
    var selectedLicenseAsset by remember { mutableStateOf("THIRD_PARTY_NOTICES.md") }
    val thirdPartyLicenseChoices = remember {
        listOf(
            "THIRD_PARTY_NOTICES.md" to "组件清单",
            "licenses/GPL-3.0.txt" to "GPL-3.0",
            "licenses/Unlicense.txt" to "Unlicense",
            "licenses/QuickJS-NG-MIT.txt" to "MIT · QuickJS-NG"
        )
    }
    val thirdPartyLicenseText = remember(context, showThirdPartyLicenses, selectedLicenseAsset) {
        if (showThirdPartyLicenses) {
            AlertDialog(
                onDismissRequest = { showThirdPartyLicenses = false },
                title = { Text("第三方组件许可文本") },
                text = {
                    Column(
                        Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FlowRowCompat {
                            thirdPartyLicenseChoices.forEach { (asset, label) ->
                                FilterChip(
                                    selected = selectedLicenseAsset == asset,
                                    onClick = { selectedLicenseAsset = asset },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text(thirdPartyLicenseText, style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !importingBackupCookies,
                        onClick = {
                            scope.launch {
                                importingBackupCookies = true
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        youtubeCookieProfileStore.importYtdlnisBackupCookies(backup)
                                    }
                                }.onSuccess {
                                    onYoutubeCookieImported()
                                    transferMessage = "YouTube Cookie 已加密导入为配置：" + it.name
                                    pendingCookieBackup = null
                                }.onFailure {
                                    transferMessage = "Cookie 导入失败：" + (it.message ?: "备份中没有有效的 YouTube 登录凭证")
                                }
                                importingBackupCookies = false
                            }
                        }
                    ) { Text(if (importingBackupCookies) "正在导入…" else "确认导入并加密保存") }
                },
                dismissButton = {
                    TextButton(enabled = !importingBackupCookies, onClick = { pendingCookieBackup = null }) { Text("取消") }
                }
            )
        }
        if (confirmDisableCertificateCheck) {
            AlertDialog(
                onDismissRequest = { confirmDisableCertificateCheck = false },
                title = { Text("确认跳过 HTTPS 证书校验？") },
                text = { Text("这会使应用无法可靠验证服务器身份，可能暴露下载请求。仅在排查明确的证书问题时临时开启。") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDisableCertificateCheck = false
                        onYoutubeSettingsChange(youtubeSettings.copy(noCheckCertificates = true))
                    }) { Text("仍然开启") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDisableCertificateCheck = false }) { Text("取消") }
                }
            )
        }
        if (showThirdPartyLicenses) {
            AlertDialog(
                onDismissRequest = { showThirdPartyLicenses = false },
                title = { Text("第三方组件与许可") },
                text = {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("本应用包含或依赖以下开源组件：")
                        Text("yt-dlp 与 yt-dlp-ejs：Unlicense / 对应上游许可。\nhttps://github.com/yt-dlp/yt-dlp")
                        Text("YTDLnis yt-dlp 插件（DeArrow、Lyrics、BurnSubs、PO Token Bridge）：GPL-3.0。\nhttps://github.com/deniscerri/ytdlnis")
                        Text("aria2-next Android package：GPL-3.0。\nhttps://github.com/deniscerri/ytdlnis-packages")
                        Text("FFmpegKit-maintained：以随发行包提供的组件许可与声明为准。")
                        Text("第三方组件保留各自版权和许可。完整声明文件随项目源码提供：THIRD_PARTY_NOTICES.md。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                confirmButton = { TextButton(onClick = { showThirdPartyLicenses = false }) { Text("关闭") } },
                dismissButton = {
                    TextButton(onClick = { uriHandler.openUri("https://github.com/sxsbsxs/bili-and-yt-download/blob/fix/youtube-format-parse-settings-20261220/THIRD_PARTY_NOTICES.md") }) { Text("打开完整声明") }
                }
            )
        }
        if (confirmClearAccount != null) {
            val accountLabel = if (confirmClearAccount == "bili") "Bilibili" else "YouTube"
            AlertDialog(
                onDismissRequest = { confirmClearAccount = null },
                title = { Text("退出 $accountLabel 登录？") },
                text = { Text("将清除本机保存的 $accountLabel 登录凭证。之后需要重新登录才能使用账号权限。") },
                confirmButton = {
                    TextButton(onClick = {
                        val target = confirmClearAccount
                        confirmClearAccount = null
                        if (target == "bili") onClearBiliCookie() else onClearYoutubeCookie()
                    }) { Text("退出并清除") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmClearAccount = null }) { Text("取消") }
                }
            )
        }
    }
}

@Composable
private fun SettingsEntry(page: SettingsPage, summary: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = Color.Transparent
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                page.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(page.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
        }
    }
}

@Composable
private fun SettingsSwitchRow(title: String, detail: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AccountStatusRow(label: String, value: String, connected: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge,
            color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

private data class GitHubReleaseInfo(val tag: String, val url: String, val notes: String)

private fun fetchLatestGitHubRelease(owner: String, repository: String): GitHubReleaseInfo {
    val endpoint = URL("https://api.github.com/repos/" + owner + "/" + repository + "/releases/latest")
    val connection = endpoint.openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 12_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "BiliAndYtDownload-Android")
        val status = connection.responseCode
        if (status !in 200..299) throw IllegalStateException("GitHub API HTTP " + status)
        val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val json = JSONObject(body)
        val tag = json.optString("tag_name").trim()
        val url = json.optString("html_url").trim()
        require(tag.isNotBlank() && url.startsWith("https://github.com/")) { "GitHub 未返回有效的 Release 信息" }
        return GitHubReleaseInfo(tag, url, json.optString("body").trim())
    } finally { connection.disconnect() }
}

private fun isVersionNewer(candidate: String, current: String): Boolean {
    fun parts(value: String): List<Int> = Regex("""\d+""").findAll(value).take(4).mapNotNull { it.value.toIntOrNull() }.toList()
    val left = parts(candidate)
    val right = parts(current)
    if (left.isEmpty() || right.isEmpty()) return false
    for (index in 0 until maxOf(left.size, right.size)) {
        val a = left.getOrElse(index) { 0 }
        val b = right.getOrElse(index) { 0 }
        if (a != b) return a > b
    }
    return false
}