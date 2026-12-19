package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
import com.sxsbsxs.biliandyt.ui.theme.*

private enum class SettingsPage(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    DOWNLOAD("下载偏好", "默认画质与下载行为", Icons.Outlined.Download),
    YOUTUBE("YouTube 下载器", "音视频、字幕与网络", Icons.Outlined.VideoLibrary),
    APPEARANCE("外观", "主题与强调色", Icons.Outlined.Palette),
    ACCOUNTS("账号与隐私", "站点登录与本机凭证", Icons.Outlined.AccountCircle),
    ADVANCED("高级", "诊断与引擎能力", Icons.Outlined.Tune),
    ABOUT("关于", "版本与项目信息", Icons.Outlined.Info)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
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
    onClearYoutubeCookie: () -> Unit,
    biliCookieSaved: Boolean,
    onBiliLogin: () -> Unit,
    onClearBiliCookie: () -> Unit,
    onImportYoutubeCookies: () -> Unit
) {
    var page by remember { mutableStateOf<SettingsPage?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (page != null) {
                TextButton(onClick = { page = null }) { Text("‹ 返回") }
                Spacer(Modifier.width(8.dp))
            }
            Column {
                Text(page?.title ?: "设置", style = MaterialTheme.typography.headlineMedium)
                if (page == null) {
                    Text(
                        "分别管理下载器、账号和外观",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (page == null) {
                SettingsPage.entries.forEach { entry ->
                    Surface(
                        Modifier.fillMaxWidth().clickable { page = entry },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                Modifier.size(44.dp),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        entry.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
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
            } else {
                when (page) {
                    SettingsPage.DOWNLOAD -> {
                        SettingsGroup("默认清晰度") {
                            Text(
                                "作为新下载任务的初始画质；下载前仍可单独选择。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf("2160P", "1080P", "720P", "480P", "360P").forEach { quality ->
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        onDefaultQualityChange(quality)
                                    }.padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = defaultQuality == quality,
                                        onClick = { onDefaultQualityChange(quality) }
                                    )
                                    Text(quality, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                        SettingsGroup("并发连接") {
                            Text(
                                "B站媒体流使用 HTTP Range 分段下载；YouTube 使用 HLS / DASH 并发分片。普通 HTTP 直链能否拆分取决于源站支持情况。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(8, 16, 32, 64, 128, 256).forEach { count ->
                                    FilterChip(
                                        selected = youtubeSettings.maxConcurrentConnections == count,
                                        onClick = {
                                            onYoutubeSettingsChange(
                                                youtubeSettings.copy(maxConcurrentConnections = count)
                                            )
                                        },
                                        label = { Text(count.toString()) }
                                    )
                                }
                            }
                            Text(
                                "上限 256。实际并发数会受视频大小、CDN 的 Range 支持和服务器限流影响。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SettingsPage.YOUTUBE -> {
                        SettingsGroup("任务调度") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("同时运行的 YouTube 任务", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "仅限制 yt-dlp 下载任务；正在执行的任务不会因调低上限而中断。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    youtubeSettings.maxConcurrentDownloads.toString(),
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Slider(
                                value = youtubeSettings.maxConcurrentDownloads.toFloat(),
                                onValueChange = {
                                    onYoutubeSettingsChange(
                                        youtubeSettings.copy(maxConcurrentDownloads = it.toInt().coerceIn(1, 8))
                                    )
                                },
                                valueRange = 1f..8f,
                                steps = 6
                            )
                            SettingsSwitchRow(
                                title = "仅在非计费网络下载",
                                detail = "YouTube 新建和重新排队的任务将要求不计费网络（通常为 Wi-Fi）。",
                                checked = youtubeSettings.wifiOnly,
                                onCheckedChange = {
                                    onYoutubeSettingsChange(youtubeSettings.copy(wifiOnly = it))
                                }
                            )
                        }

                        SettingsGroup("默认媒体类型") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = youtubeSettings.downloadMode == YoutubeDownloadSettings.VIDEO,
                                    onClick = {
                                        onYoutubeSettingsChange(
                                            youtubeSettings.copy(downloadMode = YoutubeDownloadSettings.VIDEO)
                                        )
                                    },
                                    label = { Text("视频 + 音频") }
                                )
                                FilterChip(
                                    selected = youtubeSettings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY,
                                    onClick = {
                                        onYoutubeSettingsChange(
                                            youtubeSettings.copy(downloadMode = YoutubeDownloadSettings.AUDIO_ONLY)
                                        )
                                    },
                                    label = { Text("仅音频") }
                                )
                            }
                            if (youtubeSettings.downloadMode == YoutubeDownloadSettings.VIDEO) {
                                Text("合并容器", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    YoutubeDownloadSettings.containers.forEach { container ->
                                        FilterChip(
                                            selected = youtubeSettings.container == container,
                                            onClick = {
                                                onYoutubeSettingsChange(
                                                    youtubeSettings.copy(container = container)
                                                )
                                            },
                                            label = { Text(container.uppercase()) }
                                        )
                                    }
                                }
                            } else {
                                Text("音频格式", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    YoutubeDownloadSettings.audioFormats.forEach { format ->
                                        FilterChip(
                                            selected = youtubeSettings.audioFormat == format,
                                            onClick = {
                                                onYoutubeSettingsChange(
                                                    youtubeSettings.copy(audioFormat = format)
                                                )
                                            },
                                            label = { Text(format.uppercase()) }
                                        )
                                    }
                                }
                                Text("音频码率", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    YoutubeDownloadSettings.audioQualities.forEach { quality ->
                                        FilterChip(
                                            selected = youtubeSettings.audioQuality == quality,
                                            onClick = {
                                                onYoutubeSettingsChange(
                                                    youtubeSettings.copy(audioQuality = quality)
                                                )
                                            },
                                            label = { Text("${quality}k") }
                                        )
                                    }
                                }
                                Text(
                                    "仅音频模式会调用 yt-dlp 的音频提取和 FFmpeg 后处理。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        SettingsGroup("字幕") {
                            SettingsSwitchRow(
                                title = "下载全部可用的手动字幕",
                                detail = "按 yt-dlp 的 all 选项下载视频提供的手动字幕文件；自动字幕和指定单一语言筛选尚未接入。",
                                checked = youtubeSettings.writeSubtitles,
                                onCheckedChange = {
                                    onYoutubeSettingsChange(
                                        youtubeSettings.copy(
                                            writeSubtitles = it,
                                            subtitleLanguages = "all"
                                        )
                                    )
                                }
                            )
                        }

                        var proxyDraft by remember(youtubeSettings.proxy) {
                            mutableStateOf(youtubeSettings.proxy)
                        }
                        var proxyError by remember { mutableStateOf<String?>(null) }
                        SettingsGroup("网络代理") {
                            OutlinedTextField(
                                value = proxyDraft,
                                onValueChange = {
                                    proxyDraft = it
                                    proxyError = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("代理地址") },
                                placeholder = { Text("http://127.0.0.1:7890") },
                                supportingText = {
                                    Text("支持 http、https、socks5、socks5h；留空表示直连。")
                                },
                                singleLine = true
                            )
                            if (proxyError != null) {
                                Text(
                                    proxyError.orEmpty(),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Button(
                                onClick = {
                                    runCatching {
                                        YoutubeSettingsValidation.normalizeProxy(proxyDraft)
                                    }.onSuccess { normalized ->
                                        onYoutubeSettingsChange(youtubeSettings.copy(proxy = normalized))
                                        proxyDraft = normalized
                                        proxyError = null
                                    }.onFailure {
                                        proxyError = it.message ?: "代理地址无效"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("保存代理设置")
                            }
                            Text(
                                if (youtubeSettings.proxy.isBlank()) "当前：未启用代理"
                                else "当前代理：${youtubeSettings.proxy}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        SettingsGroup("文件名") {
                            SettingsSwitchRow(
                                title = "限制文件名字符",
                                detail = "启用 yt-dlp 的安全文件名规则，减少特殊字符造成的兼容问题。",
                                checked = youtubeSettings.restrictFilenames,
                                onCheckedChange = {
                                    onYoutubeSettingsChange(
                                        youtubeSettings.copy(restrictFilenames = it)
                                    )
                                }
                            )
                        }

                    }

                    SettingsPage.APPEARANCE -> {
                        SettingsGroup("主题模式") {
                            listOf(
                                AppThemeMode.SYSTEM to "跟随系统",
                                AppThemeMode.LIGHT to "浅色",
                                AppThemeMode.DARK to "深色",
                                AppThemeMode.OLED to "纯黑 OLED"
                            ).forEach { (mode, label) ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { onThemeChange(mode) }
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = themeMode == mode,
                                        onClick = { onThemeChange(mode) }
                                    )
                                    Text(label)
                                }
                            }
                        }
                        SettingsGroup("动态取色") {
                            SettingsSwitchRow(
                                title = "跟随系统壁纸颜色",
                                detail = "Android 12 及以上设备可用。",
                                checked = dynamicColor,
                                onCheckedChange = onDynamicColorChange
                            )
                        }
                        SettingsGroup("强调色") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(null, BrandCyan, AccentTeal, AccentIndigo).forEachIndexed { index, color ->
                                    FilterChip(
                                        selected = accent == color,
                                        onClick = { onAccentChange(color) },
                                        label = { Text(listOf("默认", "青蓝", "青绿", "靛蓝")[index]) }
                                    )
                                }
                            }
                        }
                    }

                    SettingsPage.ACCOUNTS -> {
                        SettingsGroup("Bilibili") {
                            InfoRow("登录状态", if (biliCookieSaved) "已保存本机登录凭证" else "未登录")
                            InfoRow("凭证存储", "使用本机 Android Keystore AES-GCM 加密")
                            Text(
                                "登录只提供账号本身有权访问的内容和画质；不会绕过大会员、付费或区域权限。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onBiliLogin, modifier = Modifier.fillMaxWidth()) {
                                Text(if (biliCookieSaved) "重新扫码登录 Bilibili" else "扫码登录 Bilibili")
                            }
                            if (biliCookieSaved) {
                                TextButton(onClick = onClearBiliCookie, modifier = Modifier.fillMaxWidth()) {
                                    Text("清除 Bilibili 登录凭证")
                                }
                            }
                        }
                        SettingsGroup("YouTube") {
                            InfoRow(
                                "登录状态",
                                if (youtubeCookieSaved) "已保存本机 Cookie" else "未登录"
                            )
                            Text(
                                "登录仅通过应用内 YouTube WebView；Cookie 加密保存在本机，不会写入日志。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onYoutubeLogin, modifier = Modifier.fillMaxWidth()) {
                                Text(if (youtubeCookieSaved) "重新登录 YouTube" else "应用内登录 YouTube")
                            }
                            OutlinedButton(
                                onClick = onImportYoutubeCookies,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("导入 Netscape cookies.txt")
                            }
                            if (youtubeCookieSaved) {
                                TextButton(
                                    onClick = onClearYoutubeCookie,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("清除 YouTube 登录凭证")
                                }
                            }
                        }
                    }

                    SettingsPage.ADVANCED -> {
                        SettingsGroup("诊断") {
                            InfoRow("任务记录", "${taskCount} 条本地记录")
                            InfoRow("日志", "敏感字段脱敏后记录")
                            InfoRow("命令执行", "不开放任意命令执行入口")
                        }
                    }

                    SettingsPage.ABOUT -> {
                        SettingsGroup("应用信息") {
                            InfoRow("项目", "Bili & YT Download")
                            InfoRow("架构", "Bilibili 原生 Kotlin + 其他站点 yt-dlp")
                            InfoRow("开源许可", "GPL-3.0")
                        }
                        SettingsGroup("使用边界") {
                            Text(
                                "仅下载你有权访问和保存的内容。不提供 DRM 绕过、付费内容绕过或平台安全机制规避。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    null -> Unit
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Surface(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
