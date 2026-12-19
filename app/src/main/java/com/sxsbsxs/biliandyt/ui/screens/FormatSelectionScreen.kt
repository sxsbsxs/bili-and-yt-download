package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.domain.media.MediaMetadata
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
    onBack: () -> Unit,
    onProbeYoutube: suspend (String) -> MediaMetadata,
    onProbeYoutubePlaylist: suspend (String) -> YtDlpPlaylistInfo,
    onEnqueueYoutubePlaylist: (List<YtDlpPlaylistEntry>, String) -> Unit,
    onDownload: (String, String?, MediaMetadata?) -> Unit
) {
    var selectedQuality by remember(defaultQuality) { mutableStateOf(defaultQuality) }
    val links = remember(sourceText) {
        runCatching { LinkInputParser.extractUrls(sourceText) }.getOrDefault(emptyList())
    }
    val youtubeUrl = remember(links) {
        links.singleOrNull()?.takeIf(::isYoutubeUrl)
    }
    var youtubeScope by remember(youtubeUrl) {
        mutableStateOf(
            if (youtubeUrl != null && hasPlaylistId(youtubeUrl) && !hasVideoId(youtubeUrl)) {
                "PLAYLIST"
            } else {
                "VIDEO"
            }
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

    val choices = remember(media) { media?.let { YtDlpFormatChoices.from(it.formats) }.orEmpty() }
    val selectedPlaylistEntries = remember(playlist, selectedEntryIds) {
        playlist?.entries?.filter { it.id in selectedEntryIds }.orEmpty()
    }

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
                            playlistUrl != null -> "展开播放列表并选择要下载的视频"
                            probeUrl != null -> "选择源站实际提供的媒体格式"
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
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (links.size > 1) "批量下载来源" else "下载来源",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "${links.size} 条有效链接",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    links.take(4).forEachIndexed { index, link ->
                        Text(
                            "${index + 1}. $link",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (links.size > 4) {
                        Text(
                            "另有 ${links.size - 4} 条链接",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (youtubeUrl != null && hasPlaylistId(youtubeUrl) && hasVideoId(youtubeUrl)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("下载范围", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = youtubeScope == "VIDEO",
                            onClick = { youtubeScope = "VIDEO" },
                            label = { Text("仅当前视频") }
                        )
                        FilterChip(
                            selected = youtubeScope == "PLAYLIST",
                            onClick = { youtubeScope = "PLAYLIST" },
                            label = { Text("整个播放列表") }
                        )
                    }
                }
            }
        }

        if (playlistUrl != null) {
            item {
                when {
                    probingPlaylist -> ProbeLoadingCard(
                        title = "正在展开 YouTube 播放列表",
                        detail = "只读取列表标题和视频条目，不会开始下载。"
                    )
                    playlistError != null -> ProbeErrorCard(
                        title = "播放列表解析失败",
                        message = playlistError.orEmpty(),
                        onRetry = {
                            playlist = null
                            selectedEntryIds = emptySet()
                            playlistProbeAttempt += 1
                        }
                    )
                    playlist != null -> PlaylistSummary(playlist!!)
                }
            }

            playlist?.let { data ->
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("选择视频", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "已选 ${selectedPlaylistEntries.size} / ${data.entries.size} 条",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { selectedEntryIds = data.entries.map { it.id }.toSet() }
                        ) { Text("全选") }
                        TextButton(onClick = { selectedEntryIds = emptySet() }) {
                            Text("清空")
                        }
                    }
                }
                data.entries.forEach { entry ->
                    item(key = entry.id) {
                        PlaylistEntryRow(
                            entry = entry,
                            checked = entry.id in selectedEntryIds,
                            onCheckedChange = { checked ->
                                selectedEntryIds = if (checked) {
                                    selectedEntryIds + entry.id
                                } else {
                                    selectedEntryIds - entry.id
                                }
                            }
                        )
                    }
                }
                if (data.totalEntries > data.entries.size) {
                    item {
                        Text(
                            "列表共有 ${data.totalEntries} 条，此次最多展示前 ${data.entries.size} 条。请分批处理剩余条目。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                QualityCeilingSection(
                    selected = selectedQuality,
                    onSelected = { selectedQuality = it },
                    title = "列表视频质量上限"
                )
            }
        } else if (probeUrl != null) {
            item {
                when {
                    probingVideo -> ProbeLoadingCard(
                        title = "正在读取 YouTube 媒体信息",
                        detail = "正在由 yt-dlp 查询标题、清晰度、编码与音轨格式；不会开始下载。"
                    )
                    probeError != null -> ProbeErrorCard(
                        title = "视频解析失败",
                        message = probeError.orEmpty(),
                        onRetry = {
                            media = null
                            selectedSelector = null
                            videoProbeAttempt += 1
                        }
                    )
                    media != null -> YoutubeMediaSummary(media!!)
                }
            }

            if (media != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("源站可用格式", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "每一项都来自本次 yt-dlp 解析结果。分离的视频流会与可用音轨组合；不显示源站未提供的档位。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        choices.forEach { choice ->
                            YoutubeFormatRow(
                                choice = choice,
                                selected = selectedSelector == choice.selector,
                                onClick = { selectedSelector = choice.selector }
                            )
                        }
                        if (choices.isEmpty()) {
                            Text(
                                "当前账号或视频没有返回可选择的媒体格式。",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        } else {
            item {
                QualityCeilingSection(
                    selected = selectedQuality,
                    onSelected = { selectedQuality = it }
                )
            }
            item {
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("格式能力说明", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "单条 YouTube 视频会使用实时格式探测。其他站点和多个独立链接仍按每个视频的清晰度上限下载。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            when {
                playlistUrl != null -> PrimaryButton(
                    "加入 ${selectedPlaylistEntries.size} 条任务 · $selectedQuality",
                    onClick = {
                        onEnqueueYoutubePlaylist(selectedPlaylistEntries, selectedQuality)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !probingPlaylist && selectedPlaylistEntries.isNotEmpty()
                )
                else -> PrimaryButton(
                    if (probeUrl != null) "加入下载队列"
                    else if (links.size > 1) "加入 ${links.size} 条任务 · $selectedQuality"
                    else "开始下载 · $selectedQuality",
                    onClick = {
                        onDownload(
                            selectedQuality,
                            if (probeUrl != null) selectedSelector else null,
                            media
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = links.isNotEmpty() && !probingVideo &&
                        (probeUrl == null || selectedSelector != null)
                )
            }
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(
            "每条视频会单独按这个上限选择源站可用画质；不强制套用另一个视频的格式 ID。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        qualityOptions.forEach { (label, description) ->
            Surface(
                onClick = { onSelected(label) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = if (selected == label) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (selected == label) 2.dp else 1.dp,
                    if (selected == label) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected == label, { onSelected(label) })
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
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
            onBack = {},
            onProbeYoutube = { error("Preview does not probe network") },
            onProbeYoutubePlaylist = { error("Preview does not probe network") },
            onEnqueueYoutubePlaylist = { _, _ -> },
            onDownload = { _, _, _ -> }
        )
    }
}
