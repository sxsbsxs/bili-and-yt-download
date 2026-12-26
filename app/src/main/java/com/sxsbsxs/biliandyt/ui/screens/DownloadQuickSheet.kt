package com.sxsbsxs.biliandyt.ui.screens

import android.os.StatFs
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.sxsbsxs.biliandyt.ui.theme.Ink
import com.sxsbsxs.biliandyt.ui.theme.InkBlue
import com.sxsbsxs.biliandyt.ui.theme.InkLine
import com.sxsbsxs.biliandyt.ui.theme.InkMuted
import com.sxsbsxs.biliandyt.ui.theme.InkRaised
import com.sxsbsxs.biliandyt.ui.theme.InkText
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.domain.media.MediaKind
import com.sxsbsxs.biliandyt.domain.media.MediaMetadata
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.engine.bilibili.BiliLinkParser
import com.sxsbsxs.biliandyt.engine.bilibili.BiliMediaInfo
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpFormatChoices
import com.sxsbsxs.biliandyt.ui.components.PrimaryButton

private class SheetFormatItem(
    val key: String,
    val badge: String,
    val note: String,
    val formatId: String,
    val audioTag: String,
    val codecTag: String,
    val sizeText: String,
    val bitrateText: String?,
    val quality: String?,
    val selector: String?,
    val containerTag: String
)

private val SCHEDULE_OPTIONS = listOf(
    "15 分钟后" to 15 * 60_000L,
    "30 分钟后" to 30 * 60_000L,
    "1 小时后" to 60 * 60_000L,
    "3 小时后" to 3 * 60 * 60_000L
)

