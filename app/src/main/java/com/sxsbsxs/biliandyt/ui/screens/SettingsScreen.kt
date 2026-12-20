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
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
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
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.sxsbsxs.biliandyt.data.settings.YoutubeCommandTemplate
import com.sxsbsxs.biliandyt.data.settings.YoutubePlayerClientProfile
import com.sxsbsxs.biliandyt.data.settings.YoutubePoTokenEntry
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpRunnerPatcher
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpRuntimeUpdater
import com.sxsbsxs.biliandyt.ui.AppUpdateAsset
import com.sxsbsxs.biliandyt.ui.AppUpdateInstaller
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileStore
import java.util.UUID
import com.sxsbsxs.biliandyt.ui.theme.*

private enum class SettingsPage(val title: String, val subtitle: String, val icon: ImageVector) {
    ACCOUNTS("账号与登录", "Bilibili 扫码、YouTube Cookie 与账号状态", Icons.Outlined.AccountCircle),
    DOWNLOAD("下载任务", "最高画质、并发、队列与重复下载", Icons.Outlined.Download),
    NETWORK("网络与连接", "代理、IPv4、超时、重试和流量限制", Icons.Outlined.Wifi),
    PROCESSING("媒体处理", "视频、音频、字幕、封面和元数据", Icons.Outlined.VideoFile),
    FOLDERS("保存位置与文件名", "输出目录和文件名模板", Icons.Outlined.Folder),
    ADVANCED("高级解析", "播放器兼容、登录验证与开发者选项", Icons.Outlined.Tune),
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
    youtubeAccountName: String? = null,
    youtubeAccountHandle: String? = null,
    youtubeAccountAvatar: String? = null,
    onYoutubeLogin: () -> Unit,
    onManageYoutubeCookies: () -> Unit,
    onYoutubeCookieImported: () -> Unit,
    onClearYoutubeCookie: () -> Unit,
    biliCookieSaved: Boolean,
    biliAccountName: String? = null,
    biliAccountFace: String? = null,
    onBiliLogin: () -> Unit,
    onClearBiliCookie: () -> Unit,
    onCleanupTemporaryFiles: () -> Unit,
    openUpdateOnStart: Boolean = false
) {
    var page by remember(openUpdateOnStart) { mutableStateOf<SettingsPage?>(if (openUpdateOnStart) SettingsPage.UPDATING else null) }
    var searchQuery by remember { mutableStateOf("") }
    var confirmClearAccount by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    var checkingAppUpdate by remember { mutableStateOf(false) }
    var installingAppUpdate by remember { mutableStateOf(false) }
    var checkingYtDlpUpdate by remember { mutableStateOf(false) }
    var installingYtDlpUpdate by remember { mutableStateOf(false) }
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
            runCatching {
                context.assets.open(selectedLicenseAsset).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrElse { "无法读取许可文本：${it.message ?: "未知错误"}" }
        } else ""
    }
    val settingsStore = remember(context) { AppSettingsStore(context) }
    val youtubeCookieProfileStore = remember(context) { YoutubeCookieProfileStore(context) }
    val downloadTreeUri by settingsStore.downloadTreeUri.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var transferMessage by remember { mutableStateOf("尚未导入或导出") }
    var pendingCookieBackup by remember { mutableStateOf<String?>(null) }
    var importingBackupCookies by remember { mutableStateOf(false) }
    val youtubeBackupCookieLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("无法读取备份文件")
                }
            }.onSuccess { backup ->
                val hasCookies = runCatching { JSONObject(backup).optJSONArray("cookies") != null }.getOrDefault(false)
                if (hasCookies) pendingCookieBackup = backup
                else transferMessage = "备份中没有 Cookie 数据。"
            }.onFailure { transferMessage = "读取备份失败：" + (it.message ?: "文件格式无效") }
        }
    }
    val exportSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) { settingsStore.exportSettingsJson() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                        ?: error("无法创建设置备份文件")
                }
            }.onSuccess { transferMessage = "设置备份已导出。" }
             .onFailure { transferMessage = "导出失败：" + (it.message ?: "未知错误") }
        }
    }
    val importSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("无法读取设置文件")
                }
                settingsStore.importSettingsJson(json)
            }.onSuccess { count -> transferMessage = "已读取 $count 项设置；无效或不支持的项目保留原值。" }
             .onFailure { transferMessage = "导入失败：" + (it.message ?: "文件格式无效") }
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.onSuccess {
                scope.launch { settingsStore.setDownloadTreeUri(uri.toString()) }
            }
        }
    }
    BackHandler { if (page != null) page = null else onBack() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = { if (page != null) page = null else onBack() }) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "返回")
            }
            Text(page?.title ?: "设置", style = MaterialTheme.typography.headlineMedium)
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (page == null) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("搜索设置") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) TextButton(onClick = { searchQuery = "" }) { Text("清除") }
                    },
                    shape = MaterialTheme.shapes.large,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = .55f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)
                    )
                )
                val matches: (SettingsPage) -> Boolean = {
                    searchQuery.isBlank() ||
                        (it.title + " " + it.subtitle + " " + it.searchTerms())
                            .contains(searchQuery.trim(), ignoreCase = true)
                }
                SettingsSectionTitle("下载设置")
                listOf(SettingsPage.DOWNLOAD, SettingsPage.NETWORK, SettingsPage.PROCESSING,
                    SettingsPage.FOLDERS, SettingsPage.ADVANCED).filter(matches).forEach { entry ->
                    SettingsEntry(entry, entry.subtitle) { page = entry }
                }
                SettingsSectionTitle("账号与应用")
                listOf(SettingsPage.ACCOUNTS, SettingsPage.APPEARANCE, SettingsPage.UPDATING,
                    SettingsPage.ABOUT).filter(matches).forEach { entry ->
                    SettingsEntry(
                        entry,
                        if (entry == SettingsPage.ACCOUNTS) {
                            "${if (biliCookieSaved) "Bilibili 已保存 Cookie" else "Bilibili 未登录"} · ${if (youtubeCookieSaved) "YouTube 已保存 Cookie" else "YouTube 未登录"}"
                        } else entry.subtitle
                    ) { page = entry }
                }
                val allPages = listOf(SettingsPage.DOWNLOAD, SettingsPage.NETWORK, SettingsPage.PROCESSING,
                    SettingsPage.FOLDERS, SettingsPage.ADVANCED, SettingsPage.ACCOUNTS,
                    SettingsPage.APPEARANCE, SettingsPage.UPDATING, SettingsPage.ABOUT)
                if (allPages.none(matches)) {
                    Text("没有找到匹配的设置项", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(20.dp))
            } else {
                when (page) {
                    SettingsPage.ACCOUNTS -> {
                        SettingsGroup("Bilibili") {
                            AccountStatusRow("登录状态", when { !biliCookieSaved -> "未登录"; !biliAccountName.isNullOrBlank() -> "已登录 · $biliAccountName"; else -> "已保存 Cookie" }, biliCookieSaved)
                            if (biliCookieSaved && !biliAccountName.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!biliAccountFace.isNullOrBlank()) {
                                        AsyncImage(
                                            model = biliAccountFace,
                                            contentDescription = "Bilibili 账号头像",
                                            modifier = Modifier.size(42.dp),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Text(biliAccountName, style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            Text("使用手机客户端扫描二维码登录。登录凭证经过 Android Keystore 加密后保存在本机。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = onBiliLogin, modifier = Modifier.fillMaxWidth()) {
                                Text(if (biliCookieSaved) "重新扫码登录" else "扫码登录")
                            }
                            if (biliCookieSaved) {
                                TextButton(onClick = { confirmClearAccount = "bili" }, modifier = Modifier.fillMaxWidth()) {
                                    Text("退出登录并清除凭证")
                                }
                            }
                        }
                        SettingsGroup("YouTube") {
                            AccountStatusRow("登录状态", when { !youtubeCookieSaved -> "未登录"; !youtubeAccountName.isNullOrBlank() -> "已登录 · $youtubeAccountName"; else -> "已保存 Cookie" }, youtubeCookieSaved)
                            if (youtubeCookieSaved && !youtubeAccountName.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!youtubeAccountAvatar.isNullOrBlank()) {
                                        AsyncImage(
                                            model = youtubeAccountAvatar,
                                            contentDescription = "YouTube 账号头像",
                                            modifier = Modifier.size(42.dp),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(youtubeAccountName, style = MaterialTheme.typography.titleSmall)
                                        youtubeAccountHandle?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { youtubeBackupCookieLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("从 YTDLnis 备份迁移 YouTube Cookie") }
                            Text("使用内置 WebView 登录 Google / YouTube。支持多个 Cookie 配置、Netscape 文件导入和剪贴板导入；Cookie 内容使用 Android Keystore 加密。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = onYoutubeLogin, modifier = Modifier.fillMaxWidth()) {
                                Text(if (youtubeCookieSaved) "网页登录 / 新建 Cookie 配置" else "应用内登录")
                            }
                            OutlinedButton(onClick = onManageYoutubeCookies, modifier = Modifier.fillMaxWidth()) {
                                Text("管理 Cookie 配置")
                            }
                            if (youtubeCookieSaved) {
                                TextButton(onClick = { confirmClearAccount = "youtube" }, modifier = Modifier.fillMaxWidth()) {
                                    Text("退出登录并清除凭证")
                                }
                            }
                        }
                    }
                    SettingsPage.DOWNLOAD -> {
                        var concurrentDraft by remember(youtubeSettings.maxConcurrentDownloads) {
                            mutableFloatStateOf(youtubeSettings.maxConcurrentDownloads.toFloat())
                        }
                        var fragmentDraft by remember(youtubeSettings.maxConcurrentConnections) {
                            mutableFloatStateOf(youtubeSettings.maxConcurrentConnections.toFloat())
                        }
                        SettingsGroup("画质与分段") {
                            SettingsSwitchRow(
                                "默认最高画质",
                                "自动选择当前账号和源站允许获取的最高视频与音频格式。",
                                defaultQuality == "BEST"
                            ) {
                                onDefaultQualityChange(if (it) "BEST" else "1080P")
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("并发分段数", style = MaterialTheme.typography.bodyMedium)
                                    Text("同时请求视频分段；过高可能触发源站限流。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(fragmentDraft.toInt().toString(), style = MaterialTheme.typography.titleLarge)
                            }
                            Slider(
                                value = fragmentDraft,
                                onValueChange = {
                                    fragmentDraft = it
                                    val value = it.toInt().coerceIn(1, 256)
                                    if (value != youtubeSettings.maxConcurrentConnections) {
                                        onYoutubeSettingsChange(youtubeSettings.copy(maxConcurrentConnections = value))
                                    }
                                },
                                valueRange = 1f..256f,
                                steps = 0
                            )
                        }
                        SettingsGroup("通用下载行为") {
                            SettingsSwitchRow("仅在 Wi-Fi 下载", "新任务默认仅在 Wi-Fi 下启动。", youtubeSettings.wifiOnly) {
                                onYoutubeSettingsChange(youtubeSettings.copy(wifiOnly = it))
                            }
                            SettingsSwitchRow("下载完成通知", "任务成功完成后发送系统通知。", youtubeSettings.notifyOnCompletion) {
                                onYoutubeSettingsChange(youtubeSettings.copy(notifyOnCompletion = it))
                            }
                            SettingsSwitchRow("失败时清理临时文件", "任务失败后删除该任务未完成的 .part / 分片临时文件；暂停时保留断点。", youtubeSettings.cleanupPartialFiles) {
                                onYoutubeSettingsChange(youtubeSettings.copy(cleanupPartialFiles = it))
                            }
                        }
                        SettingsGroup("YouTube 下载行为") {
                            SettingsSwitchRow("下载归档", "记录已成功下载的 YouTube 视频，后续可按归档跳过重复项目。", youtubeSettings.downloadArchive) {
                                onYoutubeSettingsChange(youtubeSettings.copy(downloadArchive = it))
                            }

                            var archiveName by remember(youtubeSettings.downloadArchiveFileName) {
                                mutableStateOf(youtubeSettings.downloadArchiveFileName)
                            }
                            OutlinedTextField(
                                value = archiveName,
                                onValueChange = {
                                    archiveName = it
                                    runCatching { YoutubeSettingsValidation.normalizeArchiveFileName(it) }
                                        .onSuccess { normalized ->
                                            if (normalized == it) onYoutubeSettingsChange(
                                                youtubeSettings.copy(downloadArchiveFileName = normalized)
                                            )
                                        }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("归档文件名") },
                                supportingText = {
                                    Text("保存在应用私有目录；仅允许字母、数字、点、下划线和连字符。默认 yt-dlp-download-archive.txt。")
                                },
                                singleLine = true
                            )
                            Text("YouTube 重复任务策略", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("overwrite" to "覆盖", "skip" to "跳过").forEach { (value, label) ->
                                    FilterChip(selected = youtubeSettings.duplicatePolicy == value,
                                        onClick = { onYoutubeSettingsChange(youtubeSettings.copy(duplicatePolicy = value)) },
                                        label = { Text(label) })
                                }
                            }
                        }

                        SettingsGroup("同时运行的下载任务") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("同时运行的任务", style = MaterialTheme.typography.bodyMedium)
                                    Text("控制同时运行的下载任务数量。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(concurrentDraft.toInt().toString(), style = MaterialTheme.typography.titleLarge)
                            }
                            Slider(
                                value = concurrentDraft,
                                onValueChange = { concurrentDraft = it },
                                onValueChangeFinished = {
                                    val value = concurrentDraft.toInt().coerceIn(1, 10)
                                    if (value != youtubeSettings.maxConcurrentDownloads) {
                                        onYoutubeSettingsChange(youtubeSettings.copy(maxConcurrentDownloads = value))
                                    }
                                },
                                valueRange = 1f..10f,
                                steps = 0
                            )
                        }







                    }
                    SettingsPage.FOLDERS -> {
                        SettingsGroup("下载保存位置") {
                            InfoRow(
                                "当前保存方式",
                                if (downloadTreeUri.isNullOrBlank()) {
                                    if (android.os.Build.VERSION.SDK_INT >= 29) "公共下载目录（MediaStore）" else "应用专属目录（Android 9 及更早版本）"
                                } else "已授权公共目录（SAF）"
                            )
                            if (downloadTreeUri.isNullOrBlank()) {
                                InfoRow(
                                    "默认目录",
                                    if (android.os.Build.VERSION.SDK_INT >= 29) "Download/BiliAndYtDownload" else
                                        (context.getExternalFilesDir("downloads")?.absolutePath ?: context.filesDir.absolutePath)
                                )
                            } else {
                                InfoRow("所选目录", runCatching {
                                    Uri.parse(downloadTreeUri).lastPathSegment.orEmpty().substringAfterLast(':').ifBlank { "已授权目录" }
                                }.getOrDefault("已授权目录"))
                            }
                            OutlinedButton(onClick = { folderPicker.launch(downloadTreeUri?.let { Uri.parse(it) }) }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (downloadTreeUri.isNullOrBlank()) "选择其他公共目录" else "更改保存目录")
                            }
                            if (!downloadTreeUri.isNullOrBlank()) {
                                TextButton(onClick = {
                                    scope.launch { settingsStore.setDownloadTreeUri(null) }
                                }, modifier = Modifier.fillMaxWidth()) { Text("恢复默认下载目录") }
                            }
                            Text("下载和音视频合并先在应用内部临时目录完成，再发布到公共下载目录或所选 SAF 目录。所选目录权限失效或写入失败时，任务会明确报错，不会静默改存到其他位置。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                                                SettingsGroup("文件名") {
                            SettingsSwitchRow("限制 YouTube 文件名字符", "将不兼容字符替换为下划线；Bilibili 文件名会由其引擎单独清理。",
                                youtubeSettings.restrictFilenames) {
                                onYoutubeSettingsChange(youtubeSettings.copy(restrictFilenames = it))
                            }
                        }
                        SettingsGroup("Bilibili 文件名模板") {
                            val filenameTokens = listOf(
                                "{title}" to "标题", "{uploader}" to "UP主", "{part}" to "分P",
                                "{quality}" to "画质", "{date}" to "日期", "{id}" to "视频 ID"
                            )
                            var biliVideoTemplate by remember(youtubeSettings.biliVideoNameTemplate) {
                                mutableStateOf(youtubeSettings.biliVideoNameTemplate)
                            }
                            OutlinedTextField(
                                value = biliVideoTemplate,
                                onValueChange = {
                                    biliVideoTemplate = it
                                    onYoutubeSettingsChange(youtubeSettings.copy(biliVideoNameTemplate = it))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("视频文件名模板") },
                                supportingText = { Text("输入框失焦前即自动保存。点击下方变量可插入；AV 号前缀由应用自动保留。") },
                                singleLine = true
                            )
                            FlowRowCompat {
                                filenameTokens.forEach { (token, label) ->
                                    FilterChip(selected = false, onClick = {
                                        biliVideoTemplate += token
                                        onYoutubeSettingsChange(youtubeSettings.copy(biliVideoNameTemplate = biliVideoTemplate))
                                    }, label = { Text(label) })
                                }
                            }
                            val videoFilenamePreview = remember(biliVideoTemplate) {
                                "AV170001-" + com.sxsbsxs.biliandyt.storage.FileNameTemplate.render(
                                    biliVideoTemplate,
                                    com.sxsbsxs.biliandyt.storage.FileNameContext(
                                        title = "猫和老鼠名场面",
                                        uploader = "官方频道",
                                        part = "第 1 P",
                                        quality = "1080P",
                                        date = "2026-12-20",
                                        id = "170001"
                                    ),
                                    "mp4"
                                )
                            }
                            Text(
                                "效果预览：$videoFilenamePreview",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            var biliAudioTemplate by remember(youtubeSettings.biliAudioNameTemplate) {
                                mutableStateOf(youtubeSettings.biliAudioNameTemplate)
                            }
                            OutlinedTextField(
                                value = biliAudioTemplate,
                                onValueChange = {
                                    biliAudioTemplate = it
                                    onYoutubeSettingsChange(youtubeSettings.copy(biliAudioNameTemplate = it))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("音频文件名模板") },
                                supportingText = { Text("仅音频模式使用；与视频模板共用变量，输入后自动保存。") },
                                singleLine = true
                            )
                            FlowRowCompat {
                                filenameTokens.forEach { (token, label) ->
                                    FilterChip(selected = false, onClick = {
                                        biliAudioTemplate += token
                                        onYoutubeSettingsChange(youtubeSettings.copy(biliAudioNameTemplate = biliAudioTemplate))
                                    }, label = { Text(label) })
                                }
                            }
                            val audioFilenamePreview = remember(biliAudioTemplate) {
                                "AV170001-" + com.sxsbsxs.biliandyt.storage.FileNameTemplate.render(
                                    biliAudioTemplate,
                                    com.sxsbsxs.biliandyt.storage.FileNameContext(
                                        title = "猫和老鼠名场面",
                                        uploader = "官方频道",
                                        part = "第 1 P",
                                        quality = "音频",
                                        date = "2026-12-20",
                                        id = "170001"
                                    ),
                                    "m4a"
                                )
                            }
                            Text(
                                "音频效果预览：$audioFilenamePreview",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "旧版中文变量仍兼容：{视频标题}、{分P标题}、{UP主}、{质量}、{日期}、{视频ID}。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SettingsGroup("YouTube 文件名模板") {
                            var outputTemplate by remember(youtubeSettings.youtubeOutputTemplate) {
                                mutableStateOf(youtubeSettings.youtubeOutputTemplate)
                            }
                            var outputTemplateError by remember { mutableStateOf<String?>(null) }
                            OutlinedTextField(
                                value = outputTemplate,
                                onValueChange = {
                                    outputTemplate = it
                                    outputTemplateError = null
                                    runCatching { YoutubeSettingsValidation.normalizeYoutubeOutputTemplate(it) }
                                        .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(youtubeOutputTemplate = it)) }
                                        .onFailure { outputTemplateError = it.message ?: "文件名模板无效" }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("输出模板") },
                                singleLine = true,
                                isError = outputTemplateError != null,
                                supportingText = {
                                    Text(outputTemplateError ?: "Bilibili 与 YouTube 共用变量：{title}、{uploader}、{part}、{quality}、{date}、{id}；仍兼容 yt-dlp 原生字段。")
                                }
                            )
                            Text("点击片段可追加到模板：", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                listOf("{title}" to "标题", "{uploader}" to "上传者", "{part}" to "分P/序号", "{quality}" to "画质", "{date}" to "日期", "{id}" to "视频 ID").forEach { (token, label) ->
                                    FilterChip(selected = false, onClick = {
                                        outputTemplate += token
                                        runCatching { YoutubeSettingsValidation.normalizeYoutubeOutputTemplate(outputTemplate) }
                                            .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(youtubeOutputTemplate = it)) }
                                    }, label = { Text(label) })
                                }
                            }
                            val youtubeVideoPreview = remember(outputTemplate) {
                                if (outputTemplate.contains("%(")) {
                                    "预览：视频标题-上传者-01.mp4（yt-dlp 原生字段由源站提供）"
                                } else {
                                    "预览：" + com.sxsbsxs.biliandyt.storage.FileNameTemplate.render(
                                        outputTemplate,
                                        com.sxsbsxs.biliandyt.storage.FileNameContext(
                                            title = "猫和老鼠名场面",
                                            uploader = "官方频道",
                                            part = "01",
                                            quality = "1080p",
                                            date = "2026-12-20",
                                            id = "rrR2t9VhHUM"
                                        ),
                                        "mp4"
                                    )
                                }
                            }
                            Text(youtubeVideoPreview, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            var audioTemplate by remember(youtubeSettings.youtubeAudioOutputTemplate) {
                                mutableStateOf(youtubeSettings.youtubeAudioOutputTemplate)
                            }
                            OutlinedTextField(
                                value = audioTemplate,
                                onValueChange = {
                                    audioTemplate = it
                                    runCatching { YoutubeSettingsValidation.normalizeYoutubeOutputTemplate(it) }
                                        .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(youtubeAudioOutputTemplate = it)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("音频输出模板") },
                                supportingText = { Text("音频模式单独使用；与 Bilibili 模板共用变量，也兼容 yt-dlp 原生字段。") },
                                singleLine = true
                            )
                            Text("点击变量可追加到音频模板：", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                listOf("{title}" to "标题", "{uploader}" to "上传者", "{part}" to "分P/序号", "{quality}" to "画质", "{date}" to "日期", "{id}" to "视频 ID").forEach { (token, label) ->
                                    FilterChip(selected = false, onClick = {
                                        audioTemplate += token
                                        runCatching { YoutubeSettingsValidation.normalizeYoutubeOutputTemplate(audioTemplate) }
                                            .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(youtubeAudioOutputTemplate = it)) }
                                    }, label = { Text(label) })
                                }
                            }
                            Text(
                                "音频预览：" + com.sxsbsxs.biliandyt.storage.FileNameTemplate.render(
                                    audioTemplate,
                                    com.sxsbsxs.biliandyt.storage.FileNameContext(
                                        title = "猫和老鼠名场面",
                                        uploader = "官方频道",
                                        part = "01",
                                        quality = "音频",
                                        date = "2026-12-20",
                                        id = "rrR2t9VhHUM"
                                    ),
                                    "m4a"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SettingsSwitchRow(
                                "按站点建立子目录",
                                "使用 yt-dlp 的 extractor_key 字段建立子目录。",
                                youtubeSettings.splitOutputByExtractor
                            ) {
                                onYoutubeSettingsChange(youtubeSettings.copy(splitOutputByExtractor = it))
                            }
                            SettingsSwitchRow(
                                "按播放列表标题建立子目录",
                                "播放列表任务会使用 playlist_title 字段建立子目录；单视频仍保存在当前下载目录。",
                                youtubeSettings.splitOutputByPlaylist
                            ) {
                                onYoutubeSettingsChange(youtubeSettings.copy(splitOutputByPlaylist = it))
                            }
                        }
                    }
                    SettingsPage.NETWORK -> {
                        SettingsGroup("网络类型") {
                            SettingsSwitchRow("允许计费网络",
                                "关闭后只在非计费网络运行；“仅 Wi-Fi 下载”优先级更高。",
                                youtubeSettings.meteredNetworks) {
                                onYoutubeSettingsChange(youtubeSettings.copy(meteredNetworks = it))
                            }
                        }
                        var proxyDraft by remember(youtubeSettings.proxy) { mutableStateOf(youtubeSettings.proxy) }
                        var proxyError by remember { mutableStateOf<String?>(null) }
                        SettingsGroup("YouTube 身份与请求头") {
                            SettingsSwitchRow(
                                "解析与下载时使用已保存 Cookie",
                                "关闭后仍保留已保存登录信息，但 yt-dlp 不会在请求中携带它。",
                                youtubeSettings.useCookies
                            ) {
                                onYoutubeSettingsChange(youtubeSettings.copy(useCookies = it))
                            }
                            var customUserAgent by remember(youtubeSettings.customUserAgent) {
                                mutableStateOf(youtubeSettings.customUserAgent)
                            }
                            OutlinedTextField(
                                value = customUserAgent,
                                onValueChange = {
                                    customUserAgent = it
                                    runCatching { YoutubeSettingsValidation.normalizeUserAgent(it) }
                                        .onSuccess { normalized ->
                                            onYoutubeSettingsChange(youtubeSettings.copy(customUserAgent = normalized))
                                        }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("自定义 User-Agent") },
                                placeholder = { Text("留空使用 yt-dlp 默认值") },
                                singleLine = true
                            )
                        }
                                                SettingsGroup("YouTube 网络连接") {
                            OutlinedTextField(
                                value = proxyDraft,
                                onValueChange = {
                                    proxyDraft = it
                                    proxyError = null
                                    runCatching { YoutubeSettingsValidation.normalizeProxy(it) }
                                        .onSuccess { normalized ->
                                            onYoutubeSettingsChange(youtubeSettings.copy(proxy = normalized))
                                        }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("代理地址") },
                                placeholder = { Text("http://主机:端口 或 socks5://主机:端口") },
                                supportingText = { Text("支持 HTTP(S) 和 SOCKS5，留空为直连。") },
                                singleLine = true
                            )
                            if (proxyError != null) Text(proxyError.orEmpty(), color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall)
                            Text(if (youtubeSettings.proxy.isBlank()) "当前为直连模式" else "应用内代理已配置（凭证不会在此处显示）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                                                SettingsGroup("YouTube 传输与重试") {
                            Text("下载间隔：${youtubeSettings.downloadDelaySeconds} 秒", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = youtubeSettings.downloadDelaySeconds.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(downloadDelaySeconds = it.toInt())) },
                                valueRange = 0f..60f,
                                steps = 0
                            )
                            Text(
                                "限制 YouTube 任务的启动频率；对单个视频任务无效。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("请求重试：${youtubeSettings.retries} 次", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.retries.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(retries = it.toInt())) },
                                valueRange = 0f..100f, steps = 0)
                            Text("HLS/DASH 分片重试：${youtubeSettings.fragmentRetries} 次", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.fragmentRetries.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(fragmentRetries = it.toInt())) },
                                valueRange = 0f..100f, steps = 0)
                            Text("连接超时：${youtubeSettings.socketTimeoutSeconds} 秒", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.socketTimeoutSeconds.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(socketTimeoutSeconds = it.toInt())) },
                                valueRange = 5f..300f, steps = 0)
                            SettingsSwitchRow("YouTube 优先使用 IPv4", "解析和下载时不尝试 IPv6；部分网络环境下可能更稳定。", youtubeSettings.forceIpv4) {
                                onYoutubeSettingsChange(youtubeSettings.copy(forceIpv4 = it))
                            }
                            SettingsSwitchRow("跳过证书校验", "会降低 HTTPS 连接安全性；开启前需要再次确认。", youtubeSettings.noCheckCertificates) {
                                if (it) confirmDisableCertificateCheck = true
                                else onYoutubeSettingsChange(youtubeSettings.copy(noCheckCertificates = false))
                            }
                            var rate by remember(youtubeSettings.rateLimit) { mutableStateOf(youtubeSettings.rateLimit) }
                            var buffer by remember(youtubeSettings.bufferSize) { mutableStateOf(youtubeSettings.bufferSize) }
                            OutlinedTextField(rate, {
                                rate = it
                                runCatching {
                                    YoutubeSettingsValidation.normalizeRate(it)
                                    YoutubeSettingsValidation.normalizeBuffer(buffer)
                                }.onSuccess {
                                    onYoutubeSettingsChange(youtubeSettings.copy(rateLimit = rate.trim(), bufferSize = buffer.trim()))
                                }
                            }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("全局下载速度上限") }, placeholder = { Text("例如 2M；同时限制 Bilibili 和 YouTube；留空不限速") }, singleLine = true)
                            OutlinedTextField(buffer, {
                                buffer = it
                                runCatching {
                                    YoutubeSettingsValidation.normalizeRate(rate)
                                    YoutubeSettingsValidation.normalizeBuffer(it)
                                }.onSuccess {
                                    onYoutubeSettingsChange(youtubeSettings.copy(rateLimit = rate.trim(), bufferSize = buffer.trim()))
                                }
                            }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("YouTube 接收缓冲区大小") }, placeholder = { Text("例如 16M，留空使用默认值") }, singleLine = true)
                        }
                    }
                    SettingsPage.PROCESSING -> {
                                                SettingsGroup("Bilibili 下载行为") {
                            Text("以下选项保存为默认值；只有引擎已实现的选项才会参与下载，不会把未支持的功能伪装成已生效。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SettingsSwitchRow("自动刷新过期播放地址", "播放地址失效时重新请求源站信息。", youtubeSettings.autoRefreshExpiredUrls) {
                                onYoutubeSettingsChange(youtubeSettings.copy(autoRefreshExpiredUrls = it))
                            }
                            Text("Bilibili 下载重试次数：${youtubeSettings.biliRetryCount}", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = youtubeSettings.biliRetryCount.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(biliRetryCount = it.toInt())) },
                                valueRange = 0f..20f,
                                steps = 19
                            )
                            SettingsSwitchRow("默认下载封面", "为新任务保存视频封面。", youtubeSettings.biliDownloadCover) {
                                onYoutubeSettingsChange(youtubeSettings.copy(biliDownloadCover = it))
                            }
                            SettingsSwitchRow("默认下载弹幕", "下载视频弹幕，可保存原始 XML 或转换为 ASS 字幕。", youtubeSettings.biliDownloadDanmaku) {
                                onYoutubeSettingsChange(youtubeSettings.copy(biliDownloadDanmaku = it))
                            }
                            if (youtubeSettings.biliDownloadDanmaku) {
                                Text("弹幕文件格式", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    listOf("xml" to "原始 XML", "ass" to "ASS 字幕").forEach { (value, label) ->
                                        FilterChip(
                                            selected = youtubeSettings.biliDanmakuFormat == value,
                                            onClick = { onYoutubeSettingsChange(youtubeSettings.copy(biliDanmakuFormat = value)) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                                if (youtubeSettings.biliDanmakuFormat == "ass") {
                                    SettingsSwitchRow("将弹幕烧录进视频", "重新编码视频并把弹幕画面写入成品；会增加封装时间和文件体积。", youtubeSettings.biliBurnDanmaku) {
                                        onYoutubeSettingsChange(youtubeSettings.copy(biliBurnDanmaku = it))
                                    }
                                }
                            }
                            SettingsSwitchRow("默认下载字幕", "下载 Bilibili 提供的字幕，可保留 JSON 或转换为 SRT / ASS。", youtubeSettings.biliDownloadSubtitles) {
                                onYoutubeSettingsChange(youtubeSettings.copy(biliDownloadSubtitles = it))
                            }
                            if (youtubeSettings.biliDownloadSubtitles) {
                                Text("字幕文件格式", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    listOf("json" to "原始 JSON", "srt" to "SRT", "ass" to "ASS").forEach { (value, label) ->
                                        FilterChip(
                                            selected = youtubeSettings.biliSubtitleFormat == value,
                                            onClick = { onYoutubeSettingsChange(youtubeSettings.copy(biliSubtitleFormat = value)) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                            Text("Bilibili 独立输出容器", style = MaterialTheme.typography.titleSmall)
                            Text("仅影响 Bilibili 文件；DASH 按此封装，DURL 会在需要时重封装或转码。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                YoutubeDownloadSettings.biliOutputContainers.forEach { value ->
                                    FilterChip(
                                        selected = youtubeSettings.biliOutputContainer == value,
                                        onClick = { onYoutubeSettingsChange(youtubeSettings.copy(biliOutputContainer = value)) },
                                        label = { Text(value.uppercase()) }
                                    )
                                }
                            }
                            Text("视频编码偏好（B站 / YouTube）", style = MaterialTheme.typography.titleSmall)
                            Text("统一控制两个下载引擎的视频编码倾向。AVC / H.264 兼容性最好；不确定设备支持时请选择 AVC。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                listOf("avc" to "AVC / H.264", "hevc" to "HEVC / H.265", "av1" to "AV1", "any" to "不限制").forEach { (key, label) ->
                                    FilterChip(selected = youtubeSettings.preferredVideoCodec == key,
                                        onClick = {
                                            onYoutubeSettingsChange(youtubeSettings.copy(
                                                preferredVideoCodec = key,
                                                preferredYoutubeVideoCodec = key
                                            ))
                                        },
                                        label = { Text(label) })
                                }
                            }
                        }
                                                SettingsGroup("媒体格式") {
                            Text("下载类型", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                FilterChip(
                                    selected = youtubeSettings.downloadMode == YoutubeDownloadSettings.VIDEO,
                                    onClick = { onYoutubeSettingsChange(youtubeSettings.copy(downloadMode = YoutubeDownloadSettings.VIDEO)) },
                                    label = { Text("视频 + 音频") }
                                )
                                FilterChip(
                                    selected = youtubeSettings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY,
                                    onClick = { onYoutubeSettingsChange(youtubeSettings.copy(downloadMode = YoutubeDownloadSettings.AUDIO_ONLY)) },
                                    label = { Text("仅音频") }
                                )
                            }
                            Text("YouTube 视频合并容器", style = MaterialTheme.typography.titleSmall)
                            Text("MP4 兼容性最好；Bilibili 输出容器在上方单独设置。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                YoutubeDownloadSettings.containers.forEach { value ->
                                    FilterChip(
                                        selected = youtubeSettings.container == value,
                                        onClick = { onYoutubeSettingsChange(youtubeSettings.copy(container = value)) },
                                        label = { Text(value.uppercase()) }
                                    )
                                }
                            }
                            if (youtubeSettings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY) {
                                Text("音频格式", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    YoutubeDownloadSettings.audioFormats.forEach { value ->
                                        FilterChip(
                                            selected = youtubeSettings.audioFormat == value,
                                            onClick = { onYoutubeSettingsChange(youtubeSettings.copy(audioFormat = value)) },
                                            label = { Text(value.uppercase()) }
                                        )
                                    }
                                }
                                Text("音频码率", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    YoutubeDownloadSettings.audioQualities.forEach { value ->
                                        FilterChip(
                                            selected = youtubeSettings.audioQuality == value,
                                            onClick = { onYoutubeSettingsChange(youtubeSettings.copy(audioQuality = value)) },
                                            label = { Text("${value}k") }
                                        )
                                    }
                                }
                            }
                        }
                        SettingsGroup("YouTube 音频与高级格式") {
                            Text("视频编码已与 B站共用上方的「视频编码偏好」。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { showAdvancedFormatOptions = !showAdvancedFormatOptions },
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (showAdvancedFormatOptions) "收起高级格式选项" else "高级格式选项")
                            }
                            if (showAdvancedFormatOptions) {
                            SettingsSwitchRow(
                                "仅在音频模式转换格式",
                                "关闭时保留源站音轨容器；开启后按上方选择的 MP3、M4A、Opus 等格式转换。",
                                youtubeSettings.convertAudioFormat
                            ) {
                                onYoutubeSettingsChange(youtubeSettings.copy(convertAudioFormat = it))
                            }
                            Text("音频编码偏好", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("any" to "不限", "aac" to "AAC", "opus" to "Opus", "vorbis" to "Vorbis", "mp3" to "MP3", "flac" to "FLAC")
                                    .forEach { (key, label) ->
                                        FilterChip(
                                            selected = youtubeSettings.preferredYoutubeAudioCodec == key,
                                            onClick = { onYoutubeSettingsChange(youtubeSettings.copy(preferredYoutubeAudioCodec = key)) },
                                            label = { Text(label) }
                                        )
                                    }
                            }
                            var preferredVideoId by remember(youtubeSettings.preferredVideoFormatId) {
                                mutableStateOf(youtubeSettings.preferredVideoFormatId)
                            }
                            OutlinedTextField(
                                value = preferredVideoId,
                                onValueChange = { value ->
                                    preferredVideoId = value
                                    runCatching { YoutubeSettingsValidation.normalizeFormatId(value) }
                                        .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(preferredVideoFormatId = it)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("首选视频格式 ID / 选择器") },
                                supportingText = { Text("留空自动选择；可填 137，也可填 yt-dlp 格式选择器。") },
                                singleLine = true
                            )
                            var preferredAudioId by remember(youtubeSettings.preferredAudioFormatId) {
                                mutableStateOf(youtubeSettings.preferredAudioFormatId)
                            }
                            OutlinedTextField(
                                value = preferredAudioId,
                                onValueChange = { value ->
                                    preferredAudioId = value
                                    runCatching { YoutubeSettingsValidation.normalizeFormatId(value) }
                                        .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(preferredAudioFormatId = it)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("首选音频格式 ID / 选择器") },
                                supportingText = { Text("留空自动选择；可填 251 等源站格式 ID。") },
                                singleLine = true
                            )
                            SettingsSwitchRow(
                                "按音频 / 视频分别排序",
                                "将不同排序表达式应用于音频下载和视频下载。任务级手动格式选择优先级更高。",
                                youtubeSettings.formatSortingEnabled
                            ) {
                                onYoutubeSettingsChange(youtubeSettings.copy(formatSortingEnabled = it))
                            }
                            if (youtubeSettings.formatSortingEnabled) {
                                var videoSort by remember(youtubeSettings.videoFormatSort) {
                                    mutableStateOf(youtubeSettings.videoFormatSort)
                                }
                                OutlinedTextField(
                                    value = videoSort,
                                    onValueChange = { value ->
                                        videoSort = value
                                        runCatching { YoutubeSettingsValidation.normalizeFormatSort(value) }
                                            .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(videoFormatSort = it)) }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("视频格式排序") },
                                    placeholder = { Text("+res,+fps,+vcodec") },
                                    singleLine = true
                                )
                                var audioSort by remember(youtubeSettings.audioFormatSort) {
                                    mutableStateOf(youtubeSettings.audioFormatSort)
                                }
                                OutlinedTextField(
                                    value = audioSort,
                                    onValueChange = { value ->
                                        audioSort = value
                                        runCatching { YoutubeSettingsValidation.normalizeFormatSort(value) }
                                            .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(audioFormatSort = it)) }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("音频格式排序") },
                                    placeholder = { Text("+abr,+asr,+acodec") },
                                    singleLine = true
                                )
                            }
                            }
                        }
                        SettingsGroup("字幕") {
                            SettingsSwitchRow(
                                "保存手动字幕",
                                "保存视频源站提供的字幕文件；有些视频没有字幕，或只提供特定语言。",
                                youtubeSettings.writeSubtitles
                            ) {
                                onYoutubeSettingsChange(youtubeSettings.copy(writeSubtitles = it))
                            }
                            var manualSubtitleLanguages by remember(youtubeSettings.subtitleLanguages) {
                                mutableStateOf(youtubeSettings.subtitleLanguages)
                            }
                            OutlinedTextField(
                                value = manualSubtitleLanguages,
                                onValueChange = { value ->
                                    manualSubtitleLanguages = value
                                    runCatching { YoutubeSettingsValidation.normalizeSubtitleLanguages(value) }
                                        .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(subtitleLanguages = it)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("手动字幕语言") },
                                supportingText = {
                                    Text("填 all 表示全部语言，也可以用逗号指定，例如 zh-Hans,en。输入有效后自动保存。")
                                },
                                singleLine = true
                            )
                            TextButton(onClick = { showAdvancedSubtitleOptions = !showAdvancedSubtitleOptions },
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (showAdvancedSubtitleOptions) "收起字幕高级选项" else "字幕高级选项")
                            }
                            if (showAdvancedSubtitleOptions) {
                            Text("字幕转换格式", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("" to "保留源格式", "srt" to "SRT", "ass" to "ASS", "vtt" to "VTT").forEach { (value, label) ->
                                    FilterChip(
                                        selected = youtubeSettings.subtitleFormat == value,
                                        onClick = { onYoutubeSettingsChange(youtubeSettings.copy(subtitleFormat = value)) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            SettingsSwitchRow(
                                "嵌入后保留外部字幕文件",
                                "同时保留下载的字幕文件并嵌入媒体。",
                                youtubeSettings.keepSubtitleFiles
                            ) {
                                onYoutubeSettingsChange(youtubeSettings.copy(keepSubtitleFiles = it))
                            }
                            }
                        }
                                                SettingsGroup("媒体处理") {
                            SettingsSwitchRow("嵌入媒体元数据", "将标题、上传者等信息写入媒体文件。", youtubeSettings.embedMetadata) {
                                onYoutubeSettingsChange(youtubeSettings.copy(embedMetadata = it))
                            }
                            TextButton(onClick = { showMoreMediaOptions = !showMoreMediaOptions },
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (showMoreMediaOptions) "收起更多媒体选项" else "更多媒体选项")
                            }
                            if (showMoreMediaOptions) {
                                SettingsSwitchRow("保存视频描述", "额外保存描述文本文件。", youtubeSettings.writeDescription) {
                                    onYoutubeSettingsChange(youtubeSettings.copy(writeDescription = it))
                                }
                                SettingsSwitchRow("保存 info.json", "保留 yt-dlp 元数据 JSON。", youtubeSettings.writeInfoJson) {
                                    onYoutubeSettingsChange(youtubeSettings.copy(writeInfoJson = it))
                                }
                            }
                            SettingsSwitchRow("嵌入封面", "将缩略图嵌入支持的音频容器。", youtubeSettings.embedThumbnail) {
                                onYoutubeSettingsChange(youtubeSettings.copy(embedThumbnail = it))
                            }
                            SettingsSwitchRow("下载封面图片", "额外保存独立缩略图文件。", youtubeSettings.writeThumbnail) {
                                onYoutubeSettingsChange(youtubeSettings.copy(writeThumbnail = it))
                            }
                            SettingsSwitchRow("嵌入字幕", "将已下载字幕封装进支持的媒体容器。", youtubeSettings.embedSubtitles) {
                                onYoutubeSettingsChange(youtubeSettings.copy(embedSubtitles = it))
                            }
                            SettingsSwitchRow("嵌入章节", "保留视频章节标记并写入媒体文件。", youtubeSettings.embedChapters) {
                                onYoutubeSettingsChange(youtubeSettings.copy(embedChapters = it))
                            }
                            if (showMoreMediaOptions) {
                            SettingsSwitchRow("按章节拆分文件", "按视频章节分别输出文件；源视频需要提供章节信息。", youtubeSettings.splitByChapters) {
                                onYoutubeSettingsChange(youtubeSettings.copy(splitByChapters = it))
                            }
                            SettingsSwitchRow("保留多个音轨", "当源视频提供多个音轨时允许合并多个音轨。", youtubeSettings.audioMultiStreams) {
                                onYoutubeSettingsChange(youtubeSettings.copy(audioMultiStreams = it))
                            }
                            var clipStart by remember(youtubeSettings.videoClipStart) { mutableStateOf(youtubeSettings.videoClipStart) }
                            var clipEnd by remember(youtubeSettings.videoClipEnd) { mutableStateOf(youtubeSettings.videoClipEnd) }
                            var clipError by remember { mutableStateOf<String?>(null) }
                            Text("视频片段裁剪", style = MaterialTheme.typography.titleSmall)
                            Text("可只填起点、只填终点或同时填写；支持秒数、MM:SS、HH:MM:SS。留空表示下载完整视频。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = clipStart,
                                    onValueChange = { value ->
                                        clipStart = value
                                        runCatching { YoutubeSettingsValidation.normalizeClipRange(value, clipEnd) }
                                            .onSuccess { range ->
                                                clipError = null
                                                onYoutubeSettingsChange(youtubeSettings.copy(videoClipStart = range.first, videoClipEnd = range.second))
                                            }
                                            .onFailure { clipError = it.message ?: "裁剪起点无效" }
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("开始时间") },
                                    placeholder = { Text("00:01:30") },
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = clipEnd,
                                    onValueChange = { value ->
                                        clipEnd = value
                                        runCatching { YoutubeSettingsValidation.normalizeClipRange(clipStart, value) }
                                            .onSuccess { range ->
                                                clipError = null
                                                onYoutubeSettingsChange(youtubeSettings.copy(videoClipStart = range.first, videoClipEnd = range.second))
                                            }
                                            .onFailure { clipError = it.message ?: "裁剪终点无效" }
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("结束时间") },
                                    placeholder = { Text("00:03:00") },
                                    singleLine = true
                                )
                            }
                            clipError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            SettingsSwitchRow("剪切时强制关键帧", "为下载片段边界请求关键帧；只在使用视频片段裁剪时有影响。", youtubeSettings.forceKeyframesAtCuts) {
                                onYoutubeSettingsChange(youtubeSettings.copy(forceKeyframesAtCuts = it))
                            }
                            SettingsSwitchRow("保留源文件修改时间", "尝试将输出文件时间设置为源站媒体时间。", youtubeSettings.mtime) {
                                onYoutubeSettingsChange(youtubeSettings.copy(mtime = it))
                            }
                            SettingsSwitchRow("下载自动生成字幕", "除手动字幕外，也请求自动字幕。", youtubeSettings.writeAutoSubtitles) {
                                onYoutubeSettingsChange(youtubeSettings.copy(writeAutoSubtitles = it))
                            }
                            var subtitleLang by remember(youtubeSettings.subtitleAutoLanguages) {
                                mutableStateOf(youtubeSettings.subtitleAutoLanguages)
                            }
                            OutlinedTextField(
                                subtitleLang,
                                { value ->
                                    subtitleLang = value
                                    runCatching { YoutubeSettingsValidation.normalizeSubtitleLanguages(value) }
                                        .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(subtitleAutoLanguages = it)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("自动生成字幕语言") },
                                supportingText = { Text("all 或逗号分隔的语言代码，例如 zh-Hans,en。输入有效后自动保存。") }
                            )
                            }
                        }
                        SettingsGroup("YouTube 下载增强") {
                            SettingsSwitchRow("aria2c 外部下载器", "HTTP/FTP 可用直链交给 Android 原生 aria2c；DASH/HLS 分片仍由 yt-dlp 原生处理。", youtubeSettings.useAria2c) {
                                onYoutubeSettingsChange(youtubeSettings.copy(useAria2c = it))
                            }
                            SettingsSwitchRow("DeArrow 标题净化", "下载前读取 SponsorBlock 社区确认标题；没有可信标题时保留原始标题。", youtubeSettings.deArrowEnabled) {
                                onYoutubeSettingsChange(youtubeSettings.copy(deArrowEnabled = it))
                            }
                            SettingsSwitchRow("自动查找并嵌入歌词", "按曲名和作者从 LRCLIB、LrcRed、YouTube Music、Kugou、NetEase 匹配。失败不会中断视频下载。", youtubeSettings.lyricsEnabled) {
                                onYoutubeSettingsChange(youtubeSettings.copy(lyricsEnabled = it))
                            }
                            if (youtubeSettings.lyricsEnabled) {
                                Text("歌词精度", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    listOf("plain" to "纯文本", "line" to "逐行同步", "word" to "逐词同步").forEach { (value, label) ->
                                        FilterChip(selected = youtubeSettings.lyricsLevel == value,
                                            onClick = { onYoutubeSettingsChange(youtubeSettings.copy(lyricsLevel = value)) },
                                            label = { Text(label) })
                                    }
                                }
                                SettingsSwitchRow("嵌入歌词标签", "写入支持的 MP3、M4A、MP4、Opus、Ogg、FLAC 标签。", youtubeSettings.lyricsEmbed) {
                                    onYoutubeSettingsChange(youtubeSettings.copy(lyricsEmbed = it))
                                }
                                SettingsSwitchRow("另存 LRC 文件", "有时间轴时在媒体文件旁生成 .lrc 文件。", youtubeSettings.lyricsSaveLrc) {
                                    onYoutubeSettingsChange(youtubeSettings.copy(lyricsSaveLrc = it))
                                }
                                var providerOrder by remember(youtubeSettings.lyricsProviderOrder) {
                                    mutableStateOf(youtubeSettings.lyricsProviderOrder)
                                }
                                OutlinedTextField(
                                    value = providerOrder,
                                    onValueChange = { value ->
                                        providerOrder = value
                                        val normalized = YoutubeSettingsValidation.normalizeLyricsOrder(value)
                                        onYoutubeSettingsChange(youtubeSettings.copy(lyricsProviderOrder = normalized))
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("歌词来源优先顺序") },
                                    supportingText = {
                                        Text("使用 | 分隔，支持 lrclib、lrcred、youtube_music、kugou、netease；输入后自动规范并保存。")
                                    },
                                    minLines = 2,
                                    maxLines = 3
                                )
                            }
                            SettingsSwitchRow("字幕烧录进视频", "下载字幕后通过 FFmpeg 烧录到画面，需要重新编码视频。", youtubeSettings.burnSubtitles) {
                                onYoutubeSettingsChange(youtubeSettings.copy(
                                    burnSubtitles = it,
                                    writeSubtitles = if (it) true else youtubeSettings.writeSubtitles
                                ))
                            }
                            if (youtubeSettings.burnSubtitles) {
                                Text("FFmpeg 编码预设", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    listOf("ultrafast", "superfast", "veryfast", "faster", "fast", "medium", "slow").forEach { preset ->
                                        FilterChip(selected = youtubeSettings.burnSubtitlePreset == preset,
                                            onClick = { onYoutubeSettingsChange(youtubeSettings.copy(burnSubtitlePreset = preset)) },
                                            label = { Text(preset) })
                                    }
                                }
                            }
                        }

                    }
                    SettingsPage.APPEARANCE -> {
                        SettingsGroup("主题模式") {
                            FlowRowCompat {
                                listOf(
                                    AppThemeMode.LIGHT to "浅色",
                                    AppThemeMode.DARK to "深色",
                                    AppThemeMode.OLED to "纯黑 OLED",
                                    AppThemeMode.SYSTEM to "跟随系统"
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = themeMode == mode,
                                        onClick = { onThemeChange(mode) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        SettingsGroup("动态取色") {
                            SettingsSwitchRow("跟随系统壁纸颜色", "Android 12 及以上设备可用。", dynamicColor, onDynamicColorChange)
                        }
                        SettingsGroup("强调色") {
                            Text(
                                if (dynamicColor) "跟随壁纸配色中，关闭动态取色后可手动选择。"
                                else "选择应用的强调色。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRowCompat {
                                listOf(
                                    Triple("粉（默认）", BilibiliPink, "粉"),
                                    Triple("B站蓝", BilibiliBlue, "蓝"),
                                    Triple("靛蓝", AccentIndigo, "靛"),
                                    Triple("紫罗兰", Color(0xFF8B5CF6), "紫"),
                                    Triple("青绿", Color(0xFF0F9D8A), "青"),
                                    Triple("森林绿", Color(0xFF2E7D32), "绿"),
                                    Triple("琥珀橙", Color(0xFFE68A00), "橙"),
                                    Triple("珊瑚红", Color(0xFFE05252), "红")
                                ).forEach { (label, color, short) ->
                                    FilterChip(
                                        selected = accent == color || (accent == null && color == BilibiliPink),
                                        onClick = { onAccentChange(color) },
                                        enabled = !dynamicColor,
                                        label = {
                                            Row(verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                                Surface(
                                                    modifier = Modifier.size(12.dp),
                                                    shape = MaterialTheme.shapes.small,
                                                    color = color
                                                ) {}
                                                Text(label)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    SettingsPage.ADVANCED -> {
                        SettingsGroup("配置迁移与备份") {
                            Text(
                                "支持导出本应用设置备份，并导入本应用、Seal 或 YTDLnis 可导出的 JSON 设置。只迁移可识别的下载偏好；不会读取其他应用私有目录，也设置 JSON 不包含账号 Cookie、登录令牌、PO Token 或带密码的代理凭证；YTDLnis 备份中的 YouTube Cookie 可在账号页单独确认导入。系统授权的保存目录需在新设备重新选择。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { exportSettingsLauncher.launch("bili-and-yt-settings.json") },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("导出全部设置为 JSON") }
                            Button(
                                onClick = { importSettingsLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("导入 Seal / YTDLnis / 本应用 JSON") }
                            Text(transferMessage, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                                                SettingsGroup("YouTube 高级解析") {
                            Text("播放器客户端", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "自动模式会依次尝试多个兼容客户端，并跳过缺少播放器地址的电视端配置。只有自动模式反复失败时，才建议手动切换。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRowCompat {
                                listOf(
                                    "default" to "自动（推荐）",
                                    "web" to "网页",
                                    "web_safari" to "Web Safari",
                                    "android" to "Android",
                                    "mweb" to "移动网页",
                                    "ios" to "iOS"
                                ).forEach { (client, label) ->
                                    FilterChip(
                                        selected = youtubeSettings.playerClient == client,
                                        onClick = { onYoutubeSettingsChange(youtubeSettings.copy(playerClient = client)) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            SettingsSwitchRow("SponsorBlock 章节处理", "标记社区识别的广告、自我推广和片头片尾片段。",
                                youtubeSettings.sponsorBlock) {
                                onYoutubeSettingsChange(youtubeSettings.copy(sponsorBlock = it))
                            }
                            val sponsorCategories = listOf(
                                "sponsor" to "广告",
                                "selfpromo" to "自我推广",
                                "interaction" to "关注引导",
                                "intro" to "片头",
                                "outro" to "片尾",
                                "preview" to "预览",
                                "music_offtopic" to "非主题音乐",
                                "filler" to "填充内容",
                                "poi_highlight" to "重点片段"
                            )
                            val selectedSponsorCategories = remember(youtubeSettings.sponsorBlockCategories) {
                                youtubeSettings.sponsorBlockCategories.split(',').map(String::trim)
                                    .filter(String::isNotBlank).toSet()
                            }
                            Text("自动跳过类别", style = MaterialTheme.typography.labelLarge)
                            FlowRowCompat {
                                sponsorCategories.forEach { (category, label) ->
                                    FilterChip(
                                        selected = category in selectedSponsorCategories,
                                        onClick = {
                                            val updated = if (category in selectedSponsorCategories) {
                                                selectedSponsorCategories - category
                                            } else {
                                                selectedSponsorCategories + category
                                            }
                                            onYoutubeSettingsChange(
                                                youtubeSettings.copy(
                                                    sponsorBlockCategories = sponsorCategories.map { it.first }
                                                        .filter { it in updated }.joinToString(",")
                                                )
                                            )
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Text(
                                "选择后立即保存。仅对视频已提交 SponsorBlock 标记的片段生效。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { developerOptionsExpanded = !developerOptionsExpanded },
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (developerOptionsExpanded) "收起开发者选项" else "开发者选项")
                            }
                            if (developerOptionsExpanded) {
                                var extractorArgs by remember(youtubeSettings.extractorArgs) { mutableStateOf(youtubeSettings.extractorArgs) }
                                OutlinedTextField(extractorArgs, { value ->
                                    extractorArgs = value
                                    runCatching { YoutubeSettingsValidation.normalizeExtractorArgs(value) }
                                        .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(extractorArgs = it)) }
                                }, modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Extractor 参数") }, supportingText = { Text("仅接受受限参数文本；有效输入自动保存，不允许执行命令或加载插件。") })
                                var sort by remember(youtubeSettings.formatSort) { mutableStateOf(youtubeSettings.formatSort) }
                                OutlinedTextField(sort, { value ->
                                    sort = value
                                    runCatching { YoutubeSettingsValidation.normalizeFormatSort(value) }
                                        .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(formatSort = it)) }
                                }, modifier = Modifier.fillMaxWidth(),
                                    label = { Text("格式排序表达式") }, supportingText = { Text("yt-dlp format sort 语法，例如 +res,+fps；有效输入自动保存。") })
                            }
                        }

                        SettingsGroup("自动 PO Token（BotGuard WebView）") {
                            SettingsSwitchRow(
                                "自动获取 YouTube Web PO Token",
                                "yt-dlp 需要 GVS、Player 或字幕 PO Token 时，使用内置 WebView 执行 YouTube BotGuard，并通过仅监听 127.0.0.1 的临时服务返回 Token。不会把 Cookie 或 Token 写入命令日志。",
                                youtubeSettings.autoPoTokenProvider
                            ) {
                                onYoutubeSettingsChange(youtubeSettings.copy(autoPoTokenProvider = it))
                            }
                            Text(
                                "Token 只在当前解析或下载任务期间按需生成；关闭后仍可使用下方手动配置的 PO Token。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (developerOptionsExpanded) {
                        SettingsGroup("按网址匹配 Player Client / PO Token") {
                            Text(
                                "可按视频网址选择不同 Player Client，并为该客户端附加 PO Token。URL 规则使用正则表达式；留空表示匹配所有 YouTube 视频。每行一个规则。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            var profileClient by remember { mutableStateOf("web") }
                            var profileRegex by remember { mutableStateOf("") }
                            var profileTokens by remember { mutableStateOf("") }
                            var profileOnlyToken by remember { mutableStateOf(false) }
                            var editingProfileId by remember { mutableStateOf<String?>(null) }
                            var profileError by remember { mutableStateOf<String?>(null) }
                            OutlinedTextField(
                                value = profileClient,
                                onValueChange = { profileClient = it.trim(); profileError = null },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Player Client 名称") },
                                supportingText = { Text("例如 default、web、web_safari、android、tv；也可填 yt-dlp 支持的客户端名称。") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = profileRegex,
                                onValueChange = { profileRegex = it; profileError = null },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("匹配 YouTube URL 的正则表达式") },
                                supportingText = { Text("例如：^https://www\\.youtube\\.com/watch\\?v=.*$；留空匹配所有。") },
                                minLines = 2,
                                maxLines = 4
                            )
                            OutlinedTextField(
                                value = profileTokens,
                                onValueChange = { profileTokens = it; profileError = null },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("PO Token（每行：上下文|Token）") },
                                supportingText = { Text("上下文可填 gvs、player 或 subs。示例：gvs|在此粘贴 GVS PO Token。") },
                                minLines = 2,
                                maxLines = 5
                            )
                            SettingsSwitchRow(
                                "仅使用 PO Token，不把该客户端加入 player_client",
                                "对应 YTDLnis 的 useOnlyPoToken。需要至少填写一个 PO Token。",
                                profileOnlyToken
                            ) {
                                profileOnlyToken = it
                            }
                            if (profileError != null) {
                                Text(profileError.orEmpty(), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error)
                            }
                            Button(
                                onClick = {
                                    runCatching {
                                        val tokens = profileTokens.lineSequence()
                                            .map(String::trim)
                                            .filter(String::isNotBlank)
                                            .map { line ->
                                                val separator = line.indexOf('|')
                                                require(separator > 0 && separator < line.lastIndex) {
                                                    "PO Token 每行格式应为：上下文|Token"
                                                }
                                                YoutubePoTokenEntry(
                                                    context = line.substring(0, separator).trim(),
                                                    token = line.substring(separator + 1).trim()
                                                )
                                            }.toList()
                                        val profile = YoutubePlayerClientProfile(
                                            id = editingProfileId ?: UUID.randomUUID().toString(),
                                            playerClient = profileClient,
                                            poTokens = tokens,
                                            enabled = youtubeSettings.playerClientProfiles
                                                .firstOrNull { it.id == editingProfileId }?.enabled ?: true,
                                            useOnlyPoToken = profileOnlyToken,
                                            urlRegex = profileRegex.lineSequence()
                                                .map(String::trim).filter(String::isNotBlank).toList()
                                        )
                                        val changedProfiles = if (editingProfileId == null) {
                                            youtubeSettings.playerClientProfiles + profile
                                        } else {
                                            youtubeSettings.playerClientProfiles.map {
                                                if (it.id == editingProfileId) profile else it
                                            }
                                        }
                                        val normalized = YoutubeSettingsValidation.normalizePlayerClientProfiles(changedProfiles)
                                        onYoutubeSettingsChange(youtubeSettings.copy(playerClientProfiles = normalized))
                                        profileClient = "web"
                                        profileRegex = ""
                                        profileTokens = ""
                                        profileOnlyToken = false
                                        editingProfileId = null
                                        profileError = null
                                    }.onFailure {
                                        profileError = it.message ?: "Player Client 配置无效。"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = profileClient.isNotBlank()
                            ) { Text(if (editingProfileId == null) "保存 Player Client 配置" else "保存 Player Client 修改") }

                            if (youtubeSettings.playerClientProfiles.isEmpty()) {
                                Text(
                                    "尚未添加网址匹配配置。当前仍使用上方的全局 Player Client。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                youtubeSettings.playerClientProfiles.forEach { profile ->
                                    Card(Modifier.fillMaxWidth()) {
                                        Column(
                                            Modifier.fillMaxWidth().padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(profile.playerClient, style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        if (profile.urlRegex.isEmpty()) "全部 YouTube 链接"
                                                        else profile.urlRegex.joinToString(" · "),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Checkbox(
                                                    checked = profile.enabled,
                                                    onCheckedChange = { enabled ->
                                                        onYoutubeSettingsChange(
                                                            youtubeSettings.copy(
                                                                playerClientProfiles = youtubeSettings.playerClientProfiles.map {
                                                                    if (it.id == profile.id) it.copy(enabled = enabled) else it
                                                                }
                                                            )
                                                        )
                                                    }
                                                )
                                                TextButton(onClick = {
                                                    profileClient = profile.playerClient
                                                    profileRegex = profile.urlRegex.joinToString("\n")
                                                    profileTokens = profile.poTokens.joinToString("\n") {
                                                        it.context + "|" + it.token
                                                    }
                                                    profileOnlyToken = profile.useOnlyPoToken
                                                    editingProfileId = profile.id
                                                    profileError = null
                                                }) { Text("编辑") }
                                                TextButton(onClick = {
                                                    onYoutubeSettingsChange(
                                                        youtubeSettings.copy(
                                                            playerClientProfiles = youtubeSettings.playerClientProfiles.filterNot {
                                                                it.id == profile.id
                                                            }
                                                        )
                                                    )
                                                    if (editingProfileId == profile.id) {
                                                        editingProfileId = null
                                                        profileClient = "web"
                                                        profileRegex = ""
                                                        profileTokens = ""
                                                        profileOnlyToken = false
                                                    }
                                                }) { Text("删除") }
                                            }
                                            Text(
                                                "${profile.poTokens.size} 个 PO Token · " +
                                                    if (profile.useOnlyPoToken) "仅 Token 模式" else "客户端 + Token",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        }

                        if (developerOptionsExpanded) SettingsGroup("开发者命令模板") {
                            var templateName by remember { mutableStateOf("") }
                            var templateArguments by remember { mutableStateOf("") }
                            var templateError by remember { mutableStateOf<String?>(null) }
                            Text(
                                "保存常用 yt-dlp 参数组合并选择一个作为默认模板。只允许安全的下载和媒体参数；不能修改命令执行、输出路径、Cookie、代理或插件目录。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = templateName,
                                onValueChange = { templateName = it.take(32); templateError = null },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("模板名称") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = templateArguments,
                                onValueChange = { templateArguments = it.take(600); templateError = null },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("参数列表") },
                                supportingText = { Text("例如：--retries 20 --fragment-retries 20 --concurrent-fragments 32") },
                                minLines = 2,
                                maxLines = 4
                            )
                            if (templateError != null) {
                                Text(templateError.orEmpty(), color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Button(
                                onClick = {
                                    runCatching {
                                        val next = YoutubeSettingsValidation.normalizeCommandTemplates(
                                            youtubeSettings.commandTemplates + YoutubeCommandTemplate(
                                                id = UUID.randomUUID().toString(),
                                                name = templateName,
                                                arguments = templateArguments
                                            )
                                        )
                                        onYoutubeSettingsChange(
                                            youtubeSettings.copy(
                                                commandTemplates = next,
                                                selectedCommandTemplateId = next.last().id
                                            )
                                        )
                                        templateName = ""
                                        templateArguments = ""
                                        templateError = null
                                    }.onFailure {
                                        templateError = it.message ?: "模板参数无效"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = templateName.isNotBlank() && templateArguments.isNotBlank()
                            ) { Text("保存并启用模板") }

                            if (youtubeSettings.commandTemplates.isEmpty()) {
                                Text("尚未保存自定义模板。", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                youtubeSettings.commandTemplates.forEach { template ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(
                                            selected = youtubeSettings.selectedCommandTemplateId == template.id,
                                            onClick = {
                                                onYoutubeSettingsChange(
                                                    youtubeSettings.copy(selectedCommandTemplateId = template.id)
                                                )
                                            }
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(template.name, style = MaterialTheme.typography.bodyMedium)
                                            Text(template.arguments, style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = {
                                            val remaining = youtubeSettings.commandTemplates.filterNot { it.id == template.id }
                                            onYoutubeSettingsChange(
                                                youtubeSettings.copy(
                                                    commandTemplates = remaining,
                                                    selectedCommandTemplateId = if (youtubeSettings.selectedCommandTemplateId == template.id) "" else youtubeSettings.selectedCommandTemplateId
                                                )
                                            )
                                        }) { Text("删除") }
                                    }
                                }
                                TextButton(
                                    onClick = { onYoutubeSettingsChange(youtubeSettings.copy(selectedCommandTemplateId = "")) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("不使用自定义模板") }
                            }
                        }


                        SettingsGroup("PO Token 获取策略") {
                            Text("策略", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("auto" to "自动", "always" to "始终尝试", "never" to "禁用").forEach { (value, label) ->
                                    FilterChip(selected = youtubeSettings.fetchPotPolicy == value,
                                        onClick = { onYoutubeSettingsChange(youtubeSettings.copy(fetchPotPolicy = value)) },
                                        label = { Text(label) })
                                }
                            }
                            Text("已内置 WebView BotGuard Provider：yt-dlp 会在 YouTube 要求时按视频 content binding 请求新 Token，并根据有效期重新生成。需要可用的 Android System WebView 和网络连接。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        SettingsGroup("本机数据") {
                            InfoRow("下载记录", "${taskCount} 条")
                            InfoRow("账号凭证", "使用 Android Keystore 加密")
                            InfoRow("日志", "不会主动记录 Cookie 或密码")
                        }
                        SettingsGroup("临时文件管理") {
                            Text(
                                "只清理失败或取消任务残留的分片，以及七天以上且不属于活动或暂停任务的无主残留文件。不会删除已完成媒体或可恢复的断点。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onCleanupTemporaryFiles,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("清理临时文件") }
                        }
                    }
                    SettingsPage.UPDATING -> {
                        SettingsGroup("应用更新") {
                            InfoRow("当前版本", com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME)
                            Text("检查只查询版本和发行说明，不会在后台下载或安装。",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(enabled = !checkingAppUpdate, onClick = {
                                scope.launch {
                                    checkingAppUpdate = true
                                    appUpdateMessage = "正在检查 GitHub Releases…"
                                    runCatching { withContext(Dispatchers.IO) { fetchLatestGitHubRelease("sxsbsxs", "bili-and-yt-download") } }
                                        .onSuccess { release ->
                                            latestAppRelease = release
                                            appUpdateMessage = if (isVersionNewer(release.tag, com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME)) "发现新版本：" + release.tag else "当前已是最新版本"
                                        }.onFailure { appUpdateMessage = "检查失败：" + (it.message ?: "网络请求失败") }
                                    checkingAppUpdate = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) {
                                if (checkingAppUpdate) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Text("检查应用更新")
                            }
                            Text(appUpdateMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            latestAppRelease?.let { release ->
                                if (isVersionNewer(release.tag, com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME)) {
                                    InfoRow("最新版本", release.tag)
                                    if (release.notes.isNotBlank()) Text(release.notes.take(900), style = MaterialTheme.typography.bodySmall)
                                    if (release.apkAsset != null) {
                                        OutlinedButton(
                                            enabled = !installingAppUpdate,
                                            onClick = {
                                                scope.launch {
                                                    installingAppUpdate = true
                                                    appUpdateMessage = "正在下载并校验 APK…"
                                                    runCatching {
                                                        withContext(Dispatchers.IO) {
                                                            AppUpdateInstaller.downloadVerified(context, release.apkAsset)
                                                        }
                                                    }.onSuccess { apk ->
                                                        runCatching { AppUpdateInstaller.launchInstaller(context, apk) }
                                                            .onSuccess { launched ->
                                                                appUpdateMessage = if (launched) "APK 校验通过，已打开 Android 系统安装程序。"
                                                                    else "请先允许此应用安装未知应用，然后返回并重新点击安装。"
                                                            }
                                                            .onFailure { appUpdateMessage = "无法启动系统安装程序：" + (it.message ?: "未知错误") }
                                                    }.onFailure { appUpdateMessage = "更新失败：" + (it.message ?: "下载或校验失败") }
                                                    installingAppUpdate = false
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (installingAppUpdate) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                            else Text("下载并安装新版本")
                                        }
                                    } else {
                                        Text("此 Release 未提供带 SHA-256 校验值的 APK，已禁用自动安装。", style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                TextButton(onClick = { uriHandler.openUri(release.url) }, modifier = Modifier.fillMaxWidth()) { Text("查看发行说明") }
                            }
                        }
                        SettingsGroup("yt-dlp 组件") {
                            InfoRow("内置 yt-dlp 版本", YtDlpRunnerPatcher.runtimeVersion)
                            InfoRow("更新方式", "可独立更新；PyPI wheel 经 SHA-256 校验，重启应用后生效。")
                            OutlinedButton(enabled = !checkingYtDlpUpdate, onClick = {
                                scope.launch {
                                    checkingYtDlpUpdate = true
                                    ytDlpUpdateMessage = "正在检查 yt-dlp 官方版本…"
                                    runCatching { withContext(Dispatchers.IO) { fetchLatestGitHubRelease("yt-dlp", "yt-dlp") } }
                                        .onSuccess { release ->
                                            latestYtDlpRelease = release
                                            ytDlpUpdateMessage = if (isVersionNewer(release.tag, YtDlpRunnerPatcher.runtimeVersion)) "发现新版本：" + release.tag + "。可使用下方按钮安全更新组件。" else "内置组件已是最新或上游尚无更新。"
                                        }.onFailure { ytDlpUpdateMessage = "检查失败：" + (it.message ?: "网络请求失败") }
                                    checkingYtDlpUpdate = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) {
                                if (checkingYtDlpUpdate) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Text("检查 yt-dlp 更新")
                            }
                            OutlinedButton(
                                enabled = !installingYtDlpUpdate,
                                onClick = {
                                    scope.launch {
                                        installingYtDlpUpdate = true
                                        ytDlpUpdateMessage = "正在下载并校验 yt-dlp 与 EJS 运行时…"
                                        runCatching {
                                            withContext(Dispatchers.IO) { YtDlpRuntimeUpdater.update(context) }
                                        }.onSuccess { result ->
                                            ytDlpUpdateMessage = if (result.changed) {
                                                "已安装 yt-dlp ${result.ytDlpVersion} 与 EJS ${result.ejsVersion}。完全关闭并重新打开应用后生效。"
                                            } else {
                                                "运行时已是最新：yt-dlp ${result.ytDlpVersion} · EJS ${result.ejsVersion}。"
                                            }
                                        }.onFailure {
                                            ytDlpUpdateMessage = "组件更新失败：" + (it.message ?: "未知错误")
                                        }
                                        installingYtDlpUpdate = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (installingYtDlpUpdate) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Text("下载并安装 yt-dlp 更新")
                            }
                            Text(ytDlpUpdateMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            latestYtDlpRelease?.let { release -> TextButton(onClick = { uriHandler.openUri(release.url) }, modifier = Modifier.fillMaxWidth()) { Text("查看 yt-dlp 发布记录") } }
                        }
                        SettingsGroup("组件详情") {
                            TextButton(onClick = { showComponentDetails = !showComponentDetails }, modifier = Modifier.fillMaxWidth()) { Text(if (showComponentDetails) "收起组件详情" else "展开组件详情") }
                            if (showComponentDetails) {
                                InfoRow("JavaScript 运行时", "QuickJS-NG 0.15.1")
                                InfoRow("yt-dlp EJS", "yt-dlp-ejs 0.9.0")
                                InfoRow("PO Token", "由独立的 Android WebView BotGuard Provider 按需生成。")
                                InfoRow("更新安全", "PyPI SHA-256 校验、私有目录暂存、路径穿越防护、原子切换与失败回滚。")
                            }
                        }
                    }
                    SettingsPage.ABOUT -> {
                        SettingsGroup("应用信息") {
                            Text(
                                "Bili & YT Download · " + com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME,
                                modifier = Modifier.fillMaxWidth().combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        clipboard.setText(AnnotatedString(
                                            "Bili & YT Download\nversion=" + com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME +
                                                "\nversionCode=" + com.sxsbsxs.biliandyt.BuildConfig.VERSION_CODE +
                                                "\napplicationId=" + com.sxsbsxs.biliandyt.BuildConfig.APPLICATION_ID
                                        ))
                                    }
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text("长按版本信息可复制构建信息。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            InfoRow("下载引擎", "Bilibili 原生引擎 + yt-dlp")
                            InfoRow("开源许可", "应用 GPL-3.0。")
                            OutlinedButton(onClick = { selectedLicenseAsset = "THIRD_PARTY_NOTICES.md"; showThirdPartyLicenses = true }, modifier = Modifier.fillMaxWidth()) { Text("查看第三方组件许可文本") }
                        }
                        SettingsGroup("使用说明") {
                            Text("请仅下载你有权访问和保存的内容。账号登录不会提升平台授予的内容权限。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    null -> Unit
                }
                Spacer(Modifier.height(20.dp))
            }
        }
        pendingCookieBackup?.let { backup ->
            AlertDialog(
                onDismissRequest = { if (!importingBackupCookies) pendingCookieBackup = null },
                title = { Text("导入 YouTube 登录 Cookie？") },
                text = {
                    Text("该备份包含可用于登录 YouTube 的凭证。导入后会加密保存在本机，并启用为一个新的 Cookie 配置。不要导入来源不可信的备份。")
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
            Modifier.fillMaxWidth().heightIn(min = 42.dp).padding(horizontal = 10.dp, vertical = 3.dp),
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
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp), content = content)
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

private data class GitHubReleaseInfo(
    val tag: String,
    val url: String,
    val notes: String,
    val apkAsset: AppUpdateAsset? = null
)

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
        val assets = json.optJSONArray("assets")
        var apkAsset: AppUpdateAsset? = null
        if (assets != null) {
            val apk = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
            val manifest = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
                .firstOrNull { it.optString("name").equals("SHA256SUMS.txt", ignoreCase = true) }
            if (apk != null && manifest != null) {
                val manifestUrl = manifest.optString("browser_download_url")
                val manifestConnection = URL(manifestUrl).openConnection() as HttpURLConnection
                try {
                    manifestConnection.connectTimeout = 12_000
                    manifestConnection.readTimeout = 15_000
                    manifestConnection.setRequestProperty("User-Agent", "BiliAndYtDownload-Android")
                    if (manifestConnection.responseCode in 200..299) {
                        val sums = manifestConnection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val apkName = apk.optString("name")
                        val digest = sums.lineSequence().mapNotNull { line ->
                            val match = Regex("^([a-fA-F0-9]{64})\\s+\\*?(.+)$").matchEntire(line.trim())
                            match?.takeIf { it.groupValues[2] == apkName }?.groupValues?.get(1)
                        }.firstOrNull()
                        val downloadUrl = apk.optString("browser_download_url")
                        if (!digest.isNullOrBlank() && downloadUrl.startsWith("https://github.com/")) {
                            apkAsset = AppUpdateAsset(downloadUrl, apkName, digest)
                        }
                    }
                } finally {
                    manifestConnection.disconnect()
                }
            }
        }
        return GitHubReleaseInfo(tag, url, json.optString("body").trim(), apkAsset)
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