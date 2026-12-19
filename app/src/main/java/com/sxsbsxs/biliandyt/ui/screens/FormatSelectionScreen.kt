package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.components.*
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme
import com.sxsbsxs.biliandyt.ui.theme.ProgressNumberStyle

private data class PreviewFormat(
    val quality: String, val resolution: String, val codec: String,
    val container: String, val size: String, val bitrate: String,
    val locked: Boolean = false, val dash: Boolean = false
)
private data class PreviewEpisode(val title: String, val duration: String, val size: String)

private val previewFormats = listOf(
    PreviewFormat("8K", "7680 × 4320 · 60 FPS", "AV1", "MP4", "约 1.8 GB", "45 Mbps", true, true),
    PreviewFormat("4K", "3840 × 2160 · 60 FPS", "HEVC", "MP4", "约 820 MB", "22 Mbps", true, true),
    PreviewFormat("1080P", "1920 × 1080 · 60 FPS", "AVC", "MP4", "约 286 MB", "8 Mbps", false, true),
    PreviewFormat("720P", "1280 × 720 · 30 FPS", "AVC", "MP4", "约 146 MB", "4 Mbps", false, true),
    PreviewFormat("480P", "854 × 480 · 30 FPS", "AVC", "MP4", "约 82 MB", "2 Mbps")
)
private val previewEpisodes = listOf(
    PreviewEpisode("01 · 项目介绍与开发环境", "12:48", "约 146 MB"),
    PreviewEpisode("02 · 页面结构与组件拆分", "18:26", "约 212 MB"),
    PreviewEpisode("03 · 状态管理与数据流", "21:03", "约 248 MB"),
    PreviewEpisode("04 · 网络请求与错误处理", "16:51", "约 198 MB"),
    PreviewEpisode("05 · 下载队列与任务恢复", "24:17", "约 286 MB"),
    PreviewEpisode("06 · 文件管理与导出", "14:32", "约 171 MB"),
    PreviewEpisode("07 · 性能优化与发布", "19:06", "约 225 MB")
)