/**
 * Mirrors YTDLnis download_bottom_sheet.xml:
 * header (title/subtitle left, schedule icon + filled download button right),
 * Audio / Video / Command tabs, format cards with colored tag chips, bottom URL bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadQuickSheet(
    input: String,
    defaultQuality: String,
    initialTab: Int = 1,
    onDismiss: () -> Unit,
    onProbeVideo: suspend (String) -> MediaMetadata,
    onProbeBilibili: suspend (String) -> BiliMediaInfo,
    onConfirmGeneric: (input: String, quality: String?, selector: String?, media: MediaMetadata?, delayMillis: Long?) -> Unit,
    onConfirmBilibili: (url: String, quality: String, info: BiliMediaInfo, delayMillis: Long?) -> Unit,
    onRunCustomCommand: (url: String, extraArgs: String) -> Unit,
    onOpenAdvanced: (String) -> Unit,
    onRunCustomDelayedCommand: (url: String, extraArgs: String, delayMillis: Long?) -> Unit = { url, args, _ ->
        onRunCustomCommand(url, args)
    }
) {
    val context = LocalContext.current
    val settingsStore = remember(context) { AppSettingsStore(context) }
    val sheetSettings by settingsStore.youtubeSettings.collectAsState(initial = null)
    val uriHandler = LocalUriHandler.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    val links = remember(input) { runCatching { LinkInputParser.extractUrls(input) }.getOrDefault(emptyList()) }
    val singleUrl = links.singleOrNull()
    val isBili = singleUrl?.let { runCatching { BiliLinkParser.isBilibiliUrl(it) }.getOrDefault(false) } ?: false
    val tabs = remember(isBili) {
        if (isBili) listOf("视频", "命令") else listOf("音频", "视频", "命令")
    }
    val customTabIndex = tabs.lastIndex
    var selectedTab by remember(input, initialTab) {
        mutableIntStateOf(if (isBili) 0 else initialTab.coerceIn(0, 2))
    }

    var media by remember(input) { mutableStateOf<MediaMetadata?>(null) }
    var biliInfo by remember(input) { mutableStateOf<BiliMediaInfo?>(null) }
    var probing by remember(input) { mutableStateOf(false) }
    var probeError by remember(input) { mutableStateOf<String?>(null) }

    var titleInput by remember(input) { mutableStateOf("") }
    var authorInput by remember(input) { mutableStateOf("") }
    var container by remember(input) { mutableStateOf(if (initialTab == 0) "m4a" else "mp4") }
    var commandInput by remember(input) { mutableStateOf("") }

    var selectedFormatKey by remember(input) { mutableStateOf<String?>(null) }
    var selectedBiliQn by remember(input) { mutableStateOf<Int?>(null) }
    var scheduleDelay by remember { mutableStateOf<Long?>(null) }
    var scheduleLabel by remember { mutableStateOf<String?>(null) }
    var scheduleMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(singleUrl, sheetSettings) {
        val settings = sheetSettings ?: return@LaunchedEffect
        if (singleUrl != null && !settings.dontFetchData) {
            probing = true
            if (isBili) {
                runCatching { onProbeBilibili(singleUrl) }
                    .onSuccess { info ->
                        biliInfo = info
                        if (titleInput.isBlank()) titleInput = info.title
                        if (authorInput.isBlank()) authorInput = info.uploader.orEmpty()
                        selectedBiliQn = info.qualities.firstOrNull()?.qn
                    }
                    .onFailure { probeError = it.message ?: "解析失败，可按默认画质下载" }
            } else {
                runCatching { onProbeVideo(singleUrl) }
                    .onSuccess { probed ->
                        media = probed
                        if (titleInput.isBlank()) titleInput = probed.title
                        if (authorInput.isBlank()) authorInput = probed.uploader.orEmpty()
                    }
                    .onFailure { probeError = it.message ?: "解析失败，可按默认画质直接下载" }
            }
            probing = false
        }
    }

    val audioChoices = remember(media) {
        media?.let { YtDlpFormatChoices.from(it.formats).filter { c -> c.kind == MediaKind.AUDIO_ONLY } }.orEmpty()
    }
    val videoChoices = remember(media) {
        media?.let { YtDlpFormatChoices.from(it.formats).filter { c -> c.kind != MediaKind.AUDIO_ONLY } }.orEmpty()
    }

    val containerOptions = remember(selectedTab, audioChoices, videoChoices, isBili) {
        if (isBili) listOf("原生")
        else if (selectedTab == 0) (audioChoices.map { it.primaryFormat.extension.lowercase() }.distinct().ifEmpty { listOf("m4a", "mp3", "opus") })
        else (videoChoices.map { it.primaryFormat.extension.lowercase() }.distinct().ifEmpty { listOf("mp4", "mkv", "webm") })
    }

    val formatItems = remember(selectedTab, audioChoices, videoChoices) {
        val source = if (selectedTab == 0 && !isBili) audioChoices else videoChoices
        source.map { choice ->
            val f = choice.primaryFormat
            val isAudio = selectedTab == 0 && !isBili
            SheetFormatItem(
                key = choice.selector,
                badge = if (isAudio) f.extension.uppercase() else (f.height?.let { "${it}P" } ?: f.extension.uppercase()),
                note = if (isAudio) {
                    (f.note?.takeIf { it.isNotBlank() } ?: f.qualityLabel.ifBlank { "音频轨道" }) + " · ${f.extension.uppercase()}"
                } else {
                    (f.height?.let { "${it}P" } ?: f.qualityLabel) + (f.fps?.let { " ${it.toInt()}fps" } ?: "")
                },
                formatId = f.id,
                audioTag = if (isAudio) "最佳音轨" else (f.audioCodec?.takeIf { it.isNotBlank() } ?: "含音轨"),
                codecTag = (f.videoCodec ?: f.audioCodec ?: f.extension).take(16),
                sizeText = f.fileSize?.let(::humanSize) ?: "大小未知",
                bitrateText = f.bitrate?.takeIf { it > 0 }?.let { "${it / 1000}k" },
                quality = f.height?.let { "${it}P" } ?: f.qualityLabel.takeIf { it.isNotBlank() },
                selector = choice.selector,
                containerTag = f.extension.lowercase()
            )
        }
    }

    val effectiveItem: SheetFormatItem? = formatItems.firstOrNull { it.key == selectedFormatKey }
        ?: formatItems.firstOrNull { it.containerTag.equals(container, ignoreCase = true) }
        ?: formatItems.firstOrNull { it.note.contains(container, ignoreCase = true) }
        ?: formatItems.firstOrNull()

    val saveDir = remember(context) {
        FilePathLabel(context.getExternalFilesDir(null)?.absolutePath ?: context.filesDir.absolutePath)
    }
    val freeSpace = remember(context) {
        runCatching {
            val stat = StatFs(context.getExternalFilesDir(null)?.absolutePath ?: context.filesDir.absolutePath)
            humanSize(stat.availableBytes)
        }.getOrNull()
    }

    fun triggerDownload() {
        val delay = scheduleDelay
        when {
            singleUrl != null && selectedTab == customTabIndex -> {
                onRunCustomDelayedCommand(singleUrl, commandInput, delay)
            }
            links.size != 1 || singleUrl == null -> {
                onConfirmGeneric(input, defaultQuality, null, null, delay)
            }
            isBili -> {
                val info = biliInfo
                if (info != null) {
                    val qn = selectedBiliQn ?: info.qualities.firstOrNull()?.qn ?: 80
                    onConfirmBilibili(singleUrl, qn.toString(), info, delay)
                } else {
                    onConfirmGeneric(input, defaultQuality, null, null, delay)
                }
            }
            selectedTab == 0 -> {
                val chosen = effectiveItem
                val fallbackSel = chosen?.selector ?: "audio:bestaudio"
                val finalMedia = media?.copy(
                    title = titleInput.ifBlank { media!!.title },
                    uploader = authorInput.ifBlank { media!!.uploader }
                )
                onConfirmGeneric(input, defaultQuality, fallbackSel, finalMedia, delay)
            }
            else -> {
                val chosen = effectiveItem
                val finalMedia = media?.copy(
                    title = titleInput.ifBlank { media!!.title },
                    uploader = authorInput.ifBlank { media!!.uploader }
                )
                onConfirmGeneric(input, chosen?.quality ?: defaultQuality, chosen?.selector, finalMedia, delay)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = {
            Box(
                Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp)).background(MaterialTheme.colorScheme.outlineVariant)
            )
        }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val coverUrl = media?.thumbnailUrl ?: biliInfo?.coverUrl
            val headerTitle = when {
                links.size > 1 -> "批量下载 · ${links.size} 个链接"
                media != null -> media!!.title
                biliInfo != null -> biliInfo!!.title
                probing -> "正在读取媒体信息…"
                else -> "准备下载"
            }
            val headerMeta = scheduleLabel?.let { "定时 · $it" }
                ?: when {
                    media != null -> listOfNotNull(
                        media!!.uploader,
                        media!!.durationSeconds?.let(::durationText)
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    biliInfo != null -> biliInfo!!.uploader ?: "哔哩哔哩"
                    probeError != null -> probeError.orEmpty()
                    else -> "选择格式后下载到本机"
                }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (singleUrl != null) {
                    Box(
                        Modifier.size(88.dp, 62.dp).clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!coverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = coverUrl,
                                contentDescription = headerTitle,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                Icons.Outlined.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerMeta,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (probeError != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    Surface(
                        onClick = { scheduleMenuExpanded = true },
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (scheduleLabel != null) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (scheduleLabel != null) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = "定时下载",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    DropdownMenu(expanded = scheduleMenuExpanded, onDismissRequest = { scheduleMenuExpanded = false }) {
                        DropdownMenuItem(text = { Text("立即下载") }, onClick = {
                            scheduleDelay = null
                            scheduleLabel = null
                            scheduleMenuExpanded = false
                        })
                        SCHEDULE_OPTIONS.forEach { (label, millis) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                scheduleDelay = millis
                                scheduleLabel = label
                                scheduleMenuExpanded = false
                            })
                        }
                    }
                }
            }

            if (links.size > 1 || singleUrl == null) {
                Text(
                    probeError ?: "将按默认画质与当前设置把链接加入下载队列。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                ) {
                    Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        tabs.forEachIndexed { index, title ->
                            SheetSegmentedTab(
                                label = title,
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Column(
                    Modifier.fillMaxWidth().heightIn(max = 390.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedTab == customTabIndex) {
                        OutlinedTextField(
                            value = commandInput,
                            onValueChange = { commandInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("自定义 yt-dlp 命令参数") },
                            placeholder = { Text("--embed-subs --embed-thumbnail --write-info-json") },
                            minLines = 3,
                            shape = RoundedCornerShape(16.dp)
                        )
                        Text("常用模板", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "嵌入字幕" to "--embed-subs --write-subs --sub-langs all",
                                "内嵌封面" to "--embed-thumbnail",
                                "仅提取音频" to "-x --audio-format mp3",
                                "最高画质合并" to "-f bv*+ba/b --merge-output-format mp4"
                            ).forEach { (label, cmd) ->
                                AssistChip(onClick = { commandInput = listOf(commandInput.trim(), cmd).filter { it.isNotBlank() }.joinToString(" ") },
                                    label = { Text(label, fontSize = 12.sp) })
                            }
                        }
                        Text("由内置 yt-dlp 引擎直接执行附加参数；输出文件名与输出目录的安全参数不可覆盖。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("标题") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = authorInput,
                                onValueChange = { authorInput = it },
                                modifier = Modifier.weight(0.55f),
                                label = { Text("作者") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp)
                            )
                            var containerMenu by remember { mutableStateOf(false) }
                            Box(Modifier.weight(0.45f)) {
                                OutlinedTextField(
                                    value = if (isBili) "原生" else container,
                                    onValueChange = {},
                                    readOnly = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("容器") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    trailingIcon = if (isBili) null else {
                                        {
                                            TextButton(onClick = { containerMenu = true }, contentPadding = PaddingValues(0.dp)) { Text("▾") }
                                        }
                                    }
                                )
                                DropdownMenu(expanded = containerMenu && !isBili, onDismissRequest = { containerMenu = false }) {
                                    containerOptions.forEach { ext ->
                                        DropdownMenuItem(text = { Text(ext.uppercase()) }, onClick = {
                                            container = ext
                                            containerMenu = false
                                        })
                                    }
                                }
                            }
                        }

                        Text(if (selectedTab == 0 && !isBili) "音频质量" else "视频画质",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))

                        if (isBili) {
                            if (biliInfo == null) {
                                if (probing) LinearProgressIndicator(Modifier.fillMaxWidth())
                                probeError?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
                            } else {
                                biliInfo!!.qualities.forEach { q ->
                                    FormatOptionCard(
                                        item = SheetFormatItem(
                                            key = q.qn.toString(),
                                            badge = q.label,
                                            note = q.label,
                                            formatId = q.qn.toString(),
                                            audioTag = "原生合并",
                                            codecTag = "B站",
                                            sizeText = if (q.needLogin) "需登录" else "可用",
                                            bitrateText = null,
                                            quality = q.qn.toString(),
                                            selector = null,
                                            containerTag = "bili"
                                        ),
                                        selected = selectedBiliQn == q.qn,
                                        onClick = { selectedBiliQn = q.qn }
                                    )
                                }
                            }
                        } else if (formatItems.isNotEmpty()) {
                            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 230.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(formatItems, key = { it.key }) { item ->
                                    val isSelected = item.key == effectiveItem?.key
                                    FormatOptionCard(
                                        item = item,
                                        selected = isSelected,
                                        onClick = {
                                            selectedFormatKey = item.key
                                            item.selector?.let { sel ->
                                                if (!sel.startsWith("audio:")) {
                                                    val ext = videoChoices.firstOrNull { it.selector == sel }?.primaryFormat?.extension
                                                    if (ext != null) container = ext
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        } else {
                            if (probing) LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(
                                if (probeError != null) "$probeError（点击右上角下载仍可按默认配置入队）" else "暂无细分格式数据，点右上角下载将自动选择最佳格式。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = saveDir,
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("保存目录") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp)
                        )
                        freeSpace?.let {
                            Text("剩余可用空间：$it", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp))
                        }
                        OutlinedButton(
                            onClick = { onOpenAdvanced(input) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("分P / 更多封装与后期设置", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(6.dp))
                            Text("→")
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            scheduleLabel?.let { label ->
                Text(
                    "已设置定时：$label",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            PrimaryButton(
                text = when {
                    singleUrl != null && selectedTab == customTabIndex -> "运行命令"
                    links.size > 1 -> "加入下载队列"
                    else -> if (scheduleDelay != null) "定时下载" else "开始下载"
                },
                onClick = { triggerDownload() },
                enabled = !(selectedTab == customTabIndex && singleUrl == null),
                icon = { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.weight(1f).clickable {
                            clipboard.setText(androidx.compose.ui.text.AnnotatedString(singleUrl ?: input))
                            Toast.makeText(context, "已复制链接", Toast.LENGTH_SHORT).show()
                        }.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            singleUrl ?: input,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IconButton(
                        onClick = { runCatching { (singleUrl ?: input).let { uriHandler.openUri(it) } } },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = "浏览器打开链接",
                            modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSegmentedTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSurface else androidx.compose.ui.graphics.Color.Transparent,
        label = "sheet-tab-container"
    )
    val content by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "sheet-tab-content"
    )
    Surface(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(14.dp),
        color = container,
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = content)
        }
    }
}

@Composable
private fun FormatOptionCard(item: SheetFormatItem, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                Modifier.size(56.dp, 44.dp).clip(RoundedCornerShape(13.dp)).background(
                    if (selected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    item.badge,
                    color = if (selected) MaterialTheme.colorScheme.surface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        item.note,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "id " + item.formatId,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ColorTag(item.audioTag)
                    ColorTag(item.codecTag)
                    ColorTag(item.sizeText)
                    item.bitrateText?.let { ColorTag(it) }
                }
            }
            Surface(
                modifier = Modifier.size(26.dp),
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                border = if (selected) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                if (selected) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = "已选择",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorTag(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun humanSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
    bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

private fun durationText(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m >= 60) "%d:%02d:%02d".format(m / 60, m % 60, s) else "%02d:%02d".format(m, s)
}

private fun FilePathLabel(path: String): String = path
