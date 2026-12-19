package com.sxsbsxs.biliandyt.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
import com.sxsbsxs.biliandyt.ui.theme.*

private enum class SettingsPage(val title: String, val subtitle: String, val icon: ImageVector) {
    ACCOUNTS("账号与登录", "管理 Bilibili 和 YouTube 登录状态", Icons.Outlined.AccountCircle),
    DOWNLOAD("下载偏好", "清晰度、并发连接与默认行为", Icons.Outlined.Download),
    YOUTUBE("YouTube 下载器", "格式、字幕与网络设置", Icons.Outlined.VideoLibrary),
    APPEARANCE("外观", "主题与强调色", Icons.Outlined.Palette),
    ADVANCED("高级", "本地数据与诊断", Icons.Outlined.Tune),
    ABOUT("关于", "版本与开源信息", Icons.Outlined.Info)
}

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
    BackHandler(enabled = page != null) { page = null }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (page != null) {
                TextButton(onClick = { page = null }) { Text("返回") }
                Spacer(Modifier.width(8.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(page?.title ?: "设置", style = MaterialTheme.typography.headlineMedium)
                if (page == null) {
                    Text("下载、账号和应用偏好", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (page == null) {
                SettingsSectionTitle("账号")
                SettingsEntry(
                    SettingsPage.ACCOUNTS,
                    "${if (biliCookieSaved) "Bilibili 已登录" else "Bilibili 未登录"} · ${if (youtubeCookieSaved) "YouTube 已登录" else "YouTube 未登录"}"
                ) { page = SettingsPage.ACCOUNTS }

                SettingsSectionTitle("下载与媒体")
                listOf(SettingsPage.DOWNLOAD, SettingsPage.YOUTUBE).forEach { entry ->
                    SettingsEntry(entry, entry.subtitle) { page = entry }
                }

                SettingsSectionTitle("应用")
                listOf(SettingsPage.APPEARANCE, SettingsPage.ADVANCED, SettingsPage.ABOUT).forEach { entry ->
                    SettingsEntry(entry, entry.subtitle) { page = entry }
                }
                Spacer(Modifier.height(20.dp))
            } else {
                when (page) {
                    SettingsPage.ACCOUNTS -> {
                        SettingsGroup("Bilibili") {
                            AccountStatusRow("登录状态", if (biliCookieSaved) "已保存" else "未登录", biliCookieSaved)
                            Text("使用手机客户端扫描二维码登录。登录凭证经过 Android Keystore 加密后保存在本机。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = onBiliLogin, modifier = Modifier.fillMaxWidth()) {
                                Text(if (biliCookieSaved) "重新扫码登录" else "扫码登录")
                            }
                            if (biliCookieSaved) {
                                TextButton(onClick = onClearBiliCookie, modifier = Modifier.fillMaxWidth()) {
                                    Text("退出登录并清除凭证")
                                }
                            }
                        }
                        SettingsGroup("YouTube") {
                            AccountStatusRow("登录状态", if (youtubeCookieSaved) "已保存" else "未登录", youtubeCookieSaved)
                            Text("在应用内打开 YouTube 登录页面，登录状态加密保存在本机。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = onYoutubeLogin, modifier = Modifier.fillMaxWidth()) {
                                Text(if (youtubeCookieSaved) "重新登录" else "应用内登录")
                            }
                            OutlinedButton(onClick = onImportYoutubeCookies, modifier = Modifier.fillMaxWidth()) {
                                Text("导入 cookies.txt")
                            }
                            if (youtubeCookieSaved) {
                                TextButton(onClick = onClearYoutubeCookie, modifier = Modifier.fillMaxWidth()) {
                                    Text("退出登录并清除凭证")
                                }
                            }
                        }
                    }
                    SettingsPage.DOWNLOAD -> {
                        SettingsGroup("默认清晰度") {
                            Text("作为新任务的默认上限，解析后仍可单独选择源站提供的画质。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            listOf("2160P", "1080P", "720P", "480P", "360P").forEach { quality ->
                                Row(Modifier.fillMaxWidth().clickable { onDefaultQualityChange(quality) }
                                    .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(defaultQuality == quality, { onDefaultQualityChange(quality) })
                                    Text(quality, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        SettingsGroup("并发连接") {
                            Text("默认 64，可按网络和源站支持情况调整。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRowCompat {
                                listOf(8, 16, 32, 64, 128, 256).forEach { count ->
                                    FilterChip(
                                        selected = youtubeSettings.maxConcurrentConnections == count,
                                        onClick = {
                                            onYoutubeSettingsChange(youtubeSettings.copy(maxConcurrentConnections = count))
                                        },
                                        label = { Text(count.toString()) }
                                    )
                                }
                            }
                        }
                        SettingsGroup("通用下载行为") {
                            SettingsSwitchRow("仅在 Wi-Fi 下载", "沿用旧版 BiliDl 默认行为；限制新任务在非 Wi-Fi 网络启动。", youtubeSettings.wifiOnly) {
                                onYoutubeSettingsChange(youtubeSettings.copy(wifiOnly = it))
                            }
                            SettingsSwitchRow("下载完成通知", "任务成功完成后发送系统通知。", youtubeSettings.notifyOnCompletion) {
                                onYoutubeSettingsChange(youtubeSettings.copy(notifyOnCompletion = it))
                            }
                        }
                        SettingsGroup("Bilibili 下载行为") {
                            Text("以下选项保存为默认值；只有引擎已实现的选项才会参与下载，不会把未支持的功能伪装成已生效。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SettingsSwitchRow("自动刷新过期播放地址", "播放地址失效时重新请求源站信息。", youtubeSettings.autoRefreshExpiredUrls) {
                                onYoutubeSettingsChange(youtubeSettings.copy(autoRefreshExpiredUrls = it))
                            }
                            SettingsSwitchRow("默认下载封面", "为新任务保存视频封面。", youtubeSettings.biliDownloadCover) {
                                onYoutubeSettingsChange(youtubeSettings.copy(biliDownloadCover = it))
                            }
                            SettingsSwitchRow("默认下载弹幕", "下载 Bilibili XML 弹幕文件。", youtubeSettings.biliDownloadDanmaku) {
                                onYoutubeSettingsChange(youtubeSettings.copy(biliDownloadDanmaku = it))
                            }
                            SettingsSwitchRow("默认下载字幕", "下载视频信息中提供的字幕文件。", youtubeSettings.biliDownloadSubtitles) {
                                onYoutubeSettingsChange(youtubeSettings.copy(biliDownloadSubtitles = it))
                            }
                            Text("优先视频编码", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                listOf("avc" to "AVC / H.264", "hevc" to "HEVC / H.265", "av1" to "AV1", "any" to "不限制").forEach { (key, label) ->
                                    FilterChip(selected = youtubeSettings.preferredVideoCodec == key,
                                        onClick = { onYoutubeSettingsChange(youtubeSettings.copy(preferredVideoCodec = key)) },
                                        label = { Text(label) })
                                }
                            }
                            Text("重试次数：${youtubeSettings.biliRetryCount}", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.biliRetryCount.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(biliRetryCount = it.toInt())) },
                                valueRange = 0f..20f, steps = 19)
                        }
                        SettingsGroup("Bilibili 文件名模板") {
                            var videoTemplate by remember(youtubeSettings.biliVideoNameTemplate) { mutableStateOf(youtubeSettings.biliVideoNameTemplate) }
                            var audioTemplate by remember(youtubeSettings.biliAudioNameTemplate) { mutableStateOf(youtubeSettings.biliAudioNameTemplate) }
                            var mixedTemplate by remember(youtubeSettings.biliMixedNameTemplate) { mutableStateOf(youtubeSettings.biliMixedNameTemplate) }
                            OutlinedTextField(videoTemplate, { videoTemplate = it }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("视频模板") }, supportingText = { Text("可用占位符：{视频标题}、{分P标题}") })
                            OutlinedTextField(audioTemplate, { audioTemplate = it }, modifier = Modifier.fillMaxWidth(), label = { Text("音频模板") })
                            OutlinedTextField(mixedTemplate, { mixedTemplate = it }, modifier = Modifier.fillMaxWidth(), label = { Text("音视频模板") })
                            Button(onClick = { onYoutubeSettingsChange(youtubeSettings.copy(
                                biliVideoNameTemplate = videoTemplate, biliAudioNameTemplate = audioTemplate, biliMixedNameTemplate = mixedTemplate
                            )) }, modifier = Modifier.fillMaxWidth()) { Text("保存文件名模板") }
                            Text("容器扩展名", style = MaterialTheme.typography.titleSmall)
                            Text("由 Bilibili 本次返回的真实媒体容器决定（MP4 / FLV / TS 等）。不提供只改扩展名的伪转换，避免文件后缀与实际封装不一致。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SettingsPage.YOUTUBE -> {
                        var concurrentDraft by remember(youtubeSettings.maxConcurrentDownloads) {
                            mutableFloatStateOf(youtubeSettings.maxConcurrentDownloads.toFloat())
                        }
                        SettingsGroup("任务调度") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("同时运行的任务", style = MaterialTheme.typography.bodyMedium)
                                    Text("仅影响 YouTube 下载任务。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(concurrentDraft.toInt().toString(), style = MaterialTheme.typography.titleLarge)
                            }
                            Slider(
                                value = concurrentDraft,
                                onValueChange = { concurrentDraft = it },
                                onValueChangeFinished = {
                                    val value = concurrentDraft.toInt().coerceIn(1, 8)
                                    if (value != youtubeSettings.maxConcurrentDownloads) {
                                        onYoutubeSettingsChange(youtubeSettings.copy(maxConcurrentDownloads = value))
                                    }
                                },
                                valueRange = 1f..8f,
                                steps = 6
                            )
                            SettingsSwitchRow("仅在 Wi-Fi 下载", "新建或重新排队的 YouTube 任务需要非计费网络。",
                                youtubeSettings.wifiOnly) {
                                onYoutubeSettingsChange(youtubeSettings.copy(wifiOnly = it))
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
                            if (youtubeSettings.downloadMode == YoutubeDownloadSettings.VIDEO) {
                                Text("合并容器", style = MaterialTheme.typography.titleSmall)
                                FlowRowCompat {
                                    YoutubeDownloadSettings.containers.forEach { value ->
                                        FilterChip(
                                            selected = youtubeSettings.container == value,
                                            onClick = { onYoutubeSettingsChange(youtubeSettings.copy(container = value)) },
                                            label = { Text(value.uppercase()) }
                                        )
                                    }
                                }
                            } else {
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
                        SettingsGroup("字幕") {
                            SettingsSwitchRow("保存可用字幕", "保存视频源站提供的手动字幕文件。",
                                youtubeSettings.writeSubtitles) {
                                onYoutubeSettingsChange(youtubeSettings.copy(writeSubtitles = it, subtitleLanguages = "all"))
                            }
                        }
                        var proxyDraft by remember(youtubeSettings.proxy) { mutableStateOf(youtubeSettings.proxy) }
                        var proxyError by remember { mutableStateOf<String?>(null) }
                        SettingsGroup("网络代理") {
                            OutlinedTextField(
                                value = proxyDraft,
                                onValueChange = { proxyDraft = it; proxyError = null },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("代理地址") },
                                placeholder = { Text("http://127.0.0.1:7890") },
                                supportingText = { Text("支持 HTTP、HTTPS、SOCKS5；留空表示直连。") },
                                singleLine = true
                            )
                            if (proxyError != null) Text(proxyError.orEmpty(), color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = {
                                    runCatching { YoutubeSettingsValidation.normalizeProxy(proxyDraft) }
                                        .onSuccess {
                                            onYoutubeSettingsChange(youtubeSettings.copy(proxy = it))
                                            proxyDraft = it
                                            proxyError = null
                                        }
                                        .onFailure { proxyError = it.message ?: "代理地址无效" }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("保存代理") }
                            Text(if (youtubeSettings.proxy.isBlank()) "代理未启用" else "当前代理：${youtubeSettings.proxy}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        SettingsGroup("文件名") {
                            SettingsSwitchRow("限制文件名字符", "使用兼容性更好的文件名。",
                                youtubeSettings.restrictFilenames) {
                                onYoutubeSettingsChange(youtubeSettings.copy(restrictFilenames = it))
                            }
                        }
                        SettingsGroup("传输与重试") {
                            Text("分片并发：${youtubeSettings.maxConcurrentConnections}", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.maxConcurrentConnections.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(maxConcurrentConnections = it.toInt().coerceIn(1,256))) },
                                valueRange = 1f..256f)
                            Text("下载重试：${youtubeSettings.retries} 次", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.retries.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(retries = it.toInt())) },
                                valueRange = 0f..100f, steps = 99)
                            Text("分片重试：${youtubeSettings.fragmentRetries} 次", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.fragmentRetries.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(fragmentRetries = it.toInt())) },
                                valueRange = 0f..100f, steps = 99)
                            Text("Socket 超时：${youtubeSettings.socketTimeoutSeconds} 秒", style = MaterialTheme.typography.bodyMedium)
                            Slider(value = youtubeSettings.socketTimeoutSeconds.toFloat(),
                                onValueChange = { onYoutubeSettingsChange(youtubeSettings.copy(socketTimeoutSeconds = it.toInt())) },
                                valueRange = 5f..300f, steps = 58)
                            SettingsSwitchRow("强制 IPv4", "禁用 IPv6 地址解析尝试。", youtubeSettings.forceIpv4) {
                                onYoutubeSettingsChange(youtubeSettings.copy(forceIpv4 = it))
                            }
                            SettingsSwitchRow("忽略 TLS 证书校验", "降低连接安全性；仅在证书环境异常时启用。", youtubeSettings.noCheckCertificates) {
                                onYoutubeSettingsChange(youtubeSettings.copy(noCheckCertificates = it))
                            }
                            var rate by remember(youtubeSettings.rateLimit) { mutableStateOf(youtubeSettings.rateLimit) }
                            var buffer by remember(youtubeSettings.bufferSize) { mutableStateOf(youtubeSettings.bufferSize) }
                            OutlinedTextField(rate, { rate = it }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("速度上限") }, placeholder = { Text("例如 2M，留空不限速") }, singleLine = true)
                            OutlinedTextField(buffer, { buffer = it }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("缓冲区大小") }, placeholder = { Text("例如 16M，留空使用默认值") }, singleLine = true)
                            Button(onClick = { runCatching {
                                YoutubeSettingsValidation.normalizeRate(rate)
                                YoutubeSettingsValidation.normalizeBuffer(buffer)
                            }.onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(rateLimit = rate.trim(), bufferSize = buffer.trim())) }
                             .onFailure { /* Invalid values are not persisted. */ } }, modifier = Modifier.fillMaxWidth()) { Text("保存传输参数") }
                        }
                        SettingsGroup("媒体处理") {
                            SettingsSwitchRow("嵌入媒体元数据", "将标题、上传者等信息写入媒体文件。", youtubeSettings.embedMetadata) {
                                onYoutubeSettingsChange(youtubeSettings.copy(embedMetadata = it))
                            }
                            SettingsSwitchRow("保存视频描述", "额外保存描述文本文件。", youtubeSettings.writeDescription) {
                                onYoutubeSettingsChange(youtubeSettings.copy(writeDescription = it))
                            }
                            SettingsSwitchRow("保存 info.json", "保留 yt-dlp 元数据 JSON。", youtubeSettings.writeInfoJson) {
                                onYoutubeSettingsChange(youtubeSettings.copy(writeInfoJson = it))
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
                            SettingsSwitchRow("保留源文件修改时间", "尝试将输出文件时间设置为源站媒体时间。", youtubeSettings.mtime) {
                                onYoutubeSettingsChange(youtubeSettings.copy(mtime = it))
                            }
                            SettingsSwitchRow("下载自动生成字幕", "除手动字幕外，也请求自动字幕。", youtubeSettings.writeAutoSubtitles) {
                                onYoutubeSettingsChange(youtubeSettings.copy(writeAutoSubtitles = it))
                            }
                            var subtitleLang by remember(youtubeSettings.subtitleAutoLanguages) { mutableStateOf(youtubeSettings.subtitleAutoLanguages) }
                            OutlinedTextField(subtitleLang, { subtitleLang = it }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("字幕语言") }, supportingText = { Text("all 或逗号分隔代码，例如 zh-Hans,en") })
                            Button(onClick = { runCatching { YoutubeSettingsValidation.normalizeSubtitleLanguages(subtitleLang) }
                                .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(subtitleAutoLanguages = it)) } },
                                modifier = Modifier.fillMaxWidth()) { Text("保存字幕语言") }
                        }
                        SettingsGroup("YouTube 高级解析") {
                            Text("播放器客户端", style = MaterialTheme.typography.titleSmall)
                            FlowRowCompat {
                                YoutubeDownloadSettings.playerClients.forEach { client ->
                                    FilterChip(selected = youtubeSettings.playerClient == client,
                                        onClick = { onYoutubeSettingsChange(youtubeSettings.copy(playerClient = client)) },
                                        label = { Text(client) })
                                }
                            }
                            SettingsSwitchRow("SponsorBlock 章节处理", "请求 yt-dlp SponsorBlock 集成；不保证每个视频均有标记。",
                                youtubeSettings.sponsorBlock) {
                                onYoutubeSettingsChange(youtubeSettings.copy(sponsorBlock = it))
                            }
                            var categories by remember(youtubeSettings.sponsorBlockCategories) { mutableStateOf(youtubeSettings.sponsorBlockCategories) }
                            OutlinedTextField(categories, { categories = it }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("SponsorBlock 类别") }, supportingText = { Text("逗号分隔：sponsor,selfpromo,interaction,intro,outro 等") })
                            Button(onClick = { onYoutubeSettingsChange(youtubeSettings.copy(sponsorBlockCategories = categories)) },
                                modifier = Modifier.fillMaxWidth()) { Text("保存 SponsorBlock 类别") }
                            var extractorArgs by remember(youtubeSettings.extractorArgs) { mutableStateOf(youtubeSettings.extractorArgs) }
                            OutlinedTextField(extractorArgs, { extractorArgs = it }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("Extractor 参数") }, supportingText = { Text("仅接受受限参数文本；不允许执行命令或加载插件。") })
                            Button(onClick = { runCatching { YoutubeSettingsValidation.normalizeExtractorArgs(extractorArgs) }
                                .onSuccess { onYoutubeSettingsChange(youtubeSettings.copy(extractorArgs = it)) } },
                                modifier = Modifier.fillMaxWidth()) { Text("保存 Extractor 参数") }
                            var sort by remember(youtubeSettings.formatSort) { mutableStateOf(youtubeSettings.formatSort) }
                            OutlinedTextField(sort, { sort = it }, modifier = Modifier.fillMaxWidth(),
                                label = { Text("格式排序表达式") }, supportingText = { Text("yt-dlp format sort 语法，例如 +res,+fps") })
                            Button(onClick = { onYoutubeSettingsChange(youtubeSettings.copy(formatSort = sort)) },
                                modifier = Modifier.fillMaxWidth()) { Text("保存格式排序") }
                            SettingsSwitchRow("下载归档", "启用后记录已下载视频，避免重复抓取。", youtubeSettings.downloadArchive) {
                                onYoutubeSettingsChange(youtubeSettings.copy(downloadArchive = it))
                            }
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
                                Row(Modifier.fillMaxWidth().clickable { onThemeChange(mode) }
                                    .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(themeMode == mode, { onThemeChange(mode) })
                                    Text(label)
                                }
                            }
                        }
                        SettingsGroup("动态取色") {
                            SettingsSwitchRow("跟随系统壁纸颜色", "Android 12 及以上设备可用。",
                                dynamicColor, onDynamicColorChange)
                        }
                        SettingsGroup("强调色") {
                            FlowRowCompat {
                                listOf(
                                    "默认" to null,
                                    "B站粉" to BilibiliPink,
                                    "B站蓝" to BilibiliBlue,
                                    "靛蓝" to AccentIndigo
                                ).forEach { (label, color) ->
                                    FilterChip(selected = accent == color, onClick = { onAccentChange(color) },
                                        label = { Text(label) })
                                }
                            }
                        }
                    }
                    SettingsPage.ADVANCED -> {
                        SettingsGroup("本机数据") {
                            InfoRow("下载记录", "${taskCount} 条")
                            InfoRow("账号凭证", "使用 Android Keystore 加密")
                            InfoRow("日志", "不会主动记录 Cookie 或密码")
                        }
                    }
                    SettingsPage.ABOUT -> {
                        SettingsGroup("应用信息") {
                            InfoRow("项目", "Bili & YT Download")
                            InfoRow("下载引擎", "Bilibili 原生引擎 + yt-dlp")
                            InfoRow("开源许可", "GPL-3.0")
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
    }
}

@Composable
private fun SettingsEntry(page: SettingsPage, summary: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(page.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(page.title, style = MaterialTheme.typography.titleMedium)
                Text(summary, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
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
