package com.sxsbsxs.biliandyt.ui

import android.webkit.CookieManager
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import android.webkit.MimeTypeMap
import java.io.File
import com.sxsbsxs.biliandyt.security.BiliQrLoginService
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.data.settings.ThemePreference
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.DownloadManager
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.diagnostics.DownloadLogStore
import com.sxsbsxs.biliandyt.engine.bilibili.BiliLinkParser
import com.sxsbsxs.biliandyt.engine.bilibili.BiliMediaProbe
import com.sxsbsxs.biliandyt.engine.bilibili.BiliCollectionProbe
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileStore
import com.sxsbsxs.biliandyt.security.YoutubeAccountProfileService
import com.sxsbsxs.biliandyt.security.NetscapeCookieCodec
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpMetadataProbe
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpPlaylistProbe
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpRuntimeUpdater
import com.sxsbsxs.biliandyt.ui.screens.*
import com.sxsbsxs.biliandyt.ui.theme.AppThemeMode
import com.sxsbsxs.biliandyt.ui.theme.AccentIndigo
import com.sxsbsxs.biliandyt.ui.theme.BilibiliBlue
import com.sxsbsxs.biliandyt.ui.theme.BilibiliPink
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("首页", Icons.Outlined.Home),
    DOWNLOADS("下载", Icons.Outlined.Download),
    QUEUE("队列", Icons.Outlined.Downloading),
    MORE("更多", Icons.Outlined.MoreHoriz),
}

private enum class SubPage {
    NONE, SETTINGS, SETTINGS_UPDATE, SETTINGS_ACCOUNTS, FORMATS,
    BILI_LOGIN, YOUTUBE_LOGIN, YOUTUBE_COOKIES, PLAYER, LOGS, LOG_DETAIL,
    COMMAND_TEMPLATES, OBSERVE_SOURCES, ONBOARDING, TERMINAL
}

private data class DuplicatePrompt(val message: String, val onContinue: () -> Unit)

private fun readRecentQueries(context: android.content.Context): List<String> =
    context.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE)
        .getString("recent_queries", null)
        .orEmpty()
        .split('\n')
        .map(String::trim)
        .filter(String::isNotBlank)
        .take(8)

