package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.domain.media.MediaMetadata
import com.sxsbsxs.biliandyt.engine.bilibili.BiliMediaInfo
import com.sxsbsxs.biliandyt.engine.bilibili.BiliCollectionInfo
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliQualityCatalog
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpFormatChoice
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpFormatChoices
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistEntry
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistInfo
import com.sxsbsxs.biliandyt.ui.components.AppIconButton
import com.sxsbsxs.biliandyt.ui.components.PrimaryButton
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme
import java.net.URI

private val qualityOptions = listOf(
    "2160P" to "最高 2160P（4K）；源站提供且账号有权限时可用",
    "1080P" to "最高 1080P",
    "720P" to "最高 720P",
    "480P" to "最高 480P",
    "360P" to "最高 360P"
)

@Composable
fun FormatSelectionScreen(
    sourceText: String,
    defaultQuality: String,
    downloadSettings: YoutubeDownloadSettings,
    onDownloadSettingsChange: (YoutubeDownloadSettings) -> Unit,
    onBack: () -> Unit,
    onProbeYoutube: suspend (String) -> MediaMetadata,
    onProbeYoutubePlaylist: suspend (String) -> YtDlpPlaylistInfo,
    onEnqueueYoutubePlaylist: (List<YtDlpPlaylistEntry>, String) -> Unit,
    onProbeBilibili: suspend (String) -> BiliMediaInfo,
    onProbeBilibiliCollection: suspend (String) -> BiliCollectionInfo,
    onDownloadBilibili: (List<String>, String, BiliMediaInfo) -> Unit,
    onEnqueueBilibiliCollection: (List<com.sxsbsxs.biliandyt.engine.bilibili.model.BiliCollectionEntry>, String, String?) -> Unit,
    onDownload: (String, String?, MediaMetadata?) -> Unit
) {
    var selectedQuality by remember(defaultQuality) { mutableStateOf(defaultQuality) }
    val links = remember(sourceText) {
        runCatching { LinkInputParser.extractUrls(sourceText) }.getOrDefault(emptyList())
    }
    val youtubeUrl = remember(links) { links.singleOrNull()?.takeIf(::isYoutubeUrl) }
    val biliCollectionUrl = remember(links) { links.singleOrNull()?.takeIf(::isBiliCollectionUrl) }
    val biliVideoUrl = remember(links) {
        links.singleOrNull()?.takeIf { isBilibiliUrl(it) && !isBiliCollectionUrl(it) }
    }

    var youtubeScope by remember(youtubeUrl) {
        mutableStateOf(
            if (youtubeUrl != null && hasPlaylistId(youtubeUrl) && !hasVideoId(youtubeUrl)) "PLAYLIST" else "VIDEO"
        )
    }
    val playlistUrl = remember(youtubeUrl, youtubeScope) {
        youtubeUrl?.takeIf { hasPlaylistId(it) && youtubeScope == "PLAYLIST" }
    }
    val probeUrl = remember(youtubeUrl, youtubeScope) {
        youtubeUrl?.takeIf { youtubeScope == "VIDEO" }
    }

    var media by remember(probeUrl) { mutableStateOf<MediaMetadata?>(null) }
    var probeError by remember(probeUrl) { mutableStateOf<String?>(null) }
    var probingVideo by remember(probeUrl) { mutableStateOf(probeUrl != null) }
    var videoProbeAttempt by remember(probeUrl) { mutableIntStateOf(0) }
    var selectedSelector by remember(probeUrl) { mutableStateOf<String?>(null) }

    var playlist by remember(playlistUrl) { mutableStateOf<YtDlpPlaylistInfo?>(null) }
    var playlistError by remember(playlistUrl) { mutableStateOf<String?>(null) }
    var probingPlaylist by remember(playlistUrl) { mutableStateOf(playlistUrl != null) }
    var playlistProbeAttempt by remember(playlistUrl) { mutableIntStateOf(0) }
    var selectedEntryIds by remember(playlistUrl) { mutableStateOf<Set<String>>(emptySet()) }

    var biliMedia by remember(biliVideoUrl) { mutableStateOf<BiliMediaInfo?>(null) }
    var biliMediaError by remember(biliVideoUrl) { mutableStateOf<String?>(null) }
    var probingBiliMedia by remember(biliVideoUrl) { mutableStateOf(biliVideoUrl != null) }
    var biliMediaAttempt by remember(biliVideoUrl) { mutableIntStateOf(0) }
    var selectedBiliPages by remember(biliVideoUrl) { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedBiliQn by remember(biliVideoUrl) { mutableIntStateOf(-1) }

    var biliCollection by remember(biliCollectionUrl) { mutableStateOf<BiliCollectionInfo?>(null) }
    var biliCollectionError by remember(biliCollectionUrl) { mutableStateOf<String?>(null) }
    var probingBiliCollection by remember(biliCollectionUrl) { mutableStateOf(biliCollectionUrl != null) }
    var biliCollectionAttempt by remember(biliCollectionUrl) { mutableIntStateOf(0) }
    var selectedBiliCollectionAids by remember(biliCollectionUrl) { mutableStateOf<Set<Long>>(emptySet()) }

    LaunchedEffect(probeUrl, videoProbeAttempt) {
        if (probeUrl != null) {
            probingVideo = true
            probeError = null
            runCatching { onProbeYoutube(probeUrl) }
                .onSuccess { result ->
                    media = result
                    selectedSelector = YtDlpFormatChoices.from(result.formats).firstOrNull()?.selector
                }
                .onFailure { probeError = it.message ?: "YouTube 媒体解析失败" }
            probingVideo = false
        }
    }

    LaunchedEffect(playlistUrl, playlistProbeAttempt) {
        if (playlistUrl != null) {
            probingPlaylist = true
            playlistError = null
            runCatching { onProbeYoutubePlaylist(playlistUrl) }
                .onSuccess { result ->
                    playlist = result
                    selectedEntryIds = result.entries.map { it.id }.toSet()
                }
                .onFailure { playlistError = it.message ?: "YouTube 播放列表解析失败" }
            probingPlaylist = false
        }
    }

    LaunchedEffect(biliVideoUrl, biliMediaAttempt) {
        if (biliVideoUrl != null) {
            probingBiliMedia = true
            biliMediaError = null
            runCatching { onProbeBilibili(biliVideoUrl) }
                .onSuccess { result ->
                    biliMedia = result
                    selectedBiliPages = setOf(
                        result.pages.firstOrNull { it.page == result.currentPage }?.page
                            ?: result.pages.first().page
                    )
                    val preferredQn = BiliQualityCatalog.fromSelection(defaultQuality)?.qn ?: 127
                    selectedBiliQn = result.qualities.firstOrNull { it.qn == preferredQn }?.qn
                        ?: result.qualities
                            .filter { it.qn <= preferredQn }
                            .maxByOrNull { BiliQualityCatalog.fromQn(it.qn)?.minHeight ?: 0 }
                            ?.qn
                        ?: result.qualities.firstOrNull()?.qn
                        ?: -1
                }
                .onFailure { biliMediaError = it.message ?: "B站视频解析失败" }
            probingBiliMedia = false
        }
    }

    LaunchedEffect(biliCollectionUrl, biliCollectionAttempt) {
        if (biliCollectionUrl != null) {
            probingBiliCollection = true
            biliCollectionError = null
            runCatching { onProbeBilibiliCollection(biliCollectionUrl) }
                .onSuccess { result ->
                    biliCollection = result
                    selectedBiliCollectionAids = result.entries.map { it.aid }.toSet()
                }
                .onFailure { biliCollectionError = it.message ?: "B站合集解析失败" }
            probingBiliCollection = false
        }
    }

    val choices = remember(media) { media?.let { YtDlpFormatChoices.from(it.formats) }.orEmpty() }
    val selectedPlaylistEntries = remember(playlist, selectedEntryIds) {
        playlist?.entries?.filter { it.id in selectedEntryIds }.orEmpty()
    }
    val selectedBiliCollectionEntries = remember(biliCollection, selectedBiliCollectionAids) {
        biliCollection?.entries?.filter { it.aid in selectedBiliCollectionAids }.orEmpty()
    }
    val selectedBiliQuality = biliMedia?.qualities?.firstOrNull { it.qn == selectedBiliQn }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconButton("‹", "返回", onBack)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("下载设置", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        when {
                            playlistUrl != null -> "展开 YouTube 播放列表并选择视频"
                            biliCollectionUrl != null -> "展开 B站合集、系列或收藏夹"
                            biliVideoUrl != null -> "读取 B站可用画质并选择分P"
                            probeUrl != null -> "选择 YouTube 源站实际提供的格式"
                            else -> "选择本次下载的清晰度上限"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Surface(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (links.size > 1) "批量下载来源" else "下载来源", style = MaterialTheme.typography.titleMedium)
                    Text("${links.size} 条有效链接", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    links.take(4).forEachIndexed { index, link ->
                        Text("${index + 1}. $link", style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (links.size > 4) Text("另有 ${links.size - 4} 条链接",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (youtubeUrl != null && hasPlaylistId(youtubeUrl) && hasVideoId(youtubeUrl)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("下载范围", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = youtubeScope == "VIDEO", onClick = { youtubeScope = "VIDEO" }, label = { Text("仅当前视频") })
                        FilterChip(selected = youtubeScope == "PLAYLIST", onClick = { youtubeScope = "PLAYLIST" }, label = { Text("整个播放列表") })
                    }
                }
            }
        }

        if (playlistUrl != null) {
            item {
                when {
                    probingPlaylist -> ProbeLoadingCard("正在展开 YouTube 播放列表", "只读取列表标题和视频条目，不会开始下载。")
                    playlistError != null -> ProbeErrorCard("播放列表解析失败", playlistError.orEmpty()) {
                        playlist = null
                        selectedEntryIds = emptySet()
                        playlistProbeAttempt += 1
                    }
                    playlist != null -> PlaylistSummary(playlist!!)
                }
            }
            playlist?.let { data ->
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("选择视频", style = MaterialTheme.typography.titleLarge)
                            Text("已选 ${selectedPlaylistEntries.size} / ${data.entries.size} 条",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { selectedEntryIds = data.entries.map { it.id }.toSet() }) { Text("全选") }
                        TextButton(onClick = { selectedEntryIds = emptySet() }) { Text("清空") }
                    }
                }
                data.entries.forEach { entry ->
                    item(key = entry.id) {
                        PlaylistEntryRow(entry, entry.id in selectedEntryIds) { checked ->
                            selectedEntryIds = if (checked) selectedEntryIds + entry.id else selectedEntryIds - entry.id
                        }
                    }
                }
                if (data.totalEntries > data.entries.size) {
                    item { Text("列表共有 ${data.totalEntries} 条，此次最多展示前 ${data.entries.size} 条。请分批处理剩余条目。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            item { QualityCeilingSection(selectedQuality, { selectedQuality = it }, "列表视频质量上限") }
        } else if (biliCollectionUrl != null) {
            item {
                when {
                    probingBiliCollection -> ProbeLoadingCard("正在展开 B站列表", "读取合集/系列/收藏夹条目，不会开始下载。")
                    biliCollectionError != null -> ProbeErrorCard("B站合集解析失败", biliCollectionError.orEmpty()) {
                        biliCollection = null
                        selectedBiliCollectionAids = emptySet()
                        biliCollectionAttempt += 1
                    }
                    biliCollection != null -> BiliCollectionSummary(biliCollection!!)
                }
            }
            biliCollection?.let { data ->
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("选择视频", style = MaterialTheme.typography.titleLarge)
                            Text("已选 ${selectedBiliCollectionEntries.size} / ${data.entries.size} 条",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { selectedBiliCollectionAids = data.entries.map { it.aid }.toSet() }) { Text("全选") }
                        TextButton(onClick = { selectedBiliCollectionAids = emptySet() }) { Text("清空") }
                    }
                }
                data.entries.forEach { entry ->
                    item(key = entry.aid) {
                        BiliCollectionEntryRow(entry, entry.aid in selectedBiliCollectionAids) { checked ->
                            selectedBiliCollectionAids = if (checked) selectedBiliCollectionAids + entry.aid
                                else selectedBiliCollectionAids - entry.aid
                        }
                    }
                }
                if (data.totalEntries > data.entries.size) {
                    item { Text("列表总数 ${data.totalEntries} 条，当前展开 ${data.entries.size} 条；可分批加入已展开的视频。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            item { QualityCeilingSection(selectedQuality, { selectedQuality = it }, "B站列表画质上限") }
        } else if (biliVideoUrl != null) {
            item {
                when {
                    probingBiliMedia -> ProbeLoadingCard("正在读取 B站视频信息", "正在请求视频分P和播放接口，获取本账号实际可用画质。")
                    biliMediaError != null -> ProbeErrorCard("B站视频解析失败", biliMediaError.orEmpty()) {
                        biliMedia = null
                        selectedBiliPages = emptySet()
                        biliMediaAttempt += 1
                    }
                    biliMedia != null -> BiliMediaSummary(biliMedia!!)
                }
            }
            biliMedia?.let { data ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("源站实际可用画质", style = MaterialTheme.typography.titleLarge)
                        Text("画质来自本次 B站 playurl 响应；需要登录/大会员的档位会明确标记。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(data.qualities, key = { it.qn }) { quality ->
                                FilterChip(
                                    selected = selectedBiliQn == quality.qn,
                                    onClick = { selectedBiliQn = quality.qn },
                                    label = {
                                        Text(
                                            quality.label + if (quality.needLogin) " · 需登录" else "",
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                        Text(
                            selectedBiliQuality?.let { "已选 ${it.label} · qn=${it.qn}" } ?: "没有可选画质",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("本次 Bilibili 下载附加项", style = MaterialTheme.typography.titleMedium)
                            SettingsOptionRow("下载封面", "保存原视频封面图片。", downloadSettings.biliDownloadCover) {
                                onDownloadSettingsChange(downloadSettings.copy(biliDownloadCover = it))
                            }
                            SettingsOptionRow("下载弹幕", "保存原始 XML 弹幕文件。", downloadSettings.biliDownloadDanmaku) {
                                onDownloadSettingsChange(downloadSettings.copy(biliDownloadDanmaku = it))
                            }
                            SettingsOptionRow("下载字幕", "保存源站提供的字幕文件。", downloadSettings.biliDownloadSubtitles) {
                                onDownloadSettingsChange(downloadSettings.copy(biliDownloadSubtitles = it))
                            }
                            Text("编码偏好", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("avc" to "H.264", "hevc" to "H.265", "av1" to "AV1", "any" to "自动").forEach { (key, label) ->
                                    FilterChip(selected = downloadSettings.preferredVideoCodec == key,
                                        onClick = { onDownloadSettingsChange(downloadSettings.copy(preferredVideoCodec = key)) },
                                        label = { Text(label) })
                                }
                            }
                        }
                    }
                }
                if (data.pages.size > 1) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("视频分P", style = MaterialTheme.typography.titleLarge)
                                Text("已选 ${selectedBiliPages.size} / ${data.pages.size} 段",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { selectedBiliPages = data.pages.map { it.page }.toSet() }) { Text("全选") }
                            TextButton(onClick = { selectedBiliPages = emptySet() }) { Text("清空") }
                        }
                    }
                    data.pages.forEach { page ->
                        item(key = "bili-page-${page.page}") {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = page.page in selectedBiliPages, onCheckedChange = { checked ->
                                    selectedBiliPages = if (checked) selectedBiliPages + page.page else selectedBiliPages - page.page
                                })
                                Column(Modifier.weight(1f)) {
                                    Text("P${page.page} · ${page.part}", style = MaterialTheme.typography.titleSmall)
                                    Text(durationLabel(page.durationSeconds), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        } else if (probeUrl != null) {
            item {
                when {
                    probingVideo -> ProbeLoadingCard("正在读取 YouTube 媒体信息", "正在由 yt-dlp 查询标题、清晰度、编码与音轨格式；不会开始下载。")
                    probeError != null -> ProbeErrorCard("视频解析失败", probeError.orEmpty()) {
                        media = null
                        selectedSelector = null
                        videoProbeAttempt += 1
                    }
                    media != null -> YoutubeMediaSummary(media!!)
                }
            }
            if (media != null) {
                item {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("本次 YouTube 下载选项", style = MaterialTheme.typography.titleMedium)
                            SettingsOptionRow("仅下载音频", "使用当前默认音频格式和码率。", downloadSettings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY) {
                                onDownloadSettingsChange(downloadSettings.copy(downloadMode = if (it) YoutubeDownloadSettings.AUDIO_ONLY else YoutubeDownloadSettings.VIDEO))
                            }
                            SettingsOptionRow("保存手动字幕", "保存视频源站提供的字幕。", downloadSettings.writeSubtitles) {
                                onDownloadSettingsChange(downloadSettings.copy(writeSubtitles = it))
                            }
                            SettingsOptionRow("保存自动字幕", "同时请求自动生成字幕。", downloadSettings.writeAutoSubtitles) {
                                onDownloadSettingsChange(downloadSettings.copy(writeAutoSubtitles = it))
                            }
                            if (downloadSettings.downloadMode == YoutubeDownloadSettings.VIDEO) {
                                Text("合并容器", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    YoutubeDownloadSettings.containers.forEach { container ->
                                        FilterChip(selected = downloadSettings.container == container,
                                            onClick = { onDownloadSettingsChange(downloadSettings.copy(container = container)) },
                                            label = { Text(container.uppercase()) })
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("源站可用格式", style = MaterialTheme.typography.titleLarge)
                        Text("每一项都来自本次 yt-dlp 解析结果。分离的视频流会与可用音轨组合；不显示源站未提供的档位。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        choices.forEach { choice ->
                            YoutubeFormatRow(choice, selectedSelector == choice.selector) { selectedSelector = choice.selector }
                        }
                        if (choices.isEmpty()) Text("当前账号或视频没有返回可选择的媒体格式。",
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            item { QualityCeilingSection(selectedQuality, { selectedQuality = it }) }
            item {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("批量输入", style = MaterialTheme.typography.titleSmall)
                        Text("混合链接会分别识别站点并建立独立任务；单个 YouTube 视频和 B站视频会先读取源站实际可用格式。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            when {
                playlistUrl != null -> PrimaryButton(
                    "加入 ${selectedPlaylistEntries.size} 条任务 · $selectedQuality",
                    { onEnqueueYoutubePlaylist(selectedPlaylistEntries, selectedQuality) },
                    Modifier.fillMaxWidth(),
                    enabled = !probingPlaylist && selectedPlaylistEntries.isNotEmpty()
                )
                biliCollectionUrl != null -> PrimaryButton(
                    "加入 ${selectedBiliCollectionEntries.size} 条 B站任务 · $selectedQuality",
                    {
                        onEnqueueBilibiliCollection(
                            selectedBiliCollectionEntries,
                            selectedQuality,
                            biliCollection?.uploader
                        )
                    },
                    Modifier.fillMaxWidth(),
                    enabled = !probingBiliCollection && selectedBiliCollectionEntries.isNotEmpty()
                )
                biliVideoUrl != null -> PrimaryButton(
                    "加入 ${selectedBiliPages.size} 个分P · ${selectedBiliQuality?.label ?: "选择画质"}",
                    {
                        val urls = biliMedia?.let { info ->
                            selectedBiliPages.sorted().map { buildBiliPageUrl(info.webpageUrl, it) }
                        }.orEmpty()
                        onDownloadBilibili(urls, selectedBiliQn.toString(), requireNotNull(biliMedia))
                    },
                    Modifier.fillMaxWidth(),
                    enabled = !probingBiliMedia && selectedBiliPages.isNotEmpty() && selectedBiliQn > 0
                )
                else -> PrimaryButton(
                    if (probeUrl != null) "加入下载队列"
                    else if (links.size > 1) "加入 ${links.size} 条任务 · $selectedQuality"
                    else "开始下载 · $selectedQuality",
                    {
                        onDownload(selectedQuality, if (probeUrl != null) selectedSelector else null, media)
                    },
                    Modifier.fillMaxWidth(),
                    enabled = links.isNotEmpty() && !probingVideo && (probeUrl == null || selectedSelector != null)
                )
            }
        }
    }
}

@Composable
private fun SettingsOptionRow(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun BiliMediaSummary(info: BiliMediaInfo) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(info.title, style = MaterialTheme.typography.titleMedium)
            info.uploader?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text("${info.bvid} · ${info.pages.size} 个分P · AID ${info.aid}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BiliCollectionSummary(info: BiliCollectionInfo) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(info.title, style = MaterialTheme.typography.titleMedium)
            info.uploader?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text("${info.totalEntries} 条视频 · 已展开 ${info.entries.size} 条",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BiliCollectionEntryRow(
    entry: com.sxsbsxs.biliandyt.engine.bilibili.model.BiliCollectionEntry,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(onClick = { onCheckedChange(!checked) }, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = checked, onCheckedChange = onCheckedChange)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${entry.bvid ?: "av${entry.aid}"} · ${durationLabel(entry.durationSeconds)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun isBilibiliUrl(value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    val host = uri.host.orEmpty().lowercase()
    return host == "bilibili.com" || host.endsWith(".bilibili.com") ||
        host == "b23.tv" || host.endsWith(".b23.tv") ||
        host == "bili2233.cn" || host.endsWith(".bili2233.cn") ||
        host == "bili2233.ch" || host.endsWith(".bili2233.ch")
}

private fun isBiliCollectionUrl(value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    val path = uri.path.orEmpty().lowercase()
    val query = uri.rawQuery.orEmpty()
    return path.contains("/lists/") || path.contains("collectiondetail") ||
        path.contains("seriesdetail") || path.contains("/medialist/detail/") ||
        query.contains("season_id=") || query.contains("series_id=") ||
        query.contains("media_id=") || query.contains("fid=")
}

private fun buildBiliPageUrl(base: String, page: Int): String {
    val uri = URI(base)
    val query = uri.rawQuery.orEmpty().split("&").filter { it.isNotBlank() && it.substringBefore("=") != "p" }
        .toMutableList()
    query.add("p=$page")
    return buildString {
        append(uri.scheme).append("://").append(uri.rawAuthority).append(uri.rawPath.orEmpty())
        append("?").append(query.joinToString("&"))
        uri.rawFragment?.let { append("#").append(it) }
    }
}

@Composable
private fun ProbeLoadingCard(title: String, detail: String) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ProbeErrorCard(title: String, message: String, onRetry: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onRetry) { Text("重新解析") }
        }
    }
}

@Composable
private fun PlaylistSummary(playlist: YtDlpPlaylistInfo) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(playlist.title, style = MaterialTheme.typography.titleMedium)
            playlist.uploader?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                "${playlist.entries.size} 个可识别视频 · 列表共 ${playlist.totalEntries} 条",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlaylistEntryRow(
    entry: YtDlpPlaylistEntry,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = checked, onCheckedChange = onCheckedChange)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val duration = entry.durationSeconds?.let(::durationLabel) ?: "时长未知"
                val detail = listOfNotNull(entry.uploader, duration).joinToString(" · ")
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun QualityCeilingSection(
    selected: String,
    onSelected: (String) -> Unit,
    title: String = "视频清晰度上限"
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(
            "每条视频按源站实际提供的档位选择，不会把其他视频的格式 ID 套用过来。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(qualityOptions, key = { it.first }) { (label, _) ->
                FilterChip(
                    selected = selected == label,
                    onClick = { onSelected(label) },
                    label = { Text(label) }
                )
            }
        }
        Text(
            qualityOptions.firstOrNull { it.first == selected }?.second.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun YoutubeMediaSummary(media: MediaMetadata) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(media.title, style = MaterialTheme.typography.titleMedium)
            media.uploader?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val duration = media.durationSeconds?.let(::durationLabel) ?: "时长未知"
            Text(
                "$duration · ${media.formats.size} 个源站格式 · ${media.subtitles.size} 种字幕语言",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun YoutubeFormatRow(
    choice: YtDlpFormatChoice,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected, onClick)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(choice.displayName, style = MaterialTheme.typography.titleSmall)
                Text(choice.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun isYoutubeUrl(value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    val host = uri.host.orEmpty().lowercase()
    val scheme = uri.scheme?.lowercase()
    return (scheme == "http" || scheme == "https") &&
        (host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com"))
}

private fun hasPlaylistId(value: String): Boolean =
    runCatching {
        URI(value).rawQuery.orEmpty().split("&").any { part ->
            part.substringBefore("=") == "list" && part.substringAfter("=", "").isNotBlank()
        }
    }.getOrDefault(false)

private fun hasVideoId(value: String): Boolean =
    runCatching {
        val uri = URI(value)
        val host = uri.host.orEmpty().lowercase()
        if (host == "youtu.be") {
            uri.path.orEmpty().substringAfterLast('/').matches(Regex("[A-Za-z0-9_-]{6,64}"))
        } else {
            uri.rawQuery.orEmpty().split("&").any { part ->
                part.substringBefore("=") == "v" &&
                    part.substringAfter("=", "").matches(Regex("[A-Za-z0-9_-]{6,64}"))
            }
        }
    }.getOrDefault(false)

private fun durationLabel(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remaining = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, remaining)
    else "%d:%02d".format(minutes, remaining)
}

@Preview(showBackground = true)
@Composable
private fun FormatSelectionPreview() {
    BiliAndYtTheme {
        FormatSelectionScreen(
            sourceText = "https://www.bilibili.com/video/BV1xx411c7mD",
            defaultQuality = "1080P",
            downloadSettings = YoutubeDownloadSettings(),
            onDownloadSettingsChange = {},
            onBack = {},
            onProbeYoutube = { error("Preview does not probe network") },
            onProbeYoutubePlaylist = { error("Preview does not probe network") },
            onEnqueueYoutubePlaylist = { _, _ -> },
            onProbeBilibili = { error("Preview does not probe network") },
            onProbeBilibiliCollection = { error("Preview does not probe network") },
            onDownloadBilibili = { _, _, _ -> },
            onEnqueueBilibiliCollection = { _, _, _ -> },
            onDownload = { _, _, _ -> }
        )
    }
}