@Composable
fun FormatSelectionScreen(onBack: () -> Unit, onDownload: () -> Unit) {
    var selectedQuality by remember { mutableStateOf("1080P") }
    var selectedAudio by remember { mutableStateOf("自动") }
    var selectedContainer by remember { mutableStateOf("MP4") }
    var selectedCodec by remember { mutableStateOf("自动") }
    var advancedExpanded by remember { mutableStateOf(false) }
    var playlistExpanded by remember { mutableStateOf(true) }
    var audioOnly by remember { mutableStateOf(false) }
    var subtitlesEnabled by remember { mutableStateOf(false) }
    var selectedSubtitles by remember { mutableStateOf(setOf("简体中文")) }
    var danmakuEnabled by remember { mutableStateOf(true) }
    var danmakuMode by remember { mutableStateOf("XML") }
    var saveCover by remember { mutableStateOf(true) }
    var saveMetadata by remember { mutableStateOf(true) }
    var startTime by remember { mutableStateOf("00:00:00") }
    var endTime by remember { mutableStateOf("") }
    var trimEnabled by remember { mutableStateOf(false) }
    var selectedEpisodes by remember { mutableStateOf(previewEpisodes.indices.toSet()) }
    var showLockedDialog by remember { mutableStateOf(false) }
    var showBatchInfo by remember { mutableStateOf(false) }

    val chosenFormat = previewFormats.first { it.quality == selectedQuality }
    val selectedCount = selectedEpisodes.size
    val estimatedSize = if (selectedCount > 1) "约 " + (selectedCount * 146) + " MB" else chosenFormat.size

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconButton("‹", "返回", onBack)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("解析结果", style = MaterialTheme.typography.headlineMedium)
                        Text("媒体信息与下载选项", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AssistChip(onClick = { showBatchInfo = true }, label = { Text("示例数据") })
                }
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 176.dp, max = 220.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("▶", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
                            Text("16:9 视频封面预览", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                            color = MaterialTheme.colorScheme.inverseSurface,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("24:17", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("从零构建一个现代化 Android 下载器：完整开发实录", style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(Modifier.size(28.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Box(contentAlignment = Alignment.Center) { Text("UP", style = MaterialTheme.typography.labelSmall) }
                        }
                        Text("示例创作者 · 7 个视频 · 2 小时 07 分", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("本页使用本地示例模型。接入解析 ViewModel 后，此处显示真实标题、作者、封面和时长。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                SectionHeading("格式与清晰度", "选择视频画质与编码")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    previewFormats.forEach { format ->
                        QualityChip(
                            label = format.quality + if (format.locked) " · 锁定" else "",
                            selected = selectedQuality == format.quality && !audioOnly,
                            onClick = {
                                if (format.locked) showLockedDialog = true
                                else { selectedQuality = format.quality; audioOnly = false }
                            }
                        )
                    }
                    QualityChip("音频", audioOnly, { audioOnly = true })
                }
            }
            item {
                if (!audioOnly) {
                    FormatSelectCard(
                        title = chosenFormat.quality + " · " + chosenFormat.codec,
                        subtitle = chosenFormat.resolution,
                        detail = chosenFormat.container + " · " + chosenFormat.bitrate + " · " + chosenFormat.size + if (chosenFormat.dash) " · DASH" else "",
                        selected = true,
                        onClick = {}
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniInfoCard("编码", chosenFormat.codec, Modifier.weight(1f))
                        MiniInfoCard("封装", selectedContainer, Modifier.weight(1f))
                        MiniInfoCard("协议", if (chosenFormat.dash) "DASH" else "直连", Modifier.weight(1f))
                    }
                    Text("编码偏好", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("自动", "AVC", "HEVC", "AV1").forEach { value -> QualityChip(value, selectedCodec == value, { selectedCodec = value }) }
                    }
                    Text("输出容器", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MP4", "MKV", "WEBM").forEach { value -> QualityChip(value, selectedContainer == value, { selectedContainer = value }) }
                    }
                } else {
                    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("仅下载音频", style = MaterialTheme.typography.titleMedium)
                            Text("音轨选择与输出格式", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("自动", "原始音轨", "最高码率").forEach { value -> QualityChip(value, selectedAudio == value, { selectedAudio = value }) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("M4A", "MP3", "FLAC", "OPUS").forEach { value -> QualityChip(value, selectedContainer == value, { selectedContainer = value }) }
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("合集 / 播放列表", style = MaterialTheme.typography.titleLarge)
                            Text("7 个条目 · 可单独选择，也可批量加入队列", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { playlistExpanded = !playlistExpanded }) { Text(if (playlistExpanded) "收起" else "展开") }
                    }
                    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = selectedEpisodes.size == previewEpisodes.size, onCheckedChange = { checked ->
                                    selectedEpisodes = if (checked) previewEpisodes.indices.toSet() else emptySet()
                                })
                                Column(Modifier.weight(1f)) {
                                    Text("选择全部", style = MaterialTheme.typography.titleMedium)
                                    Text(selectedCount.toString() + " / " + previewEpisodes.size + " 已选择", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { selectedEpisodes = emptySet() }, enabled = selectedEpisodes.isNotEmpty()) { Text("清空") }
                            }
                            AnimatedVisibility(playlistExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    previewEpisodes.forEachIndexed { index, episode ->
                                        Row(Modifier.fillMaxWidth().animateContentSize(), verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(checked = index in selectedEpisodes, onCheckedChange = { checked ->
                                                selectedEpisodes = if (checked) selectedEpisodes + index else selectedEpisodes - index
                                            })
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(episode.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(episode.duration + " · " + episode.size, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (index != previewEpisodes.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showBatchInfo = true }) { Text("批量操作说明") }
                            }
                        }
                    }
                }
            }
            item {
                Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("高级选项", style = MaterialTheme.typography.titleMedium)
                                Text("字幕、弹幕、元数据与片段裁剪", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = advancedExpanded, onCheckedChange = { advancedExpanded = it })
                        }
                        AnimatedVisibility(advancedExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SettingToggleRow("仅下载音频", "跳过视频流，只保留音轨", audioOnly, { audioOnly = it })
                                SettingToggleRow("下载字幕", "选择需要保存的语言轨道", subtitlesEnabled, { subtitlesEnabled = it })
                                if (subtitlesEnabled) {
                                    Text("字幕语言", style = MaterialTheme.typography.labelLarge)
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("简体中文", "繁体中文", "English", "日本語").forEach { language ->
                                            FilterChip(selected = language in selectedSubtitles, onClick = {
                                                selectedSubtitles = if (language in selectedSubtitles) selectedSubtitles - language else selectedSubtitles + language
                                            }, label = { Text(language) })
                                        }
                                    }
                                }
                                SettingToggleRow("下载弹幕", "保存为独立文件，不会修改原视频", danmakuEnabled, { danmakuEnabled = it })
                                if (danmakuEnabled) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("XML", "ASS", "烧录").forEach { value -> QualityChip(value, danmakuMode == value, { danmakuMode = value }) }
                                    }
                                }
                                SettingToggleRow("保存封面", "输出视频封面图片", saveCover, { saveCover = it })
                                SettingToggleRow("写入元数据", "标题、作者和来源信息", saveMetadata, { saveMetadata = it })
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                SettingToggleRow("裁剪片段", "只下载指定时间范围", trimEnabled, { trimEnabled = it })
                                if (trimEnabled) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(value = startTime, onValueChange = { startTime = it.take(8) }, modifier = Modifier.weight(1f), label = { Text("开始时间") }, placeholder = { Text("00:00:00") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), textStyle = ProgressNumberStyle)
                                        OutlinedTextField(value = endTime, onValueChange = { endTime = it.take(8) }, modifier = Modifier.weight(1f), label = { Text("结束时间") }, placeholder = { Text("00:10:00") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), textStyle = ProgressNumberStyle)
                                    }
                                    Text("时间格式 HH:MM:SS。当前为界面选项，尚未传入下载引擎。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .55f), shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("当前选择摘要", style = MaterialTheme.typography.titleSmall)
                        Text((if (audioOnly) "音频 · " + selectedContainer + " · " + selectedAudio else selectedQuality + " · " + selectedCodec + " · " + selectedContainer) + " | " + selectedCount + " 个合集条目", style = MaterialTheme.typography.bodySmall)
                        Text("预计体积：" + estimatedSize + "（示例估算）", style = ProgressNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 2.dp
        ) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("预计大小", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(estimatedSize, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                PrimaryButton(text = if (selectedCount > 1) "批量加入队列" else "开始下载", onClick = onDownload, enabled = selectedCount > 0, modifier = Modifier.weight(1.2f))
            }
        }
    }

    if (showLockedDialog) {
        AlertDialog(onDismissRequest = { showLockedDialog = false }, title = { Text("该清晰度需要账号权限") }, text = {
            Text("此条目在示例数据中标记为受限画质。真实权限状态应由解析结果返回；此处不会尝试绕过会员或访问限制。")
        }, confirmButton = { TextButton(onClick = { showLockedDialog = false }) { Text("知道了") } })
    }
    if (showBatchInfo) {
        AlertDialog(onDismissRequest = { showBatchInfo = false }, title = { Text("批量下载说明") }, text = {
            Text("当前页面使用明确标注的示例合集。条目勾选、全选和格式选项可交互；真正批量创建下载任务需要后续接入现有解析结果与 ViewModel。")
        }, confirmButton = { TextButton(onClick = { showBatchInfo = false }) { Text("明白") } })
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MiniInfoCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SettingToggleRow(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Preview(showBackground = true)
@Composable
private fun FormatSelectionPreview() {
    BiliAndYtTheme(mode = com.sxsbsxs.biliandyt.ui.theme.AppThemeMode.DARK, dynamicColor = false) {
        FormatSelectionScreen(onBack = {}, onDownload = {})
    }
}