@Composable
fun AppRoot(
    repository: DownloadRepository,
    manager: DownloadManager,
    sharedUrl: String?,
    onSharedUrlConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val store = remember(context) { AppSettingsStore(context) }
    val cookieVault = remember(context) { CookieVault(context) }
    val youtubeCookieProfileStore = remember(context) { YoutubeCookieProfileStore(context) }
    var youtubeCookieProfiles by remember(context) {
        mutableStateOf(youtubeCookieProfileStore.listProfiles())
    }

    val storedTheme by store.theme.collectAsState(initial = ThemePreference.SYSTEM)
    val dynamicColor by store.dynamicColor.collectAsState(initial = true)
    val accentPreference by store.accent.collectAsState(initial = null)
    val defaultQuality by store.defaultQuality.collectAsState(initial = "1080P")
    val youtubeSettings by store.youtubeSettings.collectAsState(
        initial = com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings()
    )
    var youtubeCookieSaved by remember(context) {
        mutableStateOf(
            runCatching { !cookieVault.read(CookieAccount.YOUTUBE).isNullOrBlank() }
                .getOrDefault(false)
        )
    }
    var biliCookieSaved by remember(context) {
        mutableStateOf(
            runCatching { !cookieVault.read(CookieAccount.BILIBILI).isNullOrBlank() }
                .getOrDefault(false)
        )
    }
    LaunchedEffect(cookieVault, youtubeCookieProfileStore) {
        val profiles = withContext(Dispatchers.IO) {
            if (!youtubeCookieProfileStore.hasProfiles()) {
                val legacyCookie = runCatching { cookieVault.read(CookieAccount.YOUTUBE) }.getOrNull()
                if (!legacyCookie.isNullOrBlank() && NetscapeCookieCodec.parse(legacyCookie).isNotEmpty()) {
                    youtubeCookieProfileStore.saveProfile(
                        name = "旧版网页登录 Cookie",
                        sourceUrl = "https://www.youtube.com/",
                        cookieText = legacyCookie,
                        enabled = true
                    )
                    // Remove the legacy fallback after migration; otherwise deleting the
                    // last profile could silently reactivate the old credential.
                    cookieVault.clear(CookieAccount.YOUTUBE)
                }
            }
            youtubeCookieProfileStore.listProfiles()
        }
        youtubeCookieProfiles = profiles
        youtubeCookieSaved = profiles.any { it.enabled } ||
            (!youtubeCookieProfileStore.hasProfiles() &&
                runCatching { !cookieVault.read(CookieAccount.YOUTUBE).isNullOrBlank() }.getOrDefault(false))
    }

    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var latestRelease by remember { mutableStateOf<AppRelease?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var installingUpdate by remember { mutableStateOf(false) }
    var appUpdateCheckFinished by remember { mutableStateOf(false) }
    var latestYtDlpVersion by remember { mutableStateOf<String?>(null) }
    var showYtDlpUpdateDialog by remember { mutableStateOf(false) }
    var installingYtDlpUpdate by remember { mutableStateOf(false) }
    var ytDlpUpdateMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(context) {
        val prefs = context.getSharedPreferences("app_update_check", android.content.Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("last_check_ms", 0L) >= 24L * 60L * 60L * 1000L) {
            runCatching { withContext(Dispatchers.IO) { fetchLatestAppRelease() } }
                .onSuccess { release ->
                    prefs.edit().putLong("last_check_ms", now).apply()
                    latestRelease = release
                    val skipped = prefs.getString("skipped_version", null)
                    showUpdateDialog = isNewerAppVersion(release.tag, com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME) && skipped != release.tag
                }
        }
        appUpdateCheckFinished = true
    }
    LaunchedEffect(context, appUpdateCheckFinished, showUpdateDialog, installingUpdate, latestRelease) {
        if (!appUpdateCheckFinished || showUpdateDialog || installingUpdate ||
            (latestRelease?.let { isNewerAppVersion(it.tag, com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME) } == true)
        ) return@LaunchedEffect
        val prefs = context.getSharedPreferences("ytdlp_update_check", android.content.Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("last_check_ms", 0L) >= 24L * 60L * 60L * 1000L) {
            runCatching {
                withContext(Dispatchers.IO) { YtDlpRuntimeUpdater.latestAvailableVersion() }
            }.onSuccess { version ->
                prefs.edit().putLong("last_check_ms", now).apply()
                latestYtDlpVersion = version
                val skipped = prefs.getString("skipped_version", null)
                showYtDlpUpdateDialog =
                    isNewerAppVersion(version, YtDlpRuntimeUpdater.currentVersion(context)) && skipped != version
            }
        }
    }
    var themeMode by remember { mutableStateOf(storedTheme.toAppThemeMode()) }
    var accent by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(storedTheme) { themeMode = storedTheme.toAppThemeMode() }
    LaunchedEffect(accentPreference) { accent = accentPreference.toAccentColor() }

    BiliAndYtTheme(mode = themeMode, dynamicColor = dynamicColor, accentOverride = accent) {
        AppContent(
            repository = repository,
            manager = manager,
            sharedUrl = sharedUrl,
            onSharedUrlConsumed = onSharedUrlConsumed,
            themeMode = themeMode,
            onThemeChange = { value ->
                themeMode = value
                scope.launch { store.setTheme(value.toThemePreference()) }
            },
            dynamicColor = dynamicColor,
            onDynamicColorChange = { value -> scope.launch { store.setDynamicColor(value) } },
            accent = accent,
            onAccentChange = { value ->
                accent = value
                scope.launch { store.setAccent(value.toAccentKey()) }
            },
            defaultQuality = defaultQuality,
            onDefaultQualityChange = { value -> scope.launch { store.setDefaultQuality(value) } },
            youtubeSettings = youtubeSettings,
            onYoutubeSettingsChange = { value ->
                scope.launch {
                    runCatching {
                        store.setYoutubeSettings(value)
                        if (
                            value.wifiOnly != youtubeSettings.wifiOnly ||
                            value.meteredNetworks != youtubeSettings.meteredNetworks
                        ) {
                            manager.refreshQueuedNetworkConstraints()
                        }
                    }.onFailure {
                        // Invalid values are blocked at the input surface; keep the last saved state.
                    }
                }
            },
            youtubeCookieSaved = youtubeCookieSaved,
            onYoutubeCookieSavedChange = { youtubeCookieSaved = it },
            biliCookieSaved = biliCookieSaved,
            onBiliCookieSavedChange = { biliCookieSaved = it },
            cookieVault = cookieVault,
            youtubeCookieProfileStore = youtubeCookieProfileStore,
            youtubeCookieProfiles = youtubeCookieProfiles,
            onYoutubeCookieProfilesChange = { profiles ->
                youtubeCookieProfiles = profiles
                youtubeCookieSaved = profiles.any { it.enabled }
            }
        )
        if (showYtDlpUpdateDialog && latestYtDlpVersion != null) {
            val version = latestYtDlpVersion!!
            val prefs = context.getSharedPreferences("ytdlp_update_check", android.content.Context.MODE_PRIVATE)
            AlertDialog(
                onDismissRequest = { if (!installingYtDlpUpdate) showYtDlpUpdateDialog = false },
                title = { Text("yt-dlp 有可用更新") },
                text = {
                    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        Text("发现 yt-dlp $version，当前已安装版本为 ${YtDlpRuntimeUpdater.currentVersion(context)}。")
                        Text("应用只会检查版本，不会静默替换。更新时会校验 wheel 与 EJS，并保留旧版用于失败回滚；安装后需重启应用生效。")
                        ytDlpUpdateMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !installingYtDlpUpdate, onClick = {
                        scope.launch {
                            installingYtDlpUpdate = true
                            ytDlpUpdateMessage = "正在下载并校验 yt-dlp 与 EJS…"
                            runCatching {
                                withContext(Dispatchers.IO) { YtDlpRuntimeUpdater.update(context) }
                            }.onSuccess { result ->
                                showYtDlpUpdateDialog = false
                                Toast.makeText(
                                    context,
                                    if (result.changed) "yt-dlp 已更新；请重启应用后生效。" else "yt-dlp 已是最新版本。",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { failure ->
                                ytDlpUpdateMessage = "更新失败：${failure.message ?: "未知错误"}"
                            }
                            installingYtDlpUpdate = false
                        }
                    }) {
                        Text(if (installingYtDlpUpdate) "正在更新…" else "更新 yt-dlp")
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(enabled = !installingYtDlpUpdate, onClick = {
                            prefs.edit().putString("skipped_version", version).apply()
                            showYtDlpUpdateDialog = false
                        }) { Text("跳过此版本") }
                        TextButton(enabled = !installingYtDlpUpdate, onClick = {
                            showYtDlpUpdateDialog = false
                        }) { Text("稍后") }
                    }
                }
            )
        }
        if (showUpdateDialog && latestRelease != null) {
            val release = latestRelease!!
            AlertDialog(
                onDismissRequest = { showUpdateDialog = false },
                title = { Text("发现应用更新") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("新版本：${release.tag} · 当前版本：${com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME}")
                        if (release.notes.isNotBlank()) Text(release.notes.take(900), style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !installingUpdate,
                        onClick = {
                            val asset = release.apkAsset
                            if (asset == null) {
                                showUpdateDialog = false
                                uriHandler.openUri(release.url)
                            } else {
                                scope.launch {
                                    installingUpdate = true
                                    var installerLaunched = false
                                    runCatching {
                                        val apk = withContext(Dispatchers.IO) {
                                            AppUpdateInstaller.downloadVerified(context, asset)
                                        }
                                        installerLaunched = AppUpdateInstaller.launchInstaller(context, apk)
                                        if (installerLaunched) {
                                            Toast.makeText(context, "APK 校验通过，已打开系统安装程序。", Toast.LENGTH_LONG).show()
                                        } else {
                                            Toast.makeText(context, "请授予安装权限后，返回此页面再次点击安装。", Toast.LENGTH_LONG).show()
                                        }
                                    }.onFailure {
                                        Toast.makeText(context, "更新失败：${it.message ?: "未知错误"}", Toast.LENGTH_LONG).show()
                                    }
                                    installingUpdate = false
                                    if (installerLaunched) showUpdateDialog = false
                                }
                            }
                        }
                    ) { Text(if (installingUpdate) "正在下载并校验…" else if (release.apkAsset != null) "下载并安装" else "查看更新") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            context.getSharedPreferences("app_update_check", android.content.Context.MODE_PRIVATE)
                                .edit().putString("skipped_version", release.tag).apply()
                            showUpdateDialog = false
                        }) { Text("跳过此版本") }
                        TextButton(onClick = { showUpdateDialog = false }) { Text("稍后") }
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppContent(
    repository: DownloadRepository,
    manager: DownloadManager,
    sharedUrl: String?,
    onSharedUrlConsumed: () -> Unit,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    accent: Color?,
    onAccentChange: (Color?) -> Unit,
    defaultQuality: String,
    onDefaultQualityChange: (String) -> Unit,
    youtubeSettings: com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings,
    onYoutubeSettingsChange: (com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings) -> Unit,
    youtubeCookieSaved: Boolean,
    onYoutubeCookieSavedChange: (Boolean) -> Unit,
    biliCookieSaved: Boolean,
    onBiliCookieSavedChange: (Boolean) -> Unit,
    cookieVault: CookieVault,
    youtubeCookieProfileStore: YoutubeCookieProfileStore,
    youtubeCookieProfiles: List<com.sxsbsxs.biliandyt.security.YoutubeCookieProfileSummary>,
    onYoutubeCookieProfilesChange: (List<com.sxsbsxs.biliandyt.security.YoutubeCookieProfileSummary>) -> Unit
) {
    val context = LocalContext.current
    var editingYoutubeCookieProfile by remember { mutableStateOf<com.sxsbsxs.biliandyt.security.YoutubeCookieProfileSummary?>(null) }
    var confirmDeleteAllYoutubeCookies by remember { mutableStateOf(false) }
    val youtubeAccountProfileService = remember { YoutubeAccountProfileService() }
    var youtubeAccountName by remember(context) { mutableStateOf<String?>(null) }
    var youtubeAccountHandle by remember(context) { mutableStateOf<String?>(null) }
    var youtubeAccountAvatar by remember(context) { mutableStateOf<String?>(null) }
    var biliAccountName by remember(context) { mutableStateOf<String?>(null) }
    var biliAccountFace by remember(context) { mutableStateOf<String?>(null) }
    LaunchedEffect(youtubeCookieProfiles, youtubeCookieProfileStore, youtubeAccountProfileService) {
        val cookieText = withContext(Dispatchers.IO) {
            runCatching { youtubeCookieProfileStore.readEnabledCookieText() }.getOrNull()
        }
        val profile = if (!cookieText.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { youtubeAccountProfileService.fetch(cookieText) }.getOrNull()
            }
        } else null
        youtubeAccountName = profile?.name
        youtubeAccountHandle = profile?.handle
        youtubeAccountAvatar = profile?.avatarUrl
    }
    val youtubeProbe = remember(context, cookieVault) { YtDlpMetadataProbe(context, cookieVault) }
    val youtubePlaylistProbe = remember(context, cookieVault) {
        YtDlpPlaylistProbe(context, cookieVault)
    }
    val biliMediaProbe = remember(context, cookieVault) { BiliMediaProbe(context, cookieVault) }
    val biliCollectionProbe = remember(cookieVault) { BiliCollectionProbe(cookieVault) }
    val biliQrLoginService = remember { BiliQrLoginService() }
    var selectedTab by remember { mutableStateOf(MainTab.HOME) }
    var subPage by remember {
        mutableStateOf(
            if (!context.getSharedPreferences("app_onboarding", android.content.Context.MODE_PRIVATE)
                    .getBoolean("completed", false)
            ) SubPage.ONBOARDING else SubPage.NONE
        )
    }
    var url by remember { mutableStateOf("") }
    var pendingInput by remember { mutableStateOf("") }
    var playbackTask by remember { mutableStateOf<DownloadTask?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var quickShareUrl by remember { mutableStateOf<String?>(null) }
    var quickShareInitialTab by remember { mutableIntStateOf(1) }
    var pendingDuplicate by remember { mutableStateOf<DuplicatePrompt?>(null) }
    var logTaskId by remember { mutableStateOf<String?>(null) }
    var recentQueries by remember(context) { mutableStateOf(readRecentQueries(context)) }
    var quickDownload by remember(context) {
        mutableStateOf(
            context.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE)
                .getBoolean("quick_download", false)
        )
    }
    LaunchedEffect(cookieVault, biliQrLoginService) {
        val savedCookie = withContext(Dispatchers.IO) {
            runCatching { cookieVault.read(CookieAccount.BILIBILI) }.getOrNull()
        }
        if (!savedCookie.isNullOrBlank()) {
            val valid = withContext(Dispatchers.IO) {
                runCatching { biliQrLoginService.verifySession(savedCookie) }.getOrNull()
            }
            if (valid == true) {
                onBiliCookieSavedChange(true)
                val profile = withContext(Dispatchers.IO) {
                    runCatching { biliQrLoginService.getAccountProfile(savedCookie) }.getOrNull()
                }
                biliAccountName = profile?.name
                biliAccountFace = profile?.faceUrl
            } else if (valid == false) {
                biliAccountName = null
                biliAccountFace = null
                withContext(Dispatchers.IO) { cookieVault.clear(CookieAccount.BILIBILI) }
                onBiliCookieSavedChange(false)
                message = "网站授权状态已失效，请重新授权。"
            }
        }
    }
    val tasks by repository.observeTasks().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val pending = tasks.count {
        it.status in setOf(
            DownloadStatus.PENDING, DownloadStatus.FETCHING_INFO, DownloadStatus.READY,
            DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED,
            DownloadStatus.MERGING
        )
    }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            message = null
        }
    }

    fun runAction(action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
            } catch (error: Exception) {
                message = error.message ?: "操作失败，请稍后重试"
            }
        }
    }

    val logCount = remember(tasks) {
        tasks.count { DownloadLogStore.hasLog(context, it.id) }
    }

    fun recordQuery(input: String) {
        val trimmed = input.trim().replace(Regex("\\s+"), " ").take(160)
        if (trimmed.isBlank()) return
        val updated = (listOf(trimmed) + recentQueries.filterNot { it == trimmed }).take(8)
        recentQueries = updated
        context.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE)
            .edit().putString("recent_queries", updated.joinToString("\n")).apply()
    }

    fun duplicateTasksFor(input: String): List<DownloadTask> {
        val links = runCatching { LinkInputParser.extractUrls(input) }.getOrDefault(emptyList())
        if (links.isEmpty()) return emptyList()
        return tasks.filter { task ->
            task.status != DownloadStatus.CANCELLED &&
                (task.normalizedUrl in links || task.sourceUrl in links)
        }
    }

    fun proceedWithDuplicateCheck(input: String, onProceed: () -> Unit) {
        val duplicates = duplicateTasksFor(input)
        if (duplicates.isEmpty()) {
            onProceed()
        } else {
            pendingDuplicate = DuplicatePrompt(
                message = "已存在 ${duplicates.size} 个相同链接的任务：\n" +
                    duplicates.take(3).joinToString("\n") { task ->
                        "· " + (task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl).take(48)
                    } + if (duplicates.size > 3) "\n…" else "",
                onContinue = onProceed
            )
        }
    }

    fun quickEnqueue(input: String, formatSelector: String? = null) {
        runAction {
            val added = manager.enqueueAll(
                input,
                if (formatSelector == null) defaultQuality else null,
                formatSelector,
                null
            )
            url = ""
            pendingInput = ""
            selectedTab = MainTab.DOWNLOADS
            message = if (formatSelector == null) {
                "已将 ${added.size} 条任务加入下载队列。"
            } else {
                "已将 ${added.size} 条音频任务加入下载队列。"
            }
        }
    }

    fun cleanupTemporaryFiles() {
        runAction {
            val removed = withContext(Dispatchers.IO) { manager.cleanupTemporaryFiles() }
            message = if (removed > 0) {
                "已清理 $removed 个临时文件；活动任务和暂停断点均已保留。"
            } else {
                "没有需要清理的临时文件。"
            }
        }
    }

    LaunchedEffect(sharedUrl) {
        if (!sharedUrl.isNullOrBlank()) {
            quickShareUrl = sharedUrl
            onSharedUrlConsumed()
        }
    }

        if (confirmDeleteAllYoutubeCookies) {
            AlertDialog(
                onDismissRequest = { confirmDeleteAllYoutubeCookies = false },
                title = { Text("清空全部 Cookie 配置？") },
                text = { Text("所有已保存的登录凭证都会从本机删除，且无法恢复。") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDeleteAllYoutubeCookies = false
                        runAction {
                            withContext(Dispatchers.IO) {
                                youtubeCookieProfileStore.deleteAll()
                                cookieVault.clear(CookieAccount.YOUTUBE)
                            }
                            onYoutubeCookieProfilesChange(emptyList())
                            onYoutubeCookieSavedChange(false)
                            message = "全部 Cookie 配置已删除。"
                        }
                    }) { Text("清空", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeleteAllYoutubeCookies = false }) { Text("取消") }
                }
            )
        }
    val cookieImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runAction {
                val cookieText = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取 Cookie 文件")
                }
                require(NetscapeCookieCodec.parse(cookieText).isNotEmpty()) {
                    "文件不是有效的 Netscape cookies.txt 格式"
                }
                withContext(Dispatchers.IO) {
                    youtubeCookieProfileStore.saveProfile(
                        name = "导入的网页登录 Cookie",
                        sourceUrl = "https://www.youtube.com/",
                        cookieText = cookieText,
                        enabled = true
                    )
                    cookieVault.clear(CookieAccount.YOUTUBE)
                    youtubeCookieProfileStore.listProfiles()
                }.also(onYoutubeCookieProfilesChange)
                onYoutubeCookieSavedChange(true)
                message = "网页登录 Cookie 已加密导入为新配置。"
            }
        }
    }

    BackHandler(enabled = subPage != SubPage.NONE) {
        when (subPage) {
            SubPage.PLAYER -> {
                playbackTask = null
                subPage = SubPage.NONE
            }
            SubPage.YOUTUBE_LOGIN -> {
                editingYoutubeCookieProfile = null
                subPage = SubPage.YOUTUBE_COOKIES
            }
            SubPage.YOUTUBE_COOKIES, SubPage.BILI_LOGIN -> subPage = SubPage.SETTINGS
            SubPage.SETTINGS_UPDATE, SubPage.SETTINGS_ACCOUNTS -> subPage = SubPage.NONE
            SubPage.LOG_DETAIL -> subPage = SubPage.LOGS
            SubPage.ONBOARDING -> {
                context.getSharedPreferences("app_onboarding", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("completed", true).apply()
                subPage = SubPage.NONE
            }
            else -> subPage = SubPage.NONE
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (subPage == SubPage.NONE) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    title = {
                        Text(
                            when (selectedTab) {
                                MainTab.HOME -> stringResource(com.sxsbsxs.biliandyt.R.string.app_name)
                                MainTab.DOWNLOADS -> "下载"
                                MainTab.QUEUE -> "下载队列"
                                MainTab.MORE -> "更多"
                            },
                            fontSize = 24.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Normal
                        )
                    },
                    actions = {
                        if (selectedTab == MainTab.DOWNLOADS) {
                            IconButton(onClick = { selectedTab = MainTab.QUEUE }) {
                                Icon(Icons.Outlined.Downloading, contentDescription = "下载队列")
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (subPage == SubPage.NONE) {
                NavigationBar(
                    modifier = Modifier.heightIn(min = 76.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    listOf(MainTab.HOME, MainTab.DOWNLOADS, MainTab.MORE).forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab || (tab == MainTab.DOWNLOADS && selectedTab == MainTab.QUEUE),
                            onClick = { selectedTab = tab },
                            icon = {
                                if (tab == MainTab.DOWNLOADS && pending > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text(pending.coerceAtMost(99).toString())
                                            }
                                        }
                                    ) {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                } else {
                                    Icon(tab.icon, contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets)) {
            fun finishOnboarding() {
                context.getSharedPreferences("app_onboarding", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("completed", true).apply()
                subPage = SubPage.NONE
            }
            when (subPage) {
                SubPage.COMMAND_TEMPLATES -> CommandTemplatesScreen(
                    settings = youtubeSettings,
                    onSettingsChange = onYoutubeSettingsChange,
                    onBack = { subPage = SubPage.NONE }
                )
                SubPage.TERMINAL -> TerminalScreen(onBack = { subPage = SubPage.NONE })
                SubPage.OBSERVE_SOURCES -> ObserveSourcesScreen(
                    onBack = { subPage = SubPage.NONE },
                    onEnqueueUrls = { urls, audioOnly ->
                        runAction {
                            var addedCount = 0
                            urls.distinct().take(20).forEach { link ->
                                runCatching {
                                    val selector = if (audioOnly && !BiliLinkParser.isBilibiliUrl(link)) "audio:bestaudio" else null
                                    addedCount += manager.enqueueAll(link, defaultQuality, selector, null).size
                                }
                            }
                            message = if (addedCount > 0) "已将 $addedCount 条新内容加入下载队列。"
                                else "没有新内容成功加入队列（链接可能需要先解析）。"
                        }
                    }
                )
                SubPage.ONBOARDING -> OnboardingScreen(
                    defaultQuality = defaultQuality,
                    onDefaultQualityChange = onDefaultQualityChange,
                    wifiOnly = youtubeSettings.wifiOnly,
                    onWifiOnlyChange = { value ->
                        onYoutubeSettingsChange(youtubeSettings.copy(wifiOnly = value))
                        scope.launch { runCatching { manager.refreshQueuedNetworkConstraints() } }
                    },
                    themeMode = themeMode,
                    onThemeChange = onThemeChange,
                    onBiliLogin = {
                        finishOnboarding()
                        subPage = SubPage.BILI_LOGIN
                    },
                    onFinish = { finishOnboarding() }
                )
                SubPage.SETTINGS, SubPage.SETTINGS_UPDATE, SubPage.SETTINGS_ACCOUNTS -> SettingsScreen(
                        onBack = { subPage = SubPage.NONE },
                        taskCount = tasks.size,
                        themeMode = themeMode,
                        onThemeChange = onThemeChange,
                        dynamicColor = dynamicColor,
                        onDynamicColorChange = onDynamicColorChange,
                        accent = accent,
                        onAccentChange = onAccentChange,
                        defaultQuality = defaultQuality,
                        onDefaultQualityChange = onDefaultQualityChange,
                        youtubeSettings = youtubeSettings,
                        onYoutubeSettingsChange = onYoutubeSettingsChange,
                        youtubeCookieSaved = youtubeCookieSaved,
                        youtubeAccountName = youtubeAccountName,
                        youtubeAccountHandle = youtubeAccountHandle,
                        youtubeAccountAvatar = youtubeAccountAvatar,
                        onYoutubeLogin = { subPage = SubPage.YOUTUBE_LOGIN },
                        onManageYoutubeCookies = { subPage = SubPage.YOUTUBE_COOKIES },
                        onYoutubeCookieImported = {
                            val refreshedProfiles = youtubeCookieProfileStore.listProfiles()
                            onYoutubeCookieProfilesChange(refreshedProfiles)
                            onYoutubeCookieSavedChange(refreshedProfiles.any { it.enabled })
                        },
                        biliCookieSaved = biliCookieSaved,
                        biliAccountName = biliAccountName,
                        biliAccountFace = biliAccountFace,
                        onBiliLogin = { subPage = SubPage.BILI_LOGIN },
                        onClearBiliCookie = {
                            runAction {
                                withContext(Dispatchers.IO) {
                                    cookieVault.clear(CookieAccount.BILIBILI)
                                }
                                onBiliCookieSavedChange(false)
                                biliAccountName = null
                                biliAccountFace = null
                                message = "扫码登录凭证已清除。"
                            }
                        },
                        onClearYoutubeCookie = {
                            runAction {
                                withContext(Dispatchers.IO) {
                                    youtubeCookieProfileStore.deleteAll()
                                    cookieVault.clear(CookieAccount.YOUTUBE)
                                }
                                onYoutubeCookieProfilesChange(emptyList())
                                CookieManager.getInstance().removeAllCookies(null)
                                CookieManager.getInstance().flush()
                                android.webkit.WebStorage.getInstance().deleteAllData()
                                onYoutubeCookieSavedChange(false)
                                message = "网页登录 Cookie 配置和本机浏览器登录状态已清除。"
                            }
                        },
                        onCleanupTemporaryFiles = { cleanupTemporaryFiles() },
                        openUpdateOnStart = subPage == SubPage.SETTINGS_UPDATE,
                        openAccountsOnStart = subPage == SubPage.SETTINGS_ACCOUNTS
                    )
                SubPage.FORMATS -> FormatSelectionScreen(
                    sourceText = pendingInput,
                    defaultQuality = defaultQuality,
                    downloadSettings = youtubeSettings,
                    onDownloadSettingsChange = onYoutubeSettingsChange,
                    onBack = { subPage = SubPage.NONE },
                    onProbeYoutube = { url -> youtubeProbe.probe(url) },
                    onProbeYoutubePlaylist = { url -> youtubePlaylistProbe.probe(url) },
                    onSearchYtDlp = { query -> youtubePlaylistProbe.search(query) },
                    onProbeYtDlpBatch = { sources, onResult ->
                        youtubeProbe.probeBatch(sources, onResult)
                    },
                    onEnqueueBatch = { sources, parsedResults ->
                        runAction {
                            val added = manager.enqueueParsedBatch(sources, parsedResults)
                            url = ""
                            pendingInput = ""
                            subPage = SubPage.NONE
                            selectedTab = MainTab.DOWNLOADS
                            message = "已将 ${added.size} 条逐项解析结果加入下载队列。"
                        }
                    },
                    onEnqueueYoutubePlaylist = { entries, quality ->
                        runAction {
                            val added = manager.enqueueYoutubePlaylist(entries, quality)
                            url = ""
                            pendingInput = ""
                            subPage = SubPage.NONE
                            selectedTab = MainTab.DOWNLOADS
                            message = "已将 ${added.size} 条解析结果加入下载队列。"
                        }
                    },
                    onProbeBilibili = { source -> biliMediaProbe.probe(source) },
                    onProbeBilibiliCollection = { source -> biliCollectionProbe.probe(source) },
                    onDownloadBilibili = { urls, quality, info ->
                        runAction {
                            val added = manager.enqueueBilibiliPages(urls, quality, info)
                            url = ""
                            pendingInput = ""
                            subPage = SubPage.NONE
                            selectedTab = MainTab.DOWNLOADS
                            message = "已将 ${added.size} 个视频分段加入下载队列。"
                        }
                    },
                    onEnqueueBilibiliCollection = { entries, quality, uploader ->
                        runAction {
                            val added = manager.enqueueBilibiliCollection(entries, quality, uploader)
                            url = ""
                            pendingInput = ""
                            subPage = SubPage.NONE
                            selectedTab = MainTab.DOWNLOADS
                            message = "已将 ${added.size} 条列表视频加入下载队列。"
                        }
                    },
                    onDownload = { quality, formatSelector, mediaMetadata ->
                        runAction {
                            val added = manager.enqueueAll(pendingInput, quality, formatSelector, mediaMetadata)
                            url = ""
                            pendingInput = ""
                            subPage = SubPage.NONE
                            selectedTab = MainTab.DOWNLOADS
                            message = if (!formatSelector.isNullOrBlank()) {
                                "已将 ${added.size} 条任务按手动选择的格式加入队列。"
                            } else {
                                "已将 ${added.size} 条任务按自动最高可用画质加入队列。"
                            }
                        }
                    }
                )

                SubPage.BILI_LOGIN -> QrLoginHubScreen(
                    onBack = { subPage = SubPage.SETTINGS },
                    service = biliQrLoginService,
                    onOpenWebLogin = { subPage = SubPage.YOUTUBE_LOGIN },
                    onCookieProfilesChange = onYoutubeCookieProfilesChange,
                    onLogin = { cookie ->
                        runAction {
                            withContext(Dispatchers.IO) {
                                cookieVault.save(CookieAccount.BILIBILI, cookie)
                            }
                            onBiliCookieSavedChange(true)
                            val profile = withContext(Dispatchers.IO) {
                                runCatching { biliQrLoginService.getAccountProfile(cookie) }.getOrNull()
                            }
                            biliAccountName = profile?.name
                            biliAccountFace = profile?.faceUrl
                            subPage = SubPage.NONE
                            message = "扫码登录成功，凭证已加密保存在本机。"
                        }
                    }
                )

                SubPage.YOUTUBE_LOGIN -> YoutubeCookieLoginScreen(
                    onBack = { editingYoutubeCookieProfile = null; subPage = SubPage.YOUTUBE_COOKIES },
                    initialProfile = editingYoutubeCookieProfile,
                    onSave = { profileName, sourceUrl, cookieText, profileId ->
                        runAction {
                            val profiles = withContext(Dispatchers.IO) {
                                youtubeCookieProfileStore.saveProfile(
                                    name = profileName,
                                    sourceUrl = sourceUrl,
                                    cookieText = cookieText,
                                    enabled = true,
                                    profileId = profileId
                                )
                                cookieVault.clear(CookieAccount.YOUTUBE)
                                youtubeCookieProfileStore.listProfiles()
                            }
                            onYoutubeCookieProfilesChange(profiles)
                            editingYoutubeCookieProfile = null
                            subPage = SubPage.YOUTUBE_COOKIES
                            message = "网页登录 Cookie 已加密保存，并可用于解析和下载。"
                        }
                    }
                )

                SubPage.YOUTUBE_COOKIES -> YoutubeCookieProfilesScreen(
                    profiles = youtubeCookieProfiles,
                    onBack = { subPage = SubPage.SETTINGS },
                    onAdd = { editingYoutubeCookieProfile = null; subPage = SubPage.YOUTUBE_LOGIN },
                    onImport = {
                        cookieImportLauncher.launch(arrayOf("text/plain", "application/octet-stream"))
                    },
                    onImportClipboard = {
                        runAction {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                            val cookieText = clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            require(NetscapeCookieCodec.parse(cookieText).isNotEmpty()) {
                                "剪贴板中没有有效的 Netscape Cookie 内容。"
                            }
                            val profiles = withContext(Dispatchers.IO) {
                                youtubeCookieProfileStore.saveProfile(
                                    name = "剪贴板导入",
                                    sourceUrl = "https://www.youtube.com/",
                                    cookieText = cookieText,
                                    enabled = true
                                )
                                cookieVault.clear(CookieAccount.YOUTUBE)
                                youtubeCookieProfileStore.listProfiles()
                            }
                            onYoutubeCookieProfilesChange(profiles)
                            message = "剪贴板 Cookie 已加密导入。"
                        }
                    },
                    onToggle = { id, enabled ->
                        runAction {
                            val profiles = withContext(Dispatchers.IO) {
                                youtubeCookieProfileStore.setEnabled(id, enabled)
                                youtubeCookieProfileStore.listProfiles()
                            }
                            onYoutubeCookieProfilesChange(profiles)
                            message = if (enabled) "Cookie 配置已启用。" else "Cookie 配置已停用。"
                        }
                    },
                    onDelete = { id ->
                        runAction {
                            val profiles = withContext(Dispatchers.IO) {
                                youtubeCookieProfileStore.deleteProfile(id)
                                val updated = youtubeCookieProfileStore.listProfiles()
                                if (updated.isEmpty()) cookieVault.clear(CookieAccount.YOUTUBE)
                                updated
                            }
                            onYoutubeCookieProfilesChange(profiles)
                            message = "Cookie 配置已删除。"
                        }
                    },
                    onCopy = { id ->
                        runAction {
                            val cookieText = withContext(Dispatchers.IO) {
                                youtubeCookieProfileStore.exportProfile(id)
                            }
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText("网页登录 cookies.txt", cookieText)
                            )
                            message = "Cookie 已复制到剪贴板。复制后请注意剪贴板隐私。"
                        }
                    },
                    onExport = { id ->
                        runAction {
                            val file = withContext(Dispatchers.IO) {
                                val cookieText = youtubeCookieProfileStore.exportProfile(id)
                                val directory = File(context.cacheDir, "shared").apply { mkdirs() }
                                val profile = youtubeCookieProfiles.firstOrNull { it.id == id }
                                val safeName = profile?.name.orEmpty()
                                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                    .take(40)
                                    .ifBlank { "youtube-cookies" }
                                File(directory, "$safeName-cookies.txt").apply { writeText(cookieText) }
                            }
                            val uri = FileProvider.getUriForFile(
                                context,
                                context.packageName + ".fileprovider",
                                file
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                clipData = android.content.ClipData.newUri(context.contentResolver, file.name, uri)
                            }
                            context.startActivity(Intent.createChooser(intent, "导出网页登录 Cookie"))
                            message = "已准备 Cookie 文件分享。请只分享给可信任的应用或设备。"
                        }
                    },
                    onEdit = { profile ->
                        editingYoutubeCookieProfile = profile
                        subPage = SubPage.YOUTUBE_LOGIN
                    },
                    onExportAllClipboard = {
                        runAction {
                            val cookieText = withContext(Dispatchers.IO) {
                                val merged = youtubeCookieProfiles.filter { it.enabled }.flatMap { profile ->
                                    NetscapeCookieCodec.parse(youtubeCookieProfileStore.exportProfile(profile.id))
                                }.distinctBy { Triple(it.domain, it.path, it.name) }
                                require(merged.isNotEmpty()) { "没有已启用的 Cookie 配置可导出。" }
                                NetscapeCookieCodec.serialize(merged)
                            }
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("cookies.txt", cookieText))
                            message = "全部 Cookie 已导出到剪贴板。请注意剪贴板隐私。"
                        }
                    },
                    onExportAllFile = {
                        runAction {
                            val file = withContext(Dispatchers.IO) {
                                val merged = youtubeCookieProfiles.filter { it.enabled }.flatMap { profile ->
                                    NetscapeCookieCodec.parse(youtubeCookieProfileStore.exportProfile(profile.id))
                                }.distinctBy { Triple(it.domain, it.path, it.name) }
                                require(merged.isNotEmpty()) { "没有已启用的 Cookie 配置可导出。" }
                                File(context.cacheDir, "shared").apply { mkdirs() }
                                File(context.cacheDir, "shared/all-cookies.txt").apply {
                                    writeText(NetscapeCookieCodec.serialize(merged))
                                }
                            }
                            val uri = FileProvider.getUriForFile(
                                context, context.packageName + ".fileprovider", file
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                clipData = android.content.ClipData.newUri(context.contentResolver, file.name, uri)
                            }
                            context.startActivity(Intent.createChooser(intent, "导出全部 Cookie"))
                            message = "已准备全部 Cookie 文件。请只分享给可信任的应用或设备。"
                        }
                    },
                    cookiesEnabled = youtubeSettings.useCookies,
                    onCookiesEnabledChange = { enabled ->
                        onYoutubeSettingsChange(youtubeSettings.copy(useCookies = enabled))
                        message = if (enabled) "已启用 Cookie 注入。" else "已停用 Cookie 注入。"
                    },
                    onDeleteAll = { confirmDeleteAllYoutubeCookies = true }
                )

                SubPage.PLAYER -> LocalPlayerScreen(
                    title = playbackTask?.title ?: "本地媒体",
                    outputPath = playbackTask?.outputPath,
                    onBack = {
                        playbackTask = null
                        subPage = SubPage.NONE
                    }
                )

                SubPage.LOGS -> LogsScreen(
                    tasks = tasks,
                    onBack = { subPage = SubPage.NONE },
                    onOpenLog = { task ->
                        logTaskId = task.id
                        subPage = SubPage.LOG_DETAIL
                    }
                )

                SubPage.LOG_DETAIL -> {
                    val task = tasks.firstOrNull { it.id == logTaskId }
                    if (task != null) {
                        LogDetailScreen(task = task, onBack = { subPage = SubPage.LOGS })
                    } else {
                        LogsScreen(
                            tasks = tasks,
                            onBack = { subPage = SubPage.NONE },
                            onOpenLog = { selected ->
                                logTaskId = selected.id
                                subPage = SubPage.LOG_DETAIL
                            }
                        )
                    }
                }

                SubPage.NONE -> when (selectedTab) {
                    MainTab.HOME -> HomeScreen(
                        url = url,
                        onUrlChange = { url = it },
                        onAdd = {
                            val input = url
                            recordQuery(input)
                            val links = runCatching { LinkInputParser.extractUrls(input) }
                                .getOrDefault(emptyList())
                            proceedWithDuplicateCheck(input) {
                                if (quickDownload && links.isNotEmpty()) {
                                    quickEnqueue(input)
                                } else {
                                    pendingInput = input
                                    subPage = SubPage.FORMATS
                                }
                            }
                        },
                        recentTasks = tasks,
                        onShowDownloads = { selectedTab = MainTab.DOWNLOADS },
                        quickDownload = quickDownload,
                        onQuickDownloadChange = { enabled ->
                            quickDownload = enabled
                            context.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE)
                                .edit().putBoolean("quick_download", enabled).apply()
                        },
                        recentQueries = recentQueries,
                        onQuickVideo = { link ->
                            url = ""
                            quickShareInitialTab = 1
                            quickShareUrl = link
                        },
                        onQuickAudio = { link ->
                            url = ""
                            quickShareInitialTab = 0
                            quickShareUrl = link
                        }
                    )

                    MainTab.DOWNLOADS -> DownloadsScreen(
                        tasks = tasks,
                        onPause = { id -> runAction { manager.pause(id) } },
                        onResume = { id -> runAction { manager.resume(id) } },
                        onRetry = { id -> runAction { manager.retry(id) } },
                        onCancel = { id -> runAction { manager.cancel(id) } },
                        onDelete = { id -> runAction { manager.delete(id, false) } },
                        onPauseAll = {
                            tasks.filter { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }
                                .forEach { task -> runAction { manager.pause(task.id) } }
                        },
                        onResumeAll = {
                            tasks.filter { it.status == DownloadStatus.PAUSED }
                                .forEach { task -> runAction { manager.resume(task.id) } }
                        },
                        onOpen = { task -> playbackTask = task; subPage = SubPage.PLAYER },
                        onShare = { task -> runAction { shareDownloadedFile(context, task.outputPath) } },
                        onDeleteFile = { id -> runAction { manager.delete(id, true) } },
                        onRemoveRecord = { id -> runAction { manager.delete(id, false) } },
                        onGoHome = { selectedTab = MainTab.HOME },
                        onOpenUpdateSettings = { subPage = SubPage.SETTINGS_UPDATE },
                        onSchedule = { id, atMillis ->
                            runAction {
                                manager.scheduleAt(id, atMillis)
                                message = "已设置为定时开始。"
                            }
                        },
                        onStartNow = { id ->
                            runAction {
                                manager.startNow(id)
                                message = "任务将立即开始。"
                            }
                        },
                        onOpenLog = { task ->
                            logTaskId = task.id
                            subPage = SubPage.LOG_DETAIL
                        },
                        onOpenExternal = { task ->
                            runAction { openDownloadedFile(context, task.outputPath) }
                        }
                    )

                    MainTab.QUEUE -> QueueScreen(
                        tasks = tasks.filter { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.CANCELLED },
                        message = null,
                        onPause = { id -> runAction { manager.pause(id) } },
                        onResume = { id -> runAction { manager.resume(id) } },
                        onRetry = { id -> runAction { manager.retry(id) } },
                        onCancel = { id -> runAction { manager.cancel(id) } },
                        onDelete = { id -> runAction { manager.delete(id, false) } },
                        onPauseAll = {
                            tasks.filter { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }
                                .forEach { task -> runAction { manager.pause(task.id) } }
                        },
                        onResumeAll = {
                            tasks.filter { it.status == DownloadStatus.PAUSED }
                                .forEach { task -> runAction { manager.resume(task.id) } }
                        }
                    )
                    MainTab.MORE -> MoreScreen(
                        versionName = com.sxsbsxs.biliandyt.BuildConfig.VERSION_NAME,
                        activeCount = pending,
                        completedCount = tasks.count { it.status == DownloadStatus.COMPLETED },
                        logCount = logCount,
                        onOpenDownloads = { selectedTab = MainTab.DOWNLOADS },
                        onOpenLogs = { subPage = SubPage.LOGS },
                        onOpenAccounts = { subPage = SubPage.SETTINGS_ACCOUNTS },
                        onOpenSettings = { subPage = SubPage.SETTINGS },
                        onOpenUpdates = { subPage = SubPage.SETTINGS_UPDATE },
                        onCleanup = { cleanupTemporaryFiles() },
                        onOpenCommandTemplates = { subPage = SubPage.COMMAND_TEMPLATES },
                        onOpenTerminal = { subPage = SubPage.TERMINAL },
                        onOpenObserveSources = { subPage = SubPage.OBSERVE_SOURCES },
                        onOpenOnboarding = { subPage = SubPage.ONBOARDING }
                    )
                }
            }
        }
    }

    quickShareUrl?.let { shared ->
        com.sxsbsxs.biliandyt.ui.screens.DownloadQuickSheet(
            input = shared,
            defaultQuality = defaultQuality,
            initialTab = quickShareInitialTab,
            onDismiss = { quickShareUrl = null },
            onProbeVideo = { link -> youtubeProbe.probe(link) },
            onProbeBilibili = { link -> biliMediaProbe.probe(link) },
            onConfirmGeneric = { input, quality, selector, metadata, delayMillis ->
                proceedWithDuplicateCheck(input) {
                    runAction {
                        val added = manager.enqueueAll(input, quality, selector, metadata)
                        val appliedSchedule = if (delayMillis != null) {
                            val at = System.currentTimeMillis() + delayMillis
                            var count = 0
                            added.forEach { task ->
                                if (runCatching { manager.scheduleAt(task.id, at) }.isSuccess) count++
                            }
                            count
                        } else 0
                        quickShareUrl = null
                        recordQuery(input)
                        url = ""
                        pendingInput = ""
                        selectedTab = MainTab.DOWNLOADS
                        message = if (appliedSchedule > 0) {
                            "已加入 $appliedSchedule 条定时下载任务。"
                        } else {
                            "已将 ${added.size} 条任务加入下载队列。"
                        }
                    }
                }
            },
            onConfirmBilibili = { link, quality, info, delayMillis ->
                proceedWithDuplicateCheck(link) {
                    runAction {
                        val added = manager.enqueueBilibiliPages(listOf(link), quality, info)
                        val appliedSchedule = if (delayMillis != null) {
                            val at = System.currentTimeMillis() + delayMillis
                            var count = 0
                            added.forEach { task ->
                                if (runCatching { manager.scheduleAt(task.id, at) }.isSuccess) count++
                            }
                            count
                        } else 0
                        quickShareUrl = null
                        recordQuery(link)
                        url = ""
                        pendingInput = ""
                        selectedTab = MainTab.DOWNLOADS
                        message = if (appliedSchedule > 0) "已设置 $appliedSchedule 个定时下载任务。" else "已将 ${added.size} 个视频任务加入下载队列。"
                    }
                }
            },
            onRunCustomCommand = { targetUrl, extraArgs ->
                quickShareUrl = null
                recordQuery(targetUrl)
                message = "自定义命令已开始在内置引擎执行…"
                runAction {
                    val response = withContext(Dispatchers.IO) {
                        val tokens = com.sxsbsxs.biliandyt.engine.ytdlp.TerminalCommandParser.tokenize(extraArgs)
                        val safeArgs = com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpArgumentPolicy.validate(tokens)
                        val directory = java.io.File(context.getExternalFilesDir(null) ?: context.filesDir, "downloads")
                            .apply { if (!isDirectory) mkdirs() }
                        val req = dev.ffmpegkit_maintained.ytdlp.YtDlpRequest(targetUrl)
                            .addOption("--newline")
                            .setOutputTemplate(java.io.File(directory, "custom-%(title).180B.%(ext)s").absolutePath)
                        com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpPluginInstaller.install(context)
                            .forEach { req.addOption("--plugin-dirs", it.absolutePath) }
                        safeArgs.forEach { req.addOption(it) }
                        dev.ffmpegkit_maintained.ytdlp.YtDlp.execute(
                            req,
                            dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback { _, _, _ -> }
                        )
                    }
                    message = if (response.isSuccess) "自定义命令执行完成。"
                    else "自定义命令失败（退出码 ${response.exitCode}）。"
                }
            },
            onOpenAdvanced = { input ->
                quickShareUrl = null
                recordQuery(input)
                pendingInput = input
                url = input
                selectedTab = MainTab.HOME
                subPage = SubPage.FORMATS
            }
        )
    }

    pendingDuplicate?.let { prompt ->
        AlertDialog(
            onDismissRequest = { pendingDuplicate = null },
            title = { Text("发现重复任务") },
            text = { Text(prompt.message) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDuplicate = null
                    prompt.onContinue()
                }) { Text("仍然继续") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        pendingDuplicate = null
                        selectedTab = MainTab.DOWNLOADS
                        subPage = SubPage.NONE
                    }) { Text("查看已有") }
                    TextButton(onClick = { pendingDuplicate = null }) { Text("取消") }
                }
            }
        )
    }
}

