package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCut
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
import com.sxsbsxs.biliandyt.domain.media.MediaKind
import com.sxsbsxs.biliandyt.domain.media.MediaMetadata
import com.sxsbsxs.biliandyt.engine.bilibili.BiliMediaInfo
import com.sxsbsxs.biliandyt.engine.bilibili.BiliCollectionInfo
import com.sxsbsxs.biliandyt.engine.bilibili.model.BiliQualityCatalog
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpFormatChoice
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpFormatChoices
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistEntry
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistInfo
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpBatchProbeResult
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpBatchSelection
import com.sxsbsxs.biliandyt.ui.components.PrimaryButton
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme
import java.net.URI

@Composable
fun FormatSelectionScreen(
    sourceText: String,
    defaultQuality: String,
    downloadSettings: YoutubeDownloadSettings,
    onDownloadSettingsChange: (YoutubeDownloadSettings) -> Unit,
    onBack: () -> Unit,
    onProbeYoutube: suspend (String) -> MediaMetadata,
    onProbeYoutubePlaylist: suspend (String) -> YtDlpPlaylistInfo,
    onSearchYtDlp: suspend (String) -> YtDlpPlaylistInfo,
    onProbeYtDlpBatch: suspend (
        List<String>,
        suspend (YtDlpBatchProbeResult) -> Unit
    ) -> List<YtDlpBatchProbeResult>,
    onEnqueueBatch: (List<String>, List<YtDlpBatchProbeResult>) -> Unit,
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
    val searchQuery = remember(sourceText, links) {
        sourceText.trim().takeIf { query ->
            links.isEmpty() &&
                query.length in 2..160 &&
                !query.startsWith("http://", ignoreCase = true) &&
                !query.startsWith("https://", ignoreCase = true) &&
                query.none { it.isISOControl() }
        }
    }
    val ytDlpUrl = remember(links) {
        links.singleOrNull()?.takeUnless { isBilibiliUrl(it) || isBiliCollectionUrl(it) }
    }
    val youtubeUrl = remember(ytDlpUrl) { ytDlpUrl?.takeIf(::isYoutubeUrl) }
    val genericYtDlpUrl = remember(ytDlpUrl) { ytDlpUrl?.takeIf { !isYoutubeUrl(it) } }
    val biliCollectionUrl = remember(links) { links.singleOrNull()?.takeIf(::isBiliCollectionUrl) }
    val biliVideoUrl = remember(links) {
        links.singleOrNull()?.takeIf { isBilibiliUrl(it) && !isBiliCollectionUrl(it) }
    }
    val batchYtDlpUrls = remember(links) { links.filterNot(::isBilibiliUrl) }
    val batchBilibiliVideoUrls = remember(links) {
        links.filter { isBilibiliUrl(it) && !isBiliCollectionUrl(it) }
    }
    val batchBilibiliCollectionUrls = remember(links) { links.filter(::isBiliCollectionUrl) }
    val batchQueueableSourceCount = remember(batchYtDlpUrls, batchBilibiliVideoUrls) {
        batchYtDlpUrls.size + batchBilibiliVideoUrls.size
    }

    var youtubeScope by remember(youtubeUrl) {
        mutableStateOf(
            if (youtubeUrl != null && hasPlaylistId(youtubeUrl) && !hasVideoId(youtubeUrl)) "PLAYLIST" else "VIDEO"
        )
    }
    val playlistUrl = remember(youtubeUrl, genericYtDlpUrl, youtubeScope) {
        youtubeUrl?.takeIf { hasPlaylistId(it) && youtubeScope == "PLAYLIST" }
            ?: genericYtDlpUrl
    }
    val probeUrl = remember(youtubeUrl, youtubeScope) {
        youtubeUrl?.takeIf { youtubeScope == "VIDEO" }
    }
    var genericVideoUrl by remember(genericYtDlpUrl) { mutableStateOf<String?>(null) }

    var media by remember(probeUrl, genericYtDlpUrl) { mutableStateOf<MediaMetadata?>(null) }
    var probeError by remember(probeUrl, genericYtDlpUrl) { mutableStateOf<String?>(null) }
    var probingVideo by remember(probeUrl, genericYtDlpUrl) { mutableStateOf(probeUrl != null) }
    var videoProbeAttempt by remember(probeUrl) { mutableIntStateOf(0) }
    var selectedSelector by remember(probeUrl, genericYtDlpUrl) { mutableStateOf<String?>(null) }
    var selectedHeight by remember(probeUrl, genericYtDlpUrl) { mutableStateOf<Int?>(null) }
    var formatSort by remember(probeUrl, genericYtDlpUrl) { mutableStateOf("quality") }
    var formatSortExpanded by remember(probeUrl, genericYtDlpUrl) { mutableStateOf(false) }

    var playlist by remember(playlistUrl, searchQuery) { mutableStateOf<YtDlpPlaylistInfo?>(null) }
    var playlistError by remember(playlistUrl, searchQuery) { mutableStateOf<String?>(null) }
    var probingPlaylist by remember(playlistUrl, searchQuery) {
        mutableStateOf(playlistUrl != null || searchQuery != null)
    }
    var playlistProbeAttempt by remember(playlistUrl, searchQuery) { mutableIntStateOf(0) }
    var selectedEntryIds by remember(playlistUrl, searchQuery) { mutableStateOf<Set<String>>(emptySet()) }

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

    var batchResults by remember(links) { mutableStateOf<List<YtDlpBatchProbeResult>>(emptyList()) }
    var batchError by remember(links) { mutableStateOf<String?>(null) }
    var probingBatch by remember(links) { mutableStateOf(links.size > 1) }
    var batchProbeAttempt by remember(links) { mutableIntStateOf(0) }
    var selectedBatchUrls by remember(links) { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(probeUrl, videoProbeAttempt) {
        if (probeUrl != null) {
            probingVideo = true
            probeError = null
            runCatching { onProbeYoutube(probeUrl) }
                .onSuccess { result ->
                    media = result
                    selectedSelector = null
                }
                .onFailure { probeError = it.message ?: "媒体解析失败" }
            probingVideo = false
        }
    }

    LaunchedEffect(playlistUrl, searchQuery, playlistProbeAttempt) {
        if (playlistUrl != null || searchQuery != null) {
            probingPlaylist = true
            playlistError = null
            runCatching {
                if (searchQuery != null) onSearchYtDlp(searchQuery)
                else onProbeYoutubePlaylist(requireNotNull(playlistUrl))
            }
                .onSuccess { result ->
                    playlist = result
                    selectedEntryIds = result.entries.map { it.id }.toSet()
                }
                .onFailure { failure ->
                    if (searchQuery == null &&
                        playlistUrl != null &&
                        genericYtDlpUrl != null &&
                        failure is com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpNotPlaylistException
                    ) {
                        genericVideoUrl = playlistUrl
                        probingPlaylist = false
                        probingVideo = true
                        probeError = null
                        runCatching { onProbeYoutube(playlistUrl) }
                            .onSuccess { result ->
                                media = result
                                selectedSelector = null
                            }
                            .onFailure { probeError = it.message ?: "媒体解析失败" }
                        probingVideo = false
                    } else {
                        playlistError = failure.message
                            ?: if (searchQuery != null) "媒体搜索失败" else "播放列表解析失败"
                    }
                }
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
                .onFailure { biliMediaError = it.message ?: "媒体解析失败" }
            probingBiliMedia = false
        }
    }

    LaunchedEffect(links, batchProbeAttempt) {
        if (links.size > 1) {
            probingBatch = true
            batchError = null
            batchResults = emptyList()
            selectedBatchUrls = batchBilibiliVideoUrls.toSet()
            runCatching {
                onProbeYtDlpBatch(batchYtDlpUrls) { result ->
                    batchResults = batchResults.filterNot { it.sourceUrl == result.sourceUrl } + result
                    if (result.media != null && result.error.isNullOrBlank()) {
                        selectedBatchUrls = selectedBatchUrls + result.sourceUrl
                    }
                }
            }
                .onSuccess { results ->
                    batchResults = results
                }
                .onFailure { failure ->
                    batchError = failure.message ?: "批量解析失败"
                }
            probingBatch = false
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
                .onFailure { biliCollectionError = it.message ?: "列表解析失败" }
            probingBiliCollection = false
        }
    }

    val choices = remember(media) { media?.let { YtDlpFormatChoices.from(it.formats) }.orEmpty() }
    val visibleChoices = remember(choices, downloadSettings.downloadMode) {
        choices.filter { choice ->
            if (downloadSettings.downloadMode == YoutubeDownloadSettings.AUDIO_ONLY) {
                choice.kind == com.sxsbsxs.biliandyt.domain.media.MediaKind.AUDIO_ONLY
            } else {
                choice.kind != com.sxsbsxs.biliandyt.domain.media.MediaKind.AUDIO_ONLY
            }
        }
    }
    val resolutionOptions = remember(visibleChoices) {
        visibleChoices.mapNotNull { it.primaryFormat.height }.distinct().sortedDescending()
    }
    val filteredChoices = remember(visibleChoices, selectedHeight, formatSort) {
        val filtered = if (selectedHeight == null) visibleChoices
        else visibleChoices.filter { it.primaryFormat.height == selectedHeight }
        when (formatSort) {
            "size" -> filtered.sortedByDescending { it.primaryFormat.fileSize ?: -1L }
            "container" -> filtered.sortedBy { it.primaryFormat.extension.lowercase() }
            "codec" -> filtered.sortedBy {
                (it.primaryFormat.videoCodec.orEmpty() + " " + it.primaryFormat.audioCodec.orEmpty()).lowercase()
            }
            "id" -> filtered.sortedBy { it.primaryFormat.id }
            else -> filtered
        }
    }
    val formatSortLabel = when (formatSort) {
        "size" -> "文件大小"
        "container" -> "容器"
        "codec" -> "编码"
        "id" -> "格式 ID"
        else -> "画质优先"
    }
    LaunchedEffect(downloadSettings.downloadMode) {
        // A format selected for video must never silently survive an audio-only
        // mode switch (or vice versa).
        selectedSelector = null
        selectedHeight = null
    }
    val selectedPlaylistEntries = remember(playlist, selectedEntryIds) {
        playlist?.entries?.filter { it.id in selectedEntryIds }.orEmpty()
    }
    val selectedBiliCollectionEntries = remember(biliCollection, selectedBiliCollectionAids) {
        biliCollection?.entries?.filter { it.aid in selectedBiliCollectionAids }.orEmpty()
    }
    val selectedBiliQuality = biliMedia?.qualities?.firstOrNull { it.qn == selectedBiliQn }

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "返回")
                    }
                    Spacer(Modifier.width(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("下载选项", style = MaterialTheme.typography.titleLarge)
                        Text(
                            when {
                                searchQuery != null -> "搜索媒体并选择结果"
                                links.size > 1 -> "检查多个来源并批量加入"
                                biliCollectionUrl != null -> "选择列表中的媒体"
                                else -> "确认媒体信息与输出格式"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    when {
                        playlist != null -> PrimaryButton(
                            "加入 " + selectedPlaylistEntries.size + " 条任务",
                            { onEnqueueYoutubePlaylist(selectedPlaylistEntries, selectedQuality) },
                            Modifier.fillMaxWidth(),
                            enabled = !probingPlaylist && selectedPlaylistEntries.isNotEmpty()
                        )
                        links.size > 1 -> PrimaryButton(
                            "加入 " + selectedBatchUrls.size + " 条任务",
                            {
                                onEnqueueBatch(
                                    selectedBatchUrls.toList(),
                                    YtDlpBatchSelection.successfulFor(selectedBatchUrls, batchResults)
                                )
                            },
                            Modifier.fillMaxWidth(),
                            enabled = !probingBatch && selectedBatchUrls.isNotEmpty()
                        )
                        biliCollectionUrl != null -> PrimaryButton(
                            "加入 " + selectedBiliCollectionEntries.size + " 条下载任务",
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
                            "加入 " + selectedBiliPages.size + " 个分P" +
                                (selectedBiliQuality?.let { " · " + it.label } ?: " · 自动画质"),
                            {
                                val urls = biliMedia?.let { info ->
                                    selectedBiliPages.sorted().map { buildBiliPageUrl(info.webpageUrl, it) }
                                }.orEmpty()
                                onDownloadBilibili(urls, selectedBiliQn.toString(), requireNotNull(biliMedia))
                            },
                            Modifier.fillMaxWidth(),
                            enabled = !probingBiliMedia && selectedBiliPages.isNotEmpty() && selectedBiliQn > 0
                        )
                        (playlistUrl != null || searchQuery != null) && (probingPlaylist || playlistError != null) -> PrimaryButton(
                            when {
                                probingPlaylist && searchQuery != null -> "正在搜索…"
                                probingPlaylist -> "正在解析播放列表…"
                                searchQuery != null -> "搜索失败"
                                else -> "播放列表解析失败"
                            },
                            {},
                            Modifier.fillMaxWidth(),
                            enabled = false
                        )
                        else -> PrimaryButton(
                            if (probeUrl != null || genericVideoUrl != null) {
                                val formatLabel = if (selectedSelector == null) {
                                    "自动最佳画质"
                                } else {
                                    visibleChoices.firstOrNull { it.selector == selectedSelector }?.displayName ?: "手动格式"
                                }
                                "加入下载队列 · " + formatLabel
                            } else if (links.size > 1) {
                                "加入 " + links.size + " 条任务"
                            } else {
                                "请先输入链接或搜索关键词"
                            },
                            { onDownload(defaultQuality, selectedSelector, media) },
                            Modifier.fillMaxWidth(),
                            enabled = links.isNotEmpty() && !probingVideo &&
                                (media != null || (links.size > 1 && probeUrl == null))
                        )
                    }
                }
            }
        }
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            Surface(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (searchQuery != null) {
                        Text("媒体搜索", style = MaterialTheme.typography.titleMedium)
                        Text(searchQuery, style = MaterialTheme.typography.bodyLarge)
                        Text("按关键词检索最多 25 个结果，可勾选后加入下载队列。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(if (links.size > 1) "批量来源" else "媒体来源", style = MaterialTheme.typography.titleMedium)
                        Text(links.size.toString() + " 条有效链接", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        links.take(4).forEachIndexed { index, link ->
                            Text("${index + 1}. $link", style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (links.size > 4) Text("另有 ${links.size - 4} 条链接",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (links.size > 1) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("逐条解析结果", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "已选 ${selectedBatchUrls.size} / ${batchQueueableSourceCount} 条可批量处理来源 · 自动最高画质",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            selectedBatchUrls = batchBilibiliVideoUrls.toSet() +
                                YtDlpBatchSelection.successfulFor(
                                    batchResults.map { it.sourceUrl },
                                    batchResults
                                ).map { it.sourceUrl }
                        },
                        enabled = !probingBatch
                    ) { Text("全选成功项") }
                    TextButton(
                        onClick = { selectedBatchUrls = emptySet() },
                        enabled = selectedBatchUrls.isNotEmpty()
                    ) { Text("清空") }
                }
            }
            if (probingBatch) {
                item {
                    ProbeLoadingCard(
                        "正在逐条读取媒体信息",
                        "已完成 ${batchResults.size} / ${batchYtDlpUrls.size} 个第三方来源；单条失败不会中断其他链接。"
                    )
                }
            }
            batchError?.let { message ->
                item {
                    ProbeErrorCard("批量解析失败", message) { batchProbeAttempt += 1 }
                }
            }
            batchBilibiliVideoUrls.forEach { source ->
                item(key = "batch-bili-$source") {
                    BatchNativeLinkRow(
                        sourceUrl = source,
                        selected = source in selectedBatchUrls,
                        onCheckedChange = { checked ->
                            selectedBatchUrls = if (checked) selectedBatchUrls + source else selectedBatchUrls - source
                        }
                    )
                }
            }
            batchBilibiliCollectionUrls.forEach { source ->
                item(key = "batch-bili-collection-$source") {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("媒体合集/列表", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "该类型需要单独打开原生合集解析，暂不混入批量视频队列。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(source, style = MaterialTheme.typography.labelSmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            batchResults.forEach { result ->
                item(key = "batch-ytdlp-${result.sourceUrl}") {
                    BatchYtDlpResultRow(
                        result = result,
                        selected = result.sourceUrl in selectedBatchUrls,
                        onCheckedChange = { checked ->
                            selectedBatchUrls = if (checked) selectedBatchUrls + result.sourceUrl
                                else selectedBatchUrls - result.sourceUrl
                        }
                    )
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

        if ((playlistUrl != null || searchQuery != null) &&
            (playlist != null || probingPlaylist || playlistError != null)
        ) {
            item {
                when {
                    probingPlaylist -> ProbeLoadingCard(
                        if (searchQuery != null) "正在搜索媒体" else "正在展开播放列表",
                        if (searchQuery != null) "按关键词读取视频结果，不会开始下载。" else "只读取列表标题和视频条目，不会开始下载。"
                    )
                    playlistError != null -> ProbeErrorCard(
                        if (searchQuery != null) "媒体搜索失败" else "播放列表解析失败",
                        playlistError.orEmpty()
                    ) {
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
                item {
                    Text(
                        "已读取 ${data.entries.count { !it.formatSelector.isNullOrBlank() }} 条视频的可用格式（单次最多预读 100 条）；其余条目会在下载时自动选择最佳格式。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                data.entries.forEach { entry ->
                    item(key = entry.id) {
                        PlaylistEntryRow(
                            entry = entry,
                            checked = entry.id in selectedEntryIds,
                            onCheckedChange = { checked ->
                                selectedEntryIds = if (checked) selectedEntryIds + entry.id else selectedEntryIds - entry.id
                            },
                            onFormatChange = { selector, label ->
                                playlist = playlist?.let { current ->
                                    current.copy(entries = current.entries.map { item ->
                                        if (item.id == entry.id) item.copy(
                                            formatSelector = selector,
                                            formatSummary = label
                                        ) else item
                                    })
                                }
                            }
                        )
                    }
                }
                if (data.totalEntries > data.entries.size) {
                    item { Text("列表共有 ${data.totalEntries} 条，此次最多展示前 ${data.entries.size} 条。请分批处理剩余条目。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        } else if (biliCollectionUrl != null) {
            item {
                when {
                    probingBiliCollection -> ProbeLoadingCard("正在展开媒体列表", "读取列表条目，不会开始下载。")
                    biliCollectionError != null -> ProbeErrorCard("列表解析失败", biliCollectionError.orEmpty()) {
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
        } else if (biliVideoUrl != null) {
            item {
                when {
                    probingBiliMedia -> ProbeLoadingCard("正在读取媒体信息", "正在读取可用清晰度和媒体信息。")
                    biliMediaError != null -> ProbeErrorCard("媒体解析失败", biliMediaError.orEmpty()) {
                        biliMedia = null
                        selectedBiliPages = emptySet()
                        biliMediaAttempt += 1
                    }
                    biliMedia != null -> BiliMediaSummary(biliMedia!!)
                }
            }
            biliMedia?.let { data ->
                item {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("本次下载附加内容", style = MaterialTheme.typography.titleMedium)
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
        } else if (probeUrl != null || genericVideoUrl != null) {
            item {
                when {
                    probingVideo -> ProbeLoadingCard("正在读取媒体信息", "由 yt-dlp 识别站点、标题、格式、音轨和字幕，不会开始下载。")
                    probeError != null -> ProbeErrorCard("视频信息读取失败", probeError.orEmpty()) {
                        media = null
                        selectedSelector = null
                        if (genericVideoUrl != null) {
                            genericVideoUrl = null
                            playlistProbeAttempt += 1
                        } else {
                            videoProbeAttempt += 1
                        }
                    }
                    media != null -> YoutubeMediaSummary(media!!)
                }
            }
            if (media != null) {
                item {
                    val isVideo = downloadSettings.downloadMode == YoutubeDownloadSettings.VIDEO
                    var showCutDialog by remember { mutableStateOf(false) }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("调整下载", style = MaterialTheme.typography.titleMedium)
                                Text("Download · 调整本次输出选项", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            listOf(
                                YoutubeDownloadSettings.VIDEO to "视频",
                                YoutubeDownloadSettings.AUDIO_ONLY to "音频"
                            ).forEach { (mode, label) ->
                                val selected = downloadSettings.downloadMode == mode
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        onDownloadSettingsChange(downloadSettings.copy(downloadMode = mode))
                                    }.padding(vertical = 6.dp)
                                ) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(5.dp))
                                    Surface(
                                        modifier = Modifier.width(24.dp).height(3.dp),
                                        shape = RoundedCornerShape(3.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else androidx.compose.ui.graphics.Color.Transparent
                                    ) {}
                                }
                            }
                        }
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                FlowRowCompat {
                                    if (isVideo) {
                                        AdjustToggleChip("内嵌字幕", downloadSettings.embedSubtitles) {
                                            onDownloadSettingsChange(downloadSettings.copy(embedSubtitles = it))
                                        }
                                        AdjustToggleChip("保存字幕", downloadSettings.writeSubtitles) {
                                            onDownloadSettingsChange(downloadSettings.copy(writeSubtitles = it))
                                        }
                                        AdjustToggleChip("自动字幕", downloadSettings.writeAutoSubtitles) {
                                            onDownloadSettingsChange(downloadSettings.copy(writeAutoSubtitles = it))
                                        }
                                        AdjustToggleChip("SponsorBlock", downloadSettings.sponsorBlock) {
                                            onDownloadSettingsChange(downloadSettings.copy(sponsorBlock = it))
                                        }
                                        AdjustToggleChip("按章节拆分", downloadSettings.splitByChapters) {
                                            onDownloadSettingsChange(downloadSettings.copy(splitByChapters = it))
                                        }
                                    }
                                    AdjustToggleChip("内嵌封面", downloadSettings.embedThumbnail) {
                                        onDownloadSettingsChange(downloadSettings.copy(embedThumbnail = it))
                                    }
                                    AdjustToggleChip("保存封面图", downloadSettings.writeThumbnail) {
                                        onDownloadSettingsChange(downloadSettings.copy(writeThumbnail = it))
                                    }
                                    AdjustToggleChip("元数据", downloadSettings.embedMetadata) {
                                        onDownloadSettingsChange(downloadSettings.copy(embedMetadata = it))
                                    }
                                    if (isVideo) {
                                        val clipActive = downloadSettings.videoClipStart.isNotBlank() || downloadSettings.videoClipEnd.isNotBlank()
                                        AdjustActionChip(
                                            label = if (clipActive) "裁剪 ${downloadSettings.videoClipStart.ifBlank { "0" }}–${downloadSettings.videoClipEnd.ifBlank { "末" }}"
                                            else "裁剪片段",
                                            highlighted = clipActive,
                                            icon = Icons.Outlined.ContentCut,
                                            onClick = { showCutDialog = true }
                                        )
                                    }
                                }
                            }
                        }
                        if (isVideo) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("合并容器", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                YoutubeDownloadSettings.containers.forEach { container ->
                                    FilterChip(
                                        selected = downloadSettings.container == container,
                                        onClick = { onDownloadSettingsChange(downloadSettings.copy(container = container)) },
                                        label = { Text(container.uppercase()) }
                                    )
                                }
                            }
                        }
                    }
                    if (showCutDialog) {
                        CutRangeDialog(
                            initialStart = downloadSettings.videoClipStart,
                            initialEnd = downloadSettings.videoClipEnd,
                            onDismiss = { showCutDialog = false },
                            onConfirm = { start, end ->
                                onDownloadSettingsChange(downloadSettings.copy(videoClipStart = start, videoClipEnd = end))
                                showCutDialog = false
                            }
                        )
                    }
                }
            }
            if (media != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("画质与格式", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "自动模式会优先选择当前可用的最佳视频和音轨。也可以手动选择下方由源站返回的具体格式。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            onClick = { selectedSelector = null },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = if (selectedSelector == null) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                if (selectedSelector == null) 2.dp else 1.dp,
                                if (selectedSelector == null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedSelector == null,
                                    onClick = { selectedSelector = null }
                                )
                                Spacer(Modifier.width(9.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("自动选择最佳画质", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "让 yt-dlp 根据当前账号和视频可用资源自动匹配视频与音轨。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (resolutionOptions.size > 1 && downloadSettings.downloadMode == YoutubeDownloadSettings.VIDEO) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = selectedHeight == null,
                                        onClick = { selectedHeight = null },
                                        label = { Text("全部") }
                                    )
                                }
                                items(resolutionOptions) { height ->
                                    FilterChip(
                                        selected = selectedHeight == height,
                                        onClick = { selectedHeight = height; selectedSelector = null },
                                        label = { Text(height.toString() + "P") }
                                    )
                                }
                            }
                        }
                        if (filteredChoices.isNotEmpty()) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "手动选择 · ${filteredChoices.size} 种格式",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Box {
                                    TextButton(
                                        onClick = { formatSortExpanded = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Text("排序：$formatSortLabel")
                                    }
                                    DropdownMenu(
                                        expanded = formatSortExpanded,
                                        onDismissRequest = { formatSortExpanded = false }
                                    ) {
                                        listOf(
                                            "quality" to "画质优先",
                                            "size" to "文件大小",
                                            "container" to "容器",
                                            "codec" to "编码",
                                            "id" to "格式 ID"
                                        ).forEach { (value, label) ->
                                            DropdownMenuItem(
                                                text = { Text(label) },
                                                onClick = {
                                                    formatSort = value
                                                    formatSortExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            filteredChoices.forEach { choice ->
                                YoutubeFormatRow(
                                    choice = choice,
                                    selected = selectedSelector == choice.selector
                                ) {
                                    selectedSelector = choice.selector
                                }
                            }
                        } else {
                            Text(
                                "本次没有返回可手动选择的格式，仍可使用上方的自动模式尝试下载。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("批量输入", style = MaterialTheme.typography.titleSmall)
                        Text("混合链接会分别识别来源并建立独立任务；单条链接会先读取实际可用格式。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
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
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            if (!info.coverUrl.isNullOrBlank()) {
                coil.compose.AsyncImage(
                    model = info.coverUrl,
                    contentDescription = info.title,
                    modifier = Modifier.fillMaxWidth().height(184.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(info.title, style = MaterialTheme.typography.titleLarge, maxLines = 3,
                    overflow = TextOverflow.Ellipsis)
                info.uploader?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    MediaMetaTag("${info.pages.size} 个分P")
                    MediaMetaTag("${info.qualities.size} 种画质")
                }
            }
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
    var showTechnicalDetails by remember(message) { mutableStateOf(false) }
    val friendlyMessage = friendlyProbeErrorMessage(message)
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(friendlyMessage, style = MaterialTheme.typography.bodySmall)
            if (friendlyMessage != message) {
                TextButton(
                    onClick = { showTechnicalDetails = !showTechnicalDetails },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(if (showTechnicalDetails) "收起错误详情" else "查看错误详情")
                }
                if (showTechnicalDetails) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedButton(onClick = onRetry) { Text("重新解析") }
        }
    }
}

private fun friendlyProbeErrorMessage(message: String): String = when {
    message.contains("QuickJS-NG 运行时缺失", ignoreCase = true) ||
        message.contains("内置的 QuickJS-NG 运行时", ignoreCase = true) ->
        "当前安装包缺少可运行的 JavaScript 环境。请下载包含设备对应 CPU 架构的完整 APK 后重新安装。"
    message.contains("Requested format is not available", ignoreCase = true) ||
        message.contains("Only images are available", ignoreCase = true) ->
        "当前返回的播放器格式与解析器选择不匹配。先保持播放器客户端为“自动”并重新解析；仍失败时，可在“设置 → 高级解析”切换客户端后再试。"
    message.contains("No supported JavaScript runtime", ignoreCase = true) ||
        message.contains("JavaScript challenge", ignoreCase = true) ||
        message.contains("n challenge", ignoreCase = true) ->
        "来源网站要求完成 JavaScript 验证，但当前内置解析组件没有成功完成验证。重新解析通常无法解决，需要更新解析组件或修复运行环境。"
    message.contains("Sign in to confirm", ignoreCase = true) ||
        message.contains("not a bot", ignoreCase = true) ->
        "来源网站要求验证账号或访问环境。请确认授权凭证已保存，再重新解析；部分媒体还可能受年龄、地区或会员权限限制。"
    message.contains("HTTP Error 429", ignoreCase = true) ->
        "来源网站暂时限制了请求频率。请暂停重复解析，稍后再试。"
    message.contains("HTTP Error 403", ignoreCase = true) ->
        "来源网站拒绝了当前请求。可能是登录凭证、访问环境或媒体权限不匹配，请检查授权状态后重新解析。"
    else -> message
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
    onCheckedChange: (Boolean) -> Unit,
    onFormatChange: (String, String) -> Unit
) {
    var formatMenuExpanded by remember(entry.id) { mutableStateOf(false) }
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
                if (entry.formatOptions.isNotEmpty()) {
                    Box {
                        TextButton(onClick = { formatMenuExpanded = true }) {
                            Text("格式：${entry.formatSummary ?: entry.formatOptions.first().label}")
                        }
                        DropdownMenu(
                            expanded = formatMenuExpanded,
                            onDismissRequest = { formatMenuExpanded = false }
                        ) {
                            entry.formatOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(option.label)
                                            Text(option.detail, style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    },
                                    onClick = {
                                        onFormatChange(option.selector, option.label)
                                        formatMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text("格式：下载时自动选择", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun BatchYtDlpResultRow(
    result: YtDlpBatchProbeResult,
    selected: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val media = result.media
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Checkbox(checked = selected, onCheckedChange = onCheckedChange, enabled = media != null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(media?.title ?: result.sourceUrl, style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (media != null) {
                    Text(
                        "${media.extractorKey ?: media.extractor} · ${media.durationSeconds?.let(::durationLabel) ?: "时长未知"} · ${media.formats.size} 个格式",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    media.uploader?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Text(result.error ?: "解析失败", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun BatchNativeLinkRow(
    sourceUrl: String,
    selected: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Checkbox(checked = selected, onCheckedChange = onCheckedChange)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("媒体解析队列", style = MaterialTheme.typography.titleSmall)
                Text(sourceUrl, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun YoutubeMediaSummary(media: MediaMetadata) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            if (!media.thumbnailUrl.isNullOrBlank()) {
                coil.compose.AsyncImage(
                    model = media.thumbnailUrl,
                    contentDescription = media.title,
                    modifier = Modifier.fillMaxWidth().height(184.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(media.title, style = MaterialTheme.typography.titleLarge, maxLines = 3,
                    overflow = TextOverflow.Ellipsis)
                media.uploader?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                val duration = media.durationSeconds?.let(::durationLabel) ?: "时长未知"
                val extractor = media.extractorKey ?: media.extractor
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    MediaMetaTag(extractor)
                    MediaMetaTag(duration)
                    MediaMetaTag("${media.formats.size} 种格式")
                }
                if (media.subtitles.isNotEmpty()) {
                    Text("检测到 ${media.subtitles.size} 种字幕语言",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MediaMetaTag(label: String) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
        Text(label, Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AdjustToggleChip(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (checked) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.padding(end = 7.dp, bottom = 7.dp).clickable { onChange(!checked) }
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (checked) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(4.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdjustActionChip(
    label: String,
    highlighted: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (highlighted) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.padding(end = 7.dp, bottom = 7.dp).clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun CutRangeDialog(
    initialStart: String,
    initialEnd: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialEnd) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("裁剪视频片段") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("使用 yt-dlp 下载指定时间段并在关键帧切割，无需下载完整视频。支持秒数、MM:SS 或 HH:MM:SS。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = start, onValueChange = { start = it; error = null },
                    label = { Text("开始时间（留空为 0）") }, placeholder = { Text("00:01:30") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = end, onValueChange = { end = it; error = null },
                    label = { Text("结束时间（留空到片尾）") }, placeholder = { Text("00:03:00") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching { YoutubeSettingsValidation.normalizeClipRange(start, end) }
                    .onSuccess { (s, e) -> onConfirm(s, e) }
                    .onFailure { error = it.message ?: "时间范围无效" }
            }) { Text("应用裁剪") }
        },
        dismissButton = {
            Row {
                if (initialStart.isNotBlank() || initialEnd.isNotBlank()) {
                    TextButton(onClick = { onConfirm("", "") }) { Text("清除") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

@Composable
private fun YoutubeFormatRow(
    choice: YtDlpFormatChoice,
    selected: Boolean,
    onClick: () -> Unit
) {
    val format = choice.primaryFormat
    val isAudio = choice.kind == MediaKind.AUDIO_ONLY
    val container = format.extension.uppercase()
    val mainLabel = if (isAudio) "音频" else format.height?.let { "${it}P" } ?: format.qualityLabel
    val codecs = buildList {
        (format.videoCodec ?: format.audioCodec)?.takeIf(String::isNotBlank)?.let { add(shortCodec(it)) }
        format.fps?.takeIf { !isAudio && it > 0 }?.let { add("${it.toInt()}FPS") }
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
        else MaterialTheme.colorScheme.surface
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(58.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        container,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(mainLabel, style = MaterialTheme.typography.headlineSmall, lineHeight = 24.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    codecs.forEach { chip ->
                        Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(chip, Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                    format.fileSize?.takeIf { it > 0L }?.let { size ->
                        Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(formatFormatSize(size), Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("id: ${format.id}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                if (selected) {
                    Icon(Icons.Outlined.Check, contentDescription = "已选", tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp))
                } else if (format.bitrate != null && format.bitrate > 0) {
                    Text("${format.bitrate / 1000}k", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun shortCodec(codec: String): String {
    val lower = codec.lowercase()
    return when {
        lower.startsWith("avc1") -> "AVC"
        lower.startsWith("hev1") || lower.startsWith("hvc1") -> "HEVC"
        lower.startsWith("vp9") -> "VP9"
        lower.startsWith("av01") -> "AV1"
        lower.startsWith("mp4a") -> "AAC"
        else -> codec.take(10).uppercase()
    }
}

private fun formatFormatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) "%.1f GB".format(mb / 1024.0) else "%.1f MB".format(mb)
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
            onSearchYtDlp = { error("Preview does not search") },
            onProbeYtDlpBatch = { _, _ -> emptyList() },
            onEnqueueBatch = { _, _ -> },
            onEnqueueYoutubePlaylist = { _, _ -> },
            onProbeBilibili = { error("Preview does not probe network") },
            onProbeBilibiliCollection = { error("Preview does not probe network") },
            onDownloadBilibili = { _, _, _ -> },
            onEnqueueBilibiliCollection = { _, _, _ -> },
            onDownload = { _, _, _ -> }
        )
    }
}
