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
    onDownload: (String, String?, MediaMetadata?) -> Unit
) {
    var selectedQuality by remember(defaultQuality) { mutableStateOf(defaultQuality) }
    val links = remember(sourceText) {
        runCatching { LinkInputParser.extractUrls(sourceText) }.getOrDefault(emptyList())
    }
    val probeUrl = remember(links) {
        links.singleOrNull()?.takeIf { url ->
            val host = runCatching { URI(url).host.orEmpty().lowercase() }.getOrDefault("")
            host == "youtube.com" || host.endsWith(".youtube.com") ||
                host == "youtu.be" || host.endsWith(".youtu.be")
        }
    }
    var media by remember(probeUrl) { mutableStateOf<MediaMetadata?>(null) }
    var probeError by remember(probeUrl) { mutableStateOf<String?>(null) }
    var probing by remember(probeUrl) { mutableStateOf(probeUrl != null) }
    var probeAttempt by remember(probeUrl) { mutableIntStateOf(0) }
    var selectedSelector by remember(probeUrl) { mutableStateOf<String?>(null) }

    LaunchedEffect(probeUrl, probeAttempt) {
        if (probeUrl != null) {
            probing = true
            probeError = null
            runCatching { onProbeYoutube(probeUrl) }
                .onSuccess { result ->
                    media = result
                    selectedSelector = YtDlpFormatChoices.from(result.formats).firstOrNull()?.selector
                }
                .onFailure {
                    probeError = it.message ?: "YouTube 媒体解析失败"
                }
            probing = false
        }
    }

    val choices = remember(media) { media?.let { YtDlpFormatChoices.from(it.formats) }.orEmpty() }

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
                        if (probeUrl != null) "选择源站实际提供的媒体格式"
                        else "选择本次下载的清晰度上限",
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
                    Text(if (links.size > 1) "批量下载来源" else "下载来源", style = MaterialTheme.typography.titleMedium)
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

        if (probeUrl != null) {
            item {
                when {
                    probing -> Surface(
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
                                Text("正在读取 YouTube 媒体信息", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "正在由 yt-dlp 查询标题、可用清晰度、编码与音轨格式；不会开始下载。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    probeError != null -> Surface(
                        Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("解析失败", style = MaterialTheme.typography.titleMedium)
                            Text(probeError.orEmpty(), style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = {
                                    media = null
                                    probeError = null
                                    selectedSelector = null
                                    probeAttempt += 1
                                }
                            ) { Text("重新解析") }
                        }
                    }
                    media != null -> YoutubeMediaSummary(media!!)
                }
            }

            if (media != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("源站可用格式", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "每一项都来自本次 yt-dlp 解析结果。分离的视频流会与可用的最佳音轨组合；不显示源站未提供的档位。",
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("视频清晰度上限", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "此处是通用站点的质量上限，并非源站实时格式列表。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    qualityOptions.forEach { (label, description) ->
                        Surface(
                            onClick = { selectedQuality = label },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = if (selectedQuality == label) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (selectedQuality == label) 2.dp else 1.dp,
                                if (selectedQuality == label) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selectedQuality == label, { selectedQuality = label })
                                Spacer(Modifier.width(10.dp))
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (probeUrl == null) {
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
                            "单条 YouTube 视频会使用实时格式探测。批量链接和其他站点目前仍使用清晰度上限，避免把一个视频的 format_id 错误套用到其他视频。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            PrimaryButton(
                if (probeUrl != null) "加入下载队列" else if (links.size > 1) {
                    "加入 ${links.size} 条任务 · $selectedQuality"
                } else {
                    "开始下载 · $selectedQuality"
                },
                onClick = {
                    onDownload(
                        selectedQuality,
                        if (probeUrl != null) selectedSelector else null,
                        media
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = links.isNotEmpty() && !probing &&
                    (probeUrl == null || selectedSelector != null)
            )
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
                Text(
                    choice.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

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
            onDownload = { _, _, _ -> }
        )
    }
}