private fun String?.toAccentColor(): Color? = when (this) {
    "bilibili-pink" -> BilibiliPink
    "bilibili-blue" -> BilibiliBlue
    "indigo" -> AccentIndigo
    "violet" -> Color(0xFF8B5CF6)
    "teal" -> Color(0xFF0F9D8A)
    "forest" -> Color(0xFF2E7D32)
    "amber" -> Color(0xFFE68A00)
    "coral" -> Color(0xFFE05252)
    else -> null
}

private fun Color?.toAccentKey(): String? = when (this) {
    BilibiliPink -> "bilibili-pink"
    BilibiliBlue -> "bilibili-blue"
    AccentIndigo -> "indigo"
    Color(0xFF8B5CF6) -> "violet"
    Color(0xFF0F9D8A) -> "teal"
    Color(0xFF2E7D32) -> "forest"
    Color(0xFFE68A00) -> "amber"
    Color(0xFFE05252) -> "coral"
    else -> null
}

private fun ThemePreference.toAppThemeMode() = when (this) {
    ThemePreference.SYSTEM -> AppThemeMode.SYSTEM
    ThemePreference.LIGHT -> AppThemeMode.LIGHT
    ThemePreference.DARK -> AppThemeMode.DARK
    ThemePreference.OLED -> AppThemeMode.OLED
}

