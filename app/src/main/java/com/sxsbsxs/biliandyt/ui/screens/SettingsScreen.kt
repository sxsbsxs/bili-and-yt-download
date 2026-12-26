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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.AccountCircle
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import com.sxsbsxs.biliandyt.storage.FileNameContext
import com.sxsbsxs.biliandyt.storage.FileNameTemplate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    openUpdateOnStart: Boolean = false,
    openAccountsOnStart: Boolean = false
) {
    var page by remember(openUpdateOnStart, openAccountsOnStart) {
        mutableStateOf<SettingsPage?>(
            when {
                openUpdateOnStart -> SettingsPage.UPDATING
                openAccountsOnStart -> SettingsPage.ACCOUNTS
                else -> null
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var confirmResetSettings by remember { mutableStateOf(false) }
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
    var saveFeedbackJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val saveSettings: (YoutubeDownloadSettings) -> Unit = { updated ->
        onYoutubeSettingsChange(updated)
        saveFeedbackJob?.cancel()
        saveFeedbackJob = scope.launch {
            kotlinx.coroutines.delay(700)
            android.widget.Toast.makeText(context, "设置已保存", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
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
                scope.launch { settingsStore.setDownloadTreeUri(uri.toString()); android.widget.Toast.makeText(context, "保存位置已更新", android.widget.Toast.LENGTH_SHORT).show() }
            }
        }
    }
    fun leaveOrUp() {
        when {
            page == null -> onBack()
            (openAccountsOnStart && page == SettingsPage.ACCOUNTS) || (openUpdateOnStart && page == SettingsPage.UPDATING) -> onBack()
            else -> { page = null; searchQuery = ""; searchExpanded = false }
        }
    }
    BackHandler { leaveOrUp() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 18.dp, top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(onClick = { leaveOrUp() }) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "返回")
            }
            Text(
                page?.title ?: "设置",
                modifier = Modifier.weight(1f),
                style = if (page == null) MaterialTheme.typography.headlineLarge
                else MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (page == null) {
                val themeLabel = when (themeMode) {
                    AppThemeMode.SYSTEM -> "跟随系统"
                    AppThemeMode.LIGHT -> "浅色"
                    AppThemeMode.DARK -> "深色"
                    AppThemeMode.OLED -> "纯黑"
                }
                SettingsHeroCard(
                    defaultQuality = defaultQuality,
                    themeLabel = themeLabel,
                    accountCount = (if (biliCookieSaved) 1 else 0) + (if (youtubeCookieSaved) 1 else 0),
                    dynamicColor = dynamicColor,
                    taskCount = taskCount
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    singleLine = true,
                    placeholder = { Text("搜索设置") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "清除搜索")
                        }
                    },
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
                val matches: (SettingsPage) -> Boolean = {
                    searchQuery.isBlank() ||
                        (it.title + " " + it.subtitle + " " + it.searchTerms())
                            .contains(searchQuery.trim(), ignoreCase = true)
                }
                val allPages = listOf(
                    SettingsPage.APPEARANCE, SettingsPage.ACCOUNTS,
                    SettingsPage.FOLDERS, SettingsPage.DOWNLOAD, SettingsPage.NETWORK,
                    SettingsPage.PROCESSING, SettingsPage.UPDATING, SettingsPage.ADVANCED,
                    SettingsPage.ABOUT
                ).filter(matches)
                val grouped = listOf(
                    "通用" to listOf(SettingsPage.APPEARANCE, SettingsPage.ACCOUNTS),
                    "下载与网络" to listOf(SettingsPage.FOLDERS, SettingsPage.DOWNLOAD, SettingsPage.NETWORK),
                    "处理与维护" to listOf(SettingsPage.PROCESSING, SettingsPage.UPDATING, SettingsPage.ADVANCED),
                    "其他" to listOf(SettingsPage.ABOUT)
                )
                grouped.forEach { (groupTitle, pages) ->
                    val entries = pages.filter { it in allPages }
                    if (entries.isNotEmpty()) {
                        SettingsGroup(groupTitle) {
                            entries.forEach { entry -> SettingsEntry(entry, entry.subtitle) { page = entry } }
                        }
                    }
                }
                if (allPages.isEmpty()) {
                    Text("没有找到匹配的设置项", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(20.dp))
            } else {
                when (page) {
                    SettingsPage.ACCOUNTS -> {
                        SettingsGroup("登录与授权") {
                            Button(onClick = onBiliLogin, modifier = Modifier.fillMaxWidth()) {
                                Text("打开多平台扫码登录中心")
                            }
                            AccountStatusRow("扫码登录状态", when { !biliCookieSaved -> "未配置"; !biliAccountName.isNullOrBlank() -> "已授权 · $biliAccountName"; else -> "凭证已保存" }, biliCookieSaved)
                            if (biliCookieSaved && !biliAccountName.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!biliAccountFace.isNullOrBlank()) {
                                        AsyncImage(
                                            model = biliAccountFace,
                                            contentDescription = "账号头像",
                                            modifier = Modifier.size(42.dp).clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Text(biliAccountName.orEmpty(), style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            if (biliCookieSaved) {
                                TextButton(onClick = { confirmClearAccount = "bili" }, modifier = Modifier.fillMaxWidth()) {
                                    Text("退出扫码登录并清除凭证")
                                }
                            }
                        }
                        SettingsGroup("网页 Cookie 登录") {
                            AccountStatusRow("网页登录状态", when { !youtubeCookieSaved -> "未配置"; !youtubeAccountName.isNullOrBlank() -> "已授权 · $youtubeAccountName"; else -> "凭证已保存" }, youtubeCookieSaved)
                            if (youtubeCookieSaved && !youtubeAccountName.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!youtubeAccountAvatar.isNullOrBlank()) {
                                        AsyncImage(
                                            model = youtubeAccountAvatar,
                                            contentDescription = "网页登录账号头像",
                                            modifier = Modifier.size(42.dp).clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(youtubeAccountName.orEmpty(), style = MaterialTheme.typography.titleSmall)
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
                            ) { Text("导入网页登录 Cookie 备份") }
                            Text("凭证使用 Android Keystore 加密保存在本机。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(onClick = onYoutubeLogin, modifier = Modifier.fillMaxWidth()) {
                                Text(if (youtubeCookieSaved) "新建或更新 Cookie 配置" else "开始网页 Cookie 登录")
                            }
                            OutlinedButton(onClick = onManageYoutubeCookies, modifier = Modifier.fillMaxWidth()) {
                                Text("管理已保存的 Cookie")
                            }
                            if (youtubeCookieSaved) {
                                TextButton(onClick = { confirmClearAccount = "youtube" }, modifier = Modifier.fillMaxWidth()) {
                                    Text("清除网页登录 Cookie")
                                }
                            }
                        }
                    }
                    SettingsPage.DOWNLOAD -> {
                        SettingsGroup("下载类型") {
                            Text("下载类型", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                FilterChip(
                                    selected = youtubeSettings.downloadMode == YoutubeDownloadSettings.VIDEO,
                                    onClick = { saveSettings(youtubeSettings.copy(downloadMode = YoutubeDownloadSettings.VIDEO)) },
                                    label = { Text("视频 + 音频") }
                                )
                                FilterChip(
                                    selected = youtubeSettings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY,
                                    onClick = { saveSettings(youtubeSettings.copy(downloadMode = YoutubeDownloadSettings.AUDIO_ONLY)) },
                                    label = { Text("仅音频") }
                                )
                            }
                        }
                        var concurrentDraft by remember(youtubeSettings.maxConcurrentDownloads) {
                            mutableFloatStateOf(youtubeSettings.maxConcurrentDownloads.toFloat())
                        }
                        var fragmentDraft by remember(youtubeSettings.maxConcurrentConnections) {
                            mutableFloatStateOf(youtubeSettings.maxConcurrentConnections.toFloat())
                        }
                        SettingsGroup("画质与分段") {
                            SettingsSwitchRow(
                                "默认最高画质",
                                "自动选择最高可用画质。",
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
                                        saveSettings(youtubeSettings.copy(maxConcurrentConnections = value))
                                    }
                                },
                                valueRange = 1f..256f,
                                steps = 0
                            )
                        }
                        SettingsGroup("通用下载行为") {
                            Text("B站原生下载重试次数", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0, 1, 3, 5).forEach { times ->
                                    FilterChip(selected = youtubeSettings.biliRetryCount == times,
                                        onClick = { saveSettings(youtubeSettings.copy(biliRetryCount = times)) },
                                        label = { Text("${times}次", fontSize = 12.sp) })
                                }
                            }

                            SettingsSwitchRow("仅在 Wi-Fi 下载", "新任务默认仅在 Wi-Fi 下启动。", youtubeSettings.wifiOnly) {
                                saveSettings(youtubeSettings.copy(wifiOnly = it))
                            }
                            SettingsSwitchRow("下载完成通知", "任务成功完成后发送系统通知。", youtubeSettings.notifyOnCompletion) {
                                saveSettings(youtubeSettings.copy(notifyOnCompletion = it))
                            }
                            SettingsSwitchRow("失败时清理临时文件", "失败时删除临时分片，暂停保留断点。", youtubeSettings.cleanupPartialFiles) {
                                saveSettings(youtubeSettings.copy(cleanupPartialFiles = it))
                            }
                            SettingsSwitchRow("无痕模式", "不保留任务记录与日志。", youtubeSettings.incognito) {
                                saveSettings(youtubeSettings.copy(incognito = it))
                            }
                            SettingsSwitchRow("打开下载弹窗时不自动抓取数据", "跳过标题与格式列表的预解析，直接按默认画质下载。", youtubeSettings.dontFetchData) {
                                saveSettings(youtubeSettings.copy(dontFetchData = it))
                            }
                        }
                        SettingsGroup("下载归档与重复任务") {
                            SettingsSwitchRow("下载归档", "记录已下载媒体，用于跳过重复项目。", youtubeSettings.downloadArchive) {
                                saveSettings(youtubeSettings.copy(downloadArchive = it))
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
                                            if (normalized == it) saveSettings(
                                                youtubeSettings.copy(downloadArchiveFileName = normalized)
                                            )
                                        }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("归档文件名") },
                                supportingText = {
                                    Text("默认 yt-dlp-download-archive.txt")
                                },
                                singleLine = true
                            )
                            Text("重复任务策略", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("overwrite" to "覆盖", "skip" to "跳过").forEach { (value, label) ->
                                    FilterChip(selected = youtubeSettings.duplicatePolicy == value,
                                        onClick = { saveSettings(youtubeSettings.copy(duplicatePolicy = value)) },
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
                                        saveSettings(youtubeSettings.copy(maxConcurrentDownloads = value))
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
                            Text("先写入应用临时目录，再发布到所选目录。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                                                SettingsGroup("文件名") {
                            SettingsSwitchRow("限制不兼容的文件名字符", "将不兼容字符替换为下划线。",
                                youtubeSettings.restrictFilenames) {
                                saveSettings(youtubeSettings.copy(restrictFilenames = it))
                            }
                        }
                        SettingsGroup("统一文件名模板") {
                        var sharedTemplate by remember(
                            youtubeSettings.biliVideoNameTemplate,
                            youtubeSettings.youtubeOutputTemplate
                        ) {
                            mutableStateOf(
                                FileNameTemplate.unifiedUserTemplate(
                                    youtubeSettings.biliVideoNameTemplate,
                                    youtubeSettings.youtubeOutputTemplate,
                                    youtubeSettings.biliMixedNameTemplate
                                )
                            )
                        }
                        var sharedTemplateError by remember { mutableStateOf<String?>(null) }
                        fun applySharedTemplate(next: String) {
                            sharedTemplate = next
                            runCatching {
                                val normalized = com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
                                    .normalizeTemplate(next, "{title}")
                                val youtubeTemplate = com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
                                    .normalizeYoutubeOutputTemplate(FileNameTemplate.toYtDlpTemplate(normalized))
                                normalized to youtubeTemplate
                            }.onSuccess { (normalized, youtubeTemplate) ->
                                sharedTemplateError = null
                                saveSettings(
                                    youtubeSettings.copy(
                                        biliVideoNameTemplate = normalized,
                                        biliAudioNameTemplate = normalized,
                                        biliMixedNameTemplate = normalized,
                                        youtubeOutputTemplate = youtubeTemplate,
                                        youtubeAudioOutputTemplate = youtubeTemplate
                                    )
                                )
                            }.onFailure { failure ->
                                sharedTemplateError = failure.message ?: "文件名模板无效"
                            }
                        }
                        Text(
                            "点选变量插入模板。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = sharedTemplate,
                            onValueChange = ::applySharedTemplate,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("文件名模板") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            shape = MaterialTheme.shapes.medium
                        )
                        FlowRowCompat {
                            listOf(
                                "{title}" to "标题",
                                "{uploader}" to "UP主",
                                "{part}" to "分P",
                                "{index}" to "序号",
                                "{quality}" to "画质",
                                "{date}" to "日期",
                                "{id}" to "ID"
                            ).forEach { (token, label) ->
                                FilterChip(
                                    selected = sharedTemplate.contains(token),
                                    onClick = {
                                        if (!sharedTemplate.contains(token)) applySharedTemplate(if (sharedTemplate.isBlank()) token else "$sharedTemplate-$token")
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                        sharedTemplateError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        val previewContext = FileNameContext(
                            title = "猫和老鼠名场面",
                            uploader = "官方频道",
                            part = "第1P",
                            quality = "1080P",
                            date = "2026-12-20",
                            id = "170001",
                            index = "01"
                        )
                        val previewName = FileNameTemplate.render(sharedTemplate, previewContext, "mp4")
                        Text(
                            "视频文件预览：$previewName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "音频文件预览：$previewName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SettingsGroup("子目录") {
                        SettingsSwitchRow(
                            "按站点建立子目录",
                            "将不同站点的下载分别归档。",
                            youtubeSettings.splitOutputByExtractor
                        ) { saveSettings(youtubeSettings.copy(splitOutputByExtractor = it)) }
                        SettingsSwitchRow(
                            "按播放列表标题建立子目录",
                            "播放列表任务按列表名称归档。",
                            youtubeSettings.splitOutputByPlaylist
                        ) { saveSettings(youtubeSettings.copy(splitOutputByPlaylist = it)) }
                    }
                        SettingsGroup("临时文件管理") {
                            Text(
                                "清理失败任务残留与 7 天以上的无主分片，不影响已完成文件。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onCleanupTemporaryFiles,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("清理临时文件") }
                        }
                    }
                    SettingsPage.NETWORK -> {
                        SettingsGroup("网络类型") {
                            SettingsSwitchRow("允许计费网络",
                                "关闭后只在非计费网络运行；“仅 Wi-Fi 下载”优先级更高。",
                                youtubeSettings.meteredNetworks) {
                                saveSettings(youtubeSettings.copy(meteredNetworks = it))
                            }
                        }
                        var proxyDraft by remember(youtubeSettings.proxy) { mutableStateOf(youtubeSettings.proxy) }
                        var proxyError by remember { mutableStateOf<String?>(null) }
                        SettingsGroup("请求身份与请求头") {
                            var customUserAgent by remember(youtubeSettings.customUserAgent) {
                                mutableStateOf(youtubeSettings.customUserAgent)
                            }
                            OutlinedTextField(
                                value = customUserAgent,
                                onValueChange = {
                                    customUserAgent = it
                                    runCatching { YoutubeSettingsValidation.normalizeUserAgent(it) }
                                        .onSuccess { normalized ->
                                            saveSettings(youtubeSettings.copy(customUserAgent = normalized))
                                        }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("自定义 User-Agent") },
                                placeholder = { Text("留空使用 yt-dlp 默认值") },
                                singleLine = true
                            )
                        }
                                                SettingsGroup("网络连接") {
                            OutlinedTextField(
                                value = proxyDraft,
                                onValueChange = {
                                    proxyDraft = it
                                    proxyError = null
                                    runCatching { YoutubeSettingsValidation.normalizeProxy(it) }
                                        .onSuccess { normalized ->
                                            saveSettings(youtubeSettings.copy(proxy = normalized))
                                        }
                                        .onFailure { proxyError = it.message ?: "代理地址格式无效" }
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
                                                SettingsGroup("传输与重试") {
                                                    Text(
                                                        "控制网络解析与下载连接的重试行为。",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                            Text("下载间隔：${youtubeSettings.downloadDelaySeconds} 秒", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = youtubeSettings.downloadDelaySeconds.toFloat(),
                                onValueChange = { saveSettings(youtubeSettings.copy(downloadDelaySeconds = it.toInt())) },
                                valueRange = 0f..60f,
                                steps = 0
                            )
                            Text(
                                "限制新任务的启动频率；对单个视频任务无效。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("请求重试：${youtubeSettings.retries} 次", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.retries.toFloat(),
                                onValueChange = { saveSettings(youtubeSettings.copy(retries = it.toInt())) },
                                valueRange = 0f..100f, steps = 0)
                            Text("HLS/DASH 分片重试：${youtubeSettings.fragmentRetries} 次", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.fragmentRetries.toFloat(),
                                onValueChange = { saveSettings(youtubeSettings.copy(fragmentRetries = it.toInt())) },
                                valueRange = 0f..100f, steps = 0)
                            Text("连接超时：${youtubeSettings.socketTimeoutSeconds} 秒", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.socketTimeoutSeconds.toFloat(),
                                onValueChange = { saveSettings(youtubeSettings.copy(socketTimeoutSeconds = it.toInt())) },
                                valueRange = 5f..300f, steps = 0)
                            SettingsSwitchRow("优先使用 IPv4", "解析和下载时不尝试 IPv6；部分网络环境下可能更稳定。", youtubeSettings.forceIpv4) {
                                saveSettings(youtubeSettings.copy(forceIpv4 = it))
                            }
                            SettingsSwitchRow("跳过证书校验", "会降低 HTTPS 连接安全性；开启前需要再次确认。", youtubeSettings.noCheckCertificates) {
                                if (it) confirmDisableCertificateCheck = true
                                else saveSettings(youtubeSettings.copy(noCheckCertificates = false))
                            }
                            var rate by remember(youtubeSettings.rateLimit) { mutableStateOf(youtubeSettings.rateLimit) }
                            var buffer by remember(youtubeSettings.bufferSize) { mutableStateOf(youtubeSettings.bufferSize) }
                            OutlinedTextField(rate, {
                                rate = it
                                runCatching {
                                    YoutubeSettingsValidation.normalizeRate(it)
                                    YoutubeSettingsValidation.normalizeBuffer(buffer)
                                }.onSuccess {
                                    saveSettings(youtubeSettings.copy(rateLimit = rate.trim(), bufferSize = buffer.trim()))
                                }
                            }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("全局下载速度上限") }, placeholder = { Text("例如 2M；留空表示不限速") }, singleLine = true)
                            OutlinedTextField(buffer, {
                                buffer = it
                                runCatching {
                                    YoutubeSettingsValidation.normalizeRate(rate)
                                    YoutubeSettingsValidation.normalizeBuffer(it)
                                }.onSuccess {
                                    saveSettings(youtubeSettings.copy(rateLimit = rate.trim(), bufferSize = buffer.trim()))
                                }
                            }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("接收缓冲区大小") }, placeholder = { Text("例如 16M，留空使用默认值") }, singleLine = true)
                        }
                    }
                    SettingsPage.PROCESSING -> {
                                                SettingsGroup("媒体附加文件") {
                            Text("以下选项保存为新的默认值。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SettingsSwitchRow("自动刷新过期播放地址", "播放地址失效时重新请求源站信息。", youtubeSettings.autoRefreshExpiredUrls) {
                                saveSettings(youtubeSettings.copy(autoRefreshExpiredUrls = it))
                            }
                            SettingsSwitchRow("默认下载封面", "为新任务保存视频封面。", youtubeSettings.biliDownloadCover) {
                                saveSettings(youtubeSettings.copy(biliDownloadCover = it))
                            }
                            SettingsSwitchRow("默认下载弹幕", "下载视频弹幕，可保存原始 XML 或转换为 ASS 字幕。", youtubeSettings.biliDownloadDanmaku) {
                                saveSettings(youtubeSettings.copy(biliDownloadDanmaku = it))
                            }
                            if (youtubeSettings.biliDownloadDanmaku) {
                                Text("弹幕文件格式", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    listOf("xml" to "原始 XML", "ass" to "ASS 字幕").forEach { (value, label) ->
                                        FilterChip(
                                            selected = youtubeSettings.biliDanmakuFormat == value,
                                            onClick = { saveSettings(youtubeSettings.copy(biliDanmakuFormat = value)) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                                if (youtubeSettings.biliDanmakuFormat == "ass") {
                                    SettingsSwitchRow("将弹幕烧录进视频", "重新编码视频并把弹幕画面写入成品；会增加封装时间和文件体积。", youtubeSettings.biliBurnDanmaku) {
                                        saveSettings(youtubeSettings.copy(biliBurnDanmaku = it))
                                    }
                                }
                            }
                            SettingsSwitchRow("默认下载字幕", "下载 网站 提供的字幕，可保留 JSON 或转换为 SRT / ASS。", youtubeSettings.biliDownloadSubtitles) {
                                saveSettings(youtubeSettings.copy(biliDownloadSubtitles = it))
                            }
                            if (youtubeSettings.biliDownloadSubtitles) {
                                Text("字幕文件格式", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    listOf("json" to "原始 JSON", "srt" to "SRT", "ass" to "ASS").forEach { (value, label) ->
                                        FilterChip(
                                            selected = youtubeSettings.biliSubtitleFormat == value,
                                            onClick = { saveSettings(youtubeSettings.copy(biliSubtitleFormat = value)) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                            Text("视频编码偏好", style = MaterialTheme.typography.titleSmall)
                            Text("AVC 兼容性最好。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                listOf("avc" to "AVC / H.264", "hevc" to "HEVC / H.265", "av1" to "AV1", "any" to "不限制").forEach { (key, label) ->
                                    FilterChip(selected = youtubeSettings.preferredVideoCodec == key,
                                        onClick = {
                                            saveSettings(youtubeSettings.copy(
                                                preferredVideoCodec = key,
                                                preferredYoutubeVideoCodec = key
                                            ))
                                        },
                                        label = { Text(label) })
                                }
                            }
                        }
                                                SettingsGroup("容器与重编码") {
                            Text("无损重封装容器（--remux-video，不转码）", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("" to "默认", "mp4" to "MP4", "mkv" to "MKV", "mov" to "MOV").forEach { (v, label) ->
                                    FilterChip(selected = youtubeSettings.remuxVideoFormat == v,
                                        onClick = { saveSettings(youtubeSettings.copy(remuxVideoFormat = v, recodeVideoFormat = if (v.isNotBlank()) "" else youtubeSettings.recodeVideoFormat)) },
                                        label = { Text(label) })
                                }
                            }
                            Text("转码重编码容器（--recode-video）", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("" to "不转码", "mp4" to "MP4", "mkv" to "MKV", "webm" to "WebM").forEach { (v, label) ->
                                    FilterChip(selected = youtubeSettings.recodeVideoFormat == v,
                                        onClick = { saveSettings(youtubeSettings.copy(recodeVideoFormat = v, remuxVideoFormat = "")) },
                                        label = { Text(label) })
                                }
                            }
                            Text("封面格式转换（--convert-thumbnails）", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("" to "原格式", "jpg" to "JPG", "png" to "PNG", "webp" to "WebP").forEach { (v, label) ->
                                    FilterChip(selected = youtubeSettings.thumbnailFormat == v,
                                        onClick = { saveSettings(youtubeSettings.copy(thumbnailFormat = v)) },
                                        label = { Text(label) })
                                }
                            }
                        }
                        SettingsGroup("媒体格式") {
                            Text("YouTube / 通用合并容器", style = MaterialTheme.typography.titleSmall)
                            Text("yt-dlp 下载与封装使用的容器；不确定时建议选择 MP4。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                YoutubeDownloadSettings.containers.forEach { value ->
                                    FilterChip(
                                        selected = youtubeSettings.container == value,
                                        onClick = { saveSettings(youtubeSettings.copy(container = value)) },
                                        label = { Text(value.uppercase()) }
                                    )
                                }
                            }
                            Text("哔哩哔哩输出容器", style = MaterialTheme.typography.titleSmall)
                            Text("原生引擎封装 DASH / DURL 时使用的容器，与上面的通用容器独立保存。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                listOf("mp4", "mkv", "flv", "ts", "mov", "avi", "m4v", "webm", "wmv", "mpg").forEach { value ->
                                    FilterChip(
                                        selected = youtubeSettings.biliOutputContainer == value,
                                        onClick = { saveSettings(youtubeSettings.copy(biliOutputContainer = value)) },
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
                                            onClick = { saveSettings(youtubeSettings.copy(audioFormat = value)) },
                                            label = { Text(value.uppercase()) }
                                        )
                                    }
                                }
                                Text("音频码率", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    YoutubeDownloadSettings.audioQualities.forEach { value ->
                                        FilterChip(
                                            selected = youtubeSettings.audioQuality == value,
                                            onClick = { saveSettings(youtubeSettings.copy(audioQuality = value)) },
                                            label = { Text("${value}k") }
                                        )
                                    }
                                }
                            }
                        }
                        SettingsGroup("格式偏好") {
                            Text("视频编码偏好在上方统一设置。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { showAdvancedFormatOptions = !showAdvancedFormatOptions },
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (showAdvancedFormatOptions) "收起高级格式选项" else "高级格式选项")
                            }
                            if (showAdvancedFormatOptions) {
                            SettingsSwitchRow(
                                "仅在音频模式转换格式",
                                "开启后按上方所选格式转换。",
                                youtubeSettings.convertAudioFormat
                            ) {
                                saveSettings(youtubeSettings.copy(convertAudioFormat = it))
                            }
                            Text("音频编码偏好", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("any" to "不限", "aac" to "AAC", "opus" to "Opus", "vorbis" to "Vorbis", "mp3" to "MP3", "flac" to "FLAC")
                                    .forEach { (key, label) ->
                                        FilterChip(
                                            selected = youtubeSettings.preferredYoutubeAudioCodec == key,
                                            onClick = { saveSettings(youtubeSettings.copy(preferredYoutubeAudioCodec = key)) },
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
                                        .onSuccess { saveSettings(youtubeSettings.copy(preferredVideoFormatId = it)) }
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
                                        .onSuccess { saveSettings(youtubeSettings.copy(preferredAudioFormatId = it)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("首选音频格式 ID / 选择器") },
                                supportingText = { Text("留空自动选择；可填 251 等源站格式 ID。") },
                                singleLine = true
                            )
                            SettingsSwitchRow(
                                "按音频 / 视频分别排序",
                                "分别设置音频与视频的格式排序。",
                                youtubeSettings.formatSortingEnabled
                            ) {
                                saveSettings(youtubeSettings.copy(formatSortingEnabled = it))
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
                                            .onSuccess { saveSettings(youtubeSettings.copy(videoFormatSort = it)) }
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
                                            .onSuccess { saveSettings(youtubeSettings.copy(audioFormatSort = it)) }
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
                                saveSettings(youtubeSettings.copy(writeSubtitles = it))
                            }
                            var manualSubtitleLanguages by remember(youtubeSettings.subtitleLanguages) {
                                mutableStateOf(youtubeSettings.subtitleLanguages)
                            }
                            OutlinedTextField(
                                value = manualSubtitleLanguages,
                                onValueChange = { value ->
                                    manualSubtitleLanguages = value
                                    runCatching { YoutubeSettingsValidation.normalizeSubtitleLanguages(value) }
                                        .onSuccess { saveSettings(youtubeSettings.copy(subtitleLanguages = it)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("手动字幕语言") },
                                supportingText = {
                                    Text("all 或逗号分隔，如 zh-Hans,en")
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
                                        onClick = { saveSettings(youtubeSettings.copy(subtitleFormat = value)) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            SettingsSwitchRow(
                                "嵌入后保留外部字幕文件",
                                "同时保留下载的字幕文件并嵌入媒体。",
                                youtubeSettings.keepSubtitleFiles
                            ) {
                                saveSettings(youtubeSettings.copy(keepSubtitleFiles = it))
                            }
                            }
                        }
                                                SettingsGroup("媒体处理") {
                            SettingsSwitchRow("嵌入媒体元数据", "将标题、上传者等信息写入媒体文件。", youtubeSettings.embedMetadata) {
                                saveSettings(youtubeSettings.copy(embedMetadata = it))
                            }
                            TextButton(onClick = { showMoreMediaOptions = !showMoreMediaOptions },
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (showMoreMediaOptions) "收起更多媒体选项" else "更多媒体选项")
                            }
                            if (showMoreMediaOptions) {
                                SettingsSwitchRow("保存视频描述", "额外保存描述文本文件。", youtubeSettings.writeDescription) {
                                    saveSettings(youtubeSettings.copy(writeDescription = it))
                                }
                                SettingsSwitchRow("保存 info.json", "保留 yt-dlp 元数据 JSON。", youtubeSettings.writeInfoJson) {
                                    saveSettings(youtubeSettings.copy(writeInfoJson = it))
                                }
                            }
                            SettingsSwitchRow("嵌入封面", "将缩略图嵌入支持的音频容器。", youtubeSettings.embedThumbnail) {
                                saveSettings(youtubeSettings.copy(embedThumbnail = it))
                            }
                            SettingsSwitchRow("下载封面图片", "额外保存独立缩略图文件。", youtubeSettings.writeThumbnail) {
                                saveSettings(youtubeSettings.copy(writeThumbnail = it))
                            }
                            SettingsSwitchRow("嵌入字幕", "将已下载字幕封装进支持的媒体容器。", youtubeSettings.embedSubtitles) {
                                saveSettings(youtubeSettings.copy(embedSubtitles = it))
                            }
                            SettingsSwitchRow("嵌入章节", "保留视频章节标记并写入媒体文件。", youtubeSettings.embedChapters) {
                                saveSettings(youtubeSettings.copy(embedChapters = it))
                            }
                            if (showMoreMediaOptions) {
                            SettingsSwitchRow("按章节拆分文件", "按视频章节分别输出文件；源视频需要提供章节信息。", youtubeSettings.splitByChapters) {
                                saveSettings(youtubeSettings.copy(splitByChapters = it))
                            }
                            SettingsSwitchRow("保留多个音轨", "当源视频提供多个音轨时允许合并多个音轨。", youtubeSettings.audioMultiStreams) {
                                saveSettings(youtubeSettings.copy(audioMultiStreams = it))
                            }
                            var clipStart by remember(youtubeSettings.videoClipStart) { mutableStateOf(youtubeSettings.videoClipStart) }
                            var clipEnd by remember(youtubeSettings.videoClipEnd) { mutableStateOf(youtubeSettings.videoClipEnd) }
                            var clipError by remember { mutableStateOf<String?>(null) }
                            Text("视频片段裁剪", style = MaterialTheme.typography.titleSmall)
                            Text("支持秒数、MM:SS、HH:MM:SS，留空为完整视频。",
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
                                                saveSettings(youtubeSettings.copy(videoClipStart = range.first, videoClipEnd = range.second))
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
                                                saveSettings(youtubeSettings.copy(videoClipStart = range.first, videoClipEnd = range.second))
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
                                saveSettings(youtubeSettings.copy(forceKeyframesAtCuts = it))
                            }
                            SettingsSwitchRow("保留源文件修改时间", "尝试将输出文件时间设置为源站媒体时间。", youtubeSettings.mtime) {
                                saveSettings(youtubeSettings.copy(mtime = it))
                            }
                            SettingsSwitchRow("下载自动生成字幕", "除手动字幕外，也请求自动字幕。", youtubeSettings.writeAutoSubtitles) {
                                saveSettings(youtubeSettings.copy(writeAutoSubtitles = it))
                            }
                            var subtitleLang by remember(youtubeSettings.subtitleAutoLanguages) {
                                mutableStateOf(youtubeSettings.subtitleAutoLanguages)
                            }
                            OutlinedTextField(
                                subtitleLang,
                                { value ->
                                    subtitleLang = value
                                    runCatching { YoutubeSettingsValidation.normalizeSubtitleLanguages(value) }
                                        .onSuccess { saveSettings(youtubeSettings.copy(subtitleAutoLanguages = it)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("自动生成字幕语言") },
                                supportingText = { Text("all 或逗号分隔的语言代码") }
                            )
                            }
                        }
                        SettingsGroup("下载增强") {
                            SettingsSwitchRow("aria2c 外部下载器", "直链交给原生 aria2c 下载。", youtubeSettings.useAria2c) {
                                saveSettings(
                                    youtubeSettings.copy(
                                        useAria2c = it,
                                        useGoDownloader = if (it) false else youtubeSettings.useGoDownloader
                                    )
                                )
                            }
                            SettingsSwitchRow("Go 多连接下载器", "内置 Go 下载器，8～16 段并发、支持续传。", youtubeSettings.useGoDownloader) {
                                saveSettings(
                                    youtubeSettings.copy(
                                        useGoDownloader = it,
                                        useAria2c = if (it) false else youtubeSettings.useAria2c
                                    )
                                )
                            }
                            SettingsSwitchRow("DeArrow 标题净化", "用社区提交的标题替换原标题。", youtubeSettings.deArrowEnabled) {
                                saveSettings(youtubeSettings.copy(deArrowEnabled = it))
                            }
                            SettingsSwitchRow("自动查找并嵌入歌词", "按曲名与作者匹配歌词，失败不中断下载。", youtubeSettings.lyricsEnabled) {
                                saveSettings(youtubeSettings.copy(lyricsEnabled = it))
                            }
                            if (youtubeSettings.lyricsEnabled) {
                                Text("歌词精度", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    listOf("plain" to "纯文本", "line" to "逐行同步", "word" to "逐词同步").forEach { (value, label) ->
                                        FilterChip(selected = youtubeSettings.lyricsLevel == value,
                                            onClick = { saveSettings(youtubeSettings.copy(lyricsLevel = value)) },
                                            label = { Text(label) })
                                    }
                                }
                                SettingsSwitchRow("嵌入歌词标签", "写入支持的 MP3、M4A、MP4、Opus、Ogg、FLAC 标签。", youtubeSettings.lyricsEmbed) {
                                    saveSettings(youtubeSettings.copy(lyricsEmbed = it))
                                }
                                SettingsSwitchRow("另存 LRC 文件", "有时间轴时在媒体文件旁生成 .lrc 文件。", youtubeSettings.lyricsSaveLrc) {
                                    saveSettings(youtubeSettings.copy(lyricsSaveLrc = it))
                                }
                                var providerOrder by remember(youtubeSettings.lyricsProviderOrder) {
                                    mutableStateOf(youtubeSettings.lyricsProviderOrder)
                                }
                                OutlinedTextField(
                                    value = providerOrder,
                                    onValueChange = { value ->
                                        providerOrder = value
                                        val normalized = YoutubeSettingsValidation.normalizeLyricsOrder(value)
                                        saveSettings(youtubeSettings.copy(lyricsProviderOrder = normalized))
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("歌词来源优先顺序") },
                                    supportingText = {
                                        Text("用 | 分隔来源名称")
                                    },
                                    minLines = 2,
                                    maxLines = 3
                                )
                            }
                            SettingsSwitchRow("字幕烧录进视频", "用 FFmpeg 烧录字幕，需重新编码。", youtubeSettings.burnSubtitles) {
                                saveSettings(youtubeSettings.copy(
                                    burnSubtitles = it,
                                    writeSubtitles = if (it) true else youtubeSettings.writeSubtitles
                                ))
                            }
                            if (youtubeSettings.burnSubtitles) {
                                Text("FFmpeg 编码预设", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    listOf("ultrafast", "superfast", "veryfast", "faster", "fast", "medium", "slow").forEach { preset ->
                                        FilterChip(selected = youtubeSettings.burnSubtitlePreset == preset,
                                            onClick = { saveSettings(youtubeSettings.copy(burnSubtitlePreset = preset)) },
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
                        var checkClipboard by remember {
                            mutableStateOf(context.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE).getBoolean("check_clipboard", true))
                        }
                        SettingsGroup("首页行为") {
                            SettingsSwitchRow("首页检测剪贴板链接", "首页检测到剪贴板链接时提示填入。", checkClipboard) { enabled ->
                                checkClipboard = enabled
                                context.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE).edit().putBoolean("check_clipboard", enabled).apply()
                            }
                        }
                        SettingsGroup("强调色") {
                            Text(
                                if (dynamicColor) "已跟随壁纸配色，关闭动态取色后可手动选择"
                                else "默认玫瑰粉",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            FlowRowCompat {
                                val options = listOf(
                                    Triple("玫瑰粉 · 默认", null, "默认"),
                                    Triple("樱花粉", com.sxsbsxs.biliandyt.ui.theme.AccentSakura, "樱"),
                                    Triple("珊瑚红", com.sxsbsxs.biliandyt.ui.theme.AccentCoral, "珊"),
                                    Triple("琥珀橙", com.sxsbsxs.biliandyt.ui.theme.AccentAmber, "橙"),
                                    Triple("森林绿", com.sxsbsxs.biliandyt.ui.theme.AccentForest, "绿"),
                                    Triple("青绿", com.sxsbsxs.biliandyt.ui.theme.AccentTeal, "青"),
                                    Triple("天空蓝", com.sxsbsxs.biliandyt.ui.theme.AccentSky, "蓝"),
                                    Triple("靛蓝", AccentIndigo, "靛"),
                                    Triple("紫罗兰", com.sxsbsxs.biliandyt.ui.theme.AccentViolet, "紫")
                                )
                                options.forEach { (label, color, _) ->
                                    val swatch = color ?: com.sxsbsxs.biliandyt.ui.theme.AccentRose
                                    val isSelected = if (color == null) accent == null else accent == color
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onAccentChange(color) },
                                        enabled = !dynamicColor,
                                        shape = RoundedCornerShape(999.dp),
                                        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary) else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ),
                                        label = {
                                            Row(verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                                Surface(
                                                    modifier = Modifier.size(14.dp),
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = swatch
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
                        SettingsGroup("附加 yt-dlp 参数与重置") {
                            var extraDraft by remember(youtubeSettings.extraDownloadArgs) { mutableStateOf(youtubeSettings.extraDownloadArgs) }
                            OutlinedTextField(
                                value = extraDraft,
                                onValueChange = { extraDraft = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("下载附加自定义参数（Extra commands）") },
                                supportingText = { Text("如 --prefer-free-formats，禁止 -o/--exec 等参数") },
                                minLines = 2
                            )
                            Button(onClick = { saveSettings(youtubeSettings.copy(extraDownloadArgs = extraDraft.trim())) }, modifier = Modifier.fillMaxWidth()) {
                                Text("保存附加参数")
                            }
                            OutlinedButton(onClick = { confirmResetSettings = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("恢复全部设置为默认值")
                            }
                            if (confirmResetSettings) {
                                AlertDialog(
                                    onDismissRequest = { confirmResetSettings = false },
                                    title = { Text("恢复默认设置？") },
                                    text = { Text("下载、网络与媒体偏好恢复默认，Cookie 与账号保留。") },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            confirmResetSettings = false
                                            saveSettings(YoutubeDownloadSettings())
                                        }) { Text("确认恢复") }
                                    },
                                    dismissButton = { TextButton(onClick = { confirmResetSettings = false }) { Text("取消") } }
                                )
                            }
                        }
                        SettingsGroup("配置迁移与备份") {
                            Text(
                                "仅迁移下载偏好，不包含 Cookie、令牌或代理密码。",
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

                                                SettingsGroup("高级解析") {
                            Text("播放器客户端", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "自动模式会依次尝试可用客户端。",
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
                                        onClick = { saveSettings(youtubeSettings.copy(playerClient = client)) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            SettingsSwitchRow("SponsorBlock 章节处理", "标记社区识别的广告、自我推广和片头片尾片段。",
                                youtubeSettings.sponsorBlock) {
                                saveSettings(youtubeSettings.copy(sponsorBlock = it))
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
                                            saveSettings(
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
                            var sponsorApiDraft by remember(youtubeSettings.sponsorBlockApiUrl) {
                                mutableStateOf(youtubeSettings.sponsorBlockApiUrl)
                            }
                            OutlinedTextField(
                                value = sponsorApiDraft,
                                onValueChange = { sponsorApiDraft = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("SponsorBlock API 地址（可选）") },
                                supportingText = { Text("留空使用官方 sponsor.ajay.app；仅支持 http/https 地址。") },
                                singleLine = true
                            )
                            Button(
                                onClick = { saveSettings(youtubeSettings.copy(sponsorBlockApiUrl = sponsorApiDraft.trim())) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("保存 API 地址") }
                            SettingsSwitchRow(
                                "禁用扁平播放列表解析",
                                "播放列表解析时逐个抓取完整视频信息；速度更慢但条目数据更完整。",
                                youtubeSettings.disableFlatPlaylist
                            ) {
                                saveSettings(youtubeSettings.copy(disableFlatPlaylist = it))
                            }
                            TextButton(onClick = { developerOptionsExpanded = !developerOptionsExpanded },
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (developerOptionsExpanded) "收起开发者选项" else "开发者选项")
                            }
                            if (developerOptionsExpanded) {
                                var extractorArgs by remember(youtubeSettings.extractorArgs) { mutableStateOf(youtubeSettings.extractorArgs) }
                                OutlinedTextField(extractorArgs, { value ->
                                    extractorArgs = value
                                    runCatching { YoutubeSettingsValidation.normalizeExtractorArgs(value) }
                                        .onSuccess { saveSettings(youtubeSettings.copy(extractorArgs = it)) }
                                }, modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Extractor 参数") }, supportingText = { Text("仅接受受限参数文本；有效输入自动保存，不允许执行命令或加载插件。") })
                                var sort by remember(youtubeSettings.formatSort) { mutableStateOf(youtubeSettings.formatSort) }
                                OutlinedTextField(sort, { value ->
                                    sort = value
                                    runCatching { YoutubeSettingsValidation.normalizeFormatSort(value) }
                                        .onSuccess { saveSettings(youtubeSettings.copy(formatSort = it)) }
                                }, modifier = Modifier.fillMaxWidth(),
                                    label = { Text("格式排序表达式") }, supportingText = { Text("yt-dlp format sort 语法，例如 +res,+fps；有效输入自动保存。") })
                            }
                        }

                        SettingsGroup("自动 PO Token（BotGuard WebView）") {
                            SettingsSwitchRow(
                                "自动获取网页验证令牌",
                                "使用内置 WebView 完成网页验证，令牌仅用于当前任务。",
                                youtubeSettings.autoPoTokenProvider
                            ) {
                                saveSettings(youtubeSettings.copy(autoPoTokenProvider = it))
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
                                "按网址正则匹配 Player Client 与 PO Token，每行一条。",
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
                                label = { Text("匹配视频 URL 的正则表达式") },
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
                            OutlinedButton(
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
                                        saveSettings(youtubeSettings.copy(playerClientProfiles = normalized))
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
                            ) { Text(if (editingProfileId == null) "添加匹配规则" else "应用规则修改") }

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
                                                        if (profile.urlRegex.isEmpty()) "全部视频链接"
                                                        else profile.urlRegex.joinToString(" · "),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Checkbox(
                                                    checked = profile.enabled,
                                                    onCheckedChange = { enabled ->
                                                        saveSettings(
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
                                                    saveSettings(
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
                                "保存常用的安全下载参数组合，可设为默认模板。",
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
                                        saveSettings(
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
                                                saveSettings(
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
                                            saveSettings(
                                                youtubeSettings.copy(
                                                    commandTemplates = remaining,
                                                    selectedCommandTemplateId = if (youtubeSettings.selectedCommandTemplateId == template.id) "" else youtubeSettings.selectedCommandTemplateId
                                                )
                                            )
                                        }) { Text("删除") }
                                    }
                                }
                                TextButton(
                                    onClick = { saveSettings(youtubeSettings.copy(selectedCommandTemplateId = "")) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("不使用自定义模板") }
                            }
                        }


                        SettingsGroup("PO Token 获取策略") {
                            Text("策略", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("auto" to "自动", "always" to "始终尝试", "never" to "禁用").forEach { (value, label) ->
                                    FilterChip(selected = youtubeSettings.fetchPotPolicy == value,
                                        onClick = { saveSettings(youtubeSettings.copy(fetchPotPolicy = value)) },
                                        label = { Text(label) })
                                }
                            }
                            Text("使用内置网页验证按需生成 Token，需要 Android System WebView。。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        SettingsGroup("本机数据") {
                            InfoRow("下载记录", "${taskCount} 条")
                            InfoRow("账号凭证", "使用 Android Keystore 加密")
                            InfoRow("日志", "不会主动记录 Cookie 或密码")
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
                                    runCatching { withContext(Dispatchers.IO) { fetchLatestGitHubRelease("sxsbsxs", "video-downloader") } }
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
                            InfoRow("已安装 yt-dlp 版本", YtDlpRuntimeUpdater.currentVersion(context))
                            InfoRow("更新方式", "从官方 PyPI 获取更新并校验 SHA-256，重启后生效。")
                            OutlinedButton(enabled = !checkingYtDlpUpdate, onClick = {
                                scope.launch {
                                    checkingYtDlpUpdate = true
                                    ytDlpUpdateMessage = "正在检查 yt-dlp 官方版本…"
                                    runCatching { withContext(Dispatchers.IO) { fetchLatestGitHubRelease("yt-dlp", "yt-dlp") } }
                                        .onSuccess { release ->
                                            latestYtDlpRelease = release
                                            ytDlpUpdateMessage = if (isVersionNewer(release.tag, YtDlpRuntimeUpdater.currentVersion(context))) "发现新版本：" + release.tag + "。可使用下方按钮安全更新组件。" else "已安装组件已是最新或上游尚无更新。"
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
                            TextButton(onClick = { uriHandler.openUri("https://mirrors.tuna.tsinghua.edu.cn/help/pypi/") }, modifier = Modifier.fillMaxWidth()) {
                                Text("查看 PyPI 镜像说明")
                            }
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
                                "媒体下载器 · " + com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME,
                                modifier = Modifier.fillMaxWidth().combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        clipboard.setText(AnnotatedString(
                                            "媒体下载器\nversion=" + com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME +
                                                "\nversionCode=" + com.sxsbsxs.biliandyt.BuildConfig.VERSION_CODE +
                                                "\napplicationId=" + com.sxsbsxs.biliandyt.BuildConfig.APPLICATION_ID
                                        ))
                                    }
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text("长按版本信息可复制构建信息。", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            InfoRow("下载引擎", "多引擎媒体解析")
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
                title = { Text("导入网站登录 Cookie？") },
                text = {
                    Text("备份含登录凭证，导入后将加密保存在本机。")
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
                                    transferMessage = "登录 Cookie 已加密导入为配置：" + it.name
                                    pendingCookieBackup = null
                                }.onFailure {
                                    transferMessage = "Cookie 导入失败：" + (it.message ?: "备份中没有有效的网页登录凭证")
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
                text = { Text("仅在排查证书问题时临时开启。") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDisableCertificateCheck = false
                        saveSettings(youtubeSettings.copy(noCheckCertificates = true))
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
                    TextButton(onClick = { uriHandler.openUri("https://github.com/sxsbsxs/video-downloader/blob/main/THIRD_PARTY_NOTICES.md") }) { Text("打开完整声明") }
                }
            )
        }
        if (confirmClearAccount != null) {
            val accountLabel = if (confirmClearAccount == "bili") "扫码登录账号" else "网页登录"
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