private fun AppThemeMode.toThemePreference() = when (this) {
    AppThemeMode.SYSTEM -> ThemePreference.SYSTEM
    AppThemeMode.LIGHT -> ThemePreference.LIGHT
    AppThemeMode.DARK -> ThemePreference.DARK
    AppThemeMode.OLED -> ThemePreference.OLED
}

private data class ResolvedMediaUri(val uri: Uri, val displayName: String, val mimeType: String)

private fun resolveDownloadedMedia(context: android.content.Context, path: String?): ResolvedMediaUri {
    val value = path?.takeIf(String::isNotBlank)
        ?: throw IllegalStateException("下载文件路径不存在。")
    val uri: Uri
    val displayName: String
    if (value.startsWith("content://", ignoreCase = true)) {
        uri = Uri.parse(value)
        displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()?.takeIf(String::isNotBlank) ?: "download"
        check(runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { true } }.getOrDefault(false) == true) {
            "无法读取公共目录中的媒体文件，请检查目录授权。"
        }
    } else {
        val file = File(value).canonicalFile
        check(file.isFile && file.canRead()) { "找不到可访问的下载文件。" }
        uri = if (value.startsWith("file://", ignoreCase = true)) {
            Uri.parse(value)
        } else {
            FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        }
        displayName = file.name
    }
    val extension = displayName.substringAfterLast('.', "").lowercase()
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        ?: if (extension in setOf("mp3", "m4a", "aac", "flac", "wav", "opus")) "audio/*" else "video/*"
    return ResolvedMediaUri(uri, displayName, mime)
}

private fun openDownloadedFile(context: android.content.Context, path: String?) {
    val media = resolveDownloadedMedia(context, path)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(media.uri, media.mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = android.content.ClipData.newUri(context.contentResolver, media.displayName, media.uri)
    }
    context.startActivity(Intent.createChooser(intent, "打开媒体文件"))
}

private fun shareDownloadedFile(context: android.content.Context, path: String?) {
    val media = resolveDownloadedMedia(context, path)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = media.mimeType
        putExtra(Intent.EXTRA_STREAM, media.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = android.content.ClipData.newUri(context.contentResolver, media.displayName, media.uri)
    }
    context.startActivity(Intent.createChooser(intent, "分享媒体文件"))
}


private data class AppRelease(
    val tag: String,
    val url: String,
    val notes: String,
    val apkAsset: AppUpdateAsset?
)

private fun fetchLatestAppRelease(): AppRelease {
    val connection = (URL("https://api.github.com/repos/sxsbsxs/video-downloader/releases/latest")
        .openConnection() as HttpURLConnection)
    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 12_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "BiliAndYtDownload-Android")
        val status = connection.responseCode
        if (status !in 200..299) error("GitHub API HTTP $status")
        val json = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        val tag = json.optString("tag_name").trim()
        val url = json.optString("html_url").trim()
        require(tag.isNotBlank() && url.startsWith("https://github.com/")) { "Release 信息无效" }
        val assets = json.optJSONArray("assets")
        val apk = (0 until (assets?.length() ?: 0))
            .mapNotNull { assets?.optJSONObject(it) }
            .filter { it.optString("name").endsWith(".apk", true) }
            .sortedBy { if (it.optString("name").contains("universal", true)) 0 else 1 }
            .firstOrNull()
        val verifiedAsset = apk?.let { item ->
            val assetName = item.optString("name")
            val assetUrl = item.optString("browser_download_url")
            var digest = item.optString("digest").removePrefix("sha256:")
            if (!digest.matches(Regex("[a-fA-F0-9]{64}"))) {
                val manifest = (0 until (assets?.length() ?: 0))
                    .mapNotNull { assets?.optJSONObject(it) }
                    .firstOrNull { it.optString("name") == "SHA256SUMS.txt" }
                if (manifest != null) {
                    val manifestUrl = manifest.optString("browser_download_url")
                    digest = fetchHttpsText(manifestUrl).lineSequence()
                        .map { it.trim() }
                        .firstOrNull { line ->
                            val fields = line.split(Regex("\\s+"), limit = 2)
                            fields.size == 2 && fields[1].trimStart('*') == assetName
                        }?.substringBefore(' ')?.trim()?.takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) }.orEmpty()
                }
            }
            if (assetUrl.startsWith("https://github.com/") &&
                digest.matches(Regex("[a-fA-F0-9]{64}"))) {
                AppUpdateAsset(assetUrl, assetName, digest.lowercase())
            } else null
        }
        return AppRelease(tag, url, json.optString("body").trim(), verifiedAsset)
    } finally {
        connection.disconnect()
    }
}

private fun fetchHttpsText(value: String): String {
    require(value.startsWith("https://github.com/")) { "校验清单地址无效。" }
    val connection = URL(value).openConnection() as HttpURLConnection
    try {
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 12_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("User-Agent", "BiliAndYtDownload-Android")
        check(connection.responseCode in 200..299) { "下载 SHA-256 清单失败：HTTP ${connection.responseCode}" }
        check(connection.url.toString().startsWith("https://")) { "校验清单发生不安全跳转。" }
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

private fun isNewerAppVersion(candidate: String, current: String): Boolean {
    fun parts(value: String) = Regex("""\d+""").findAll(value).take(4).mapNotNull { it.value.toIntOrNull() }.toList()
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
