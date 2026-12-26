package com.sxsbsxs.biliandyt.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.engine.bilibili.BiliLinkParser
import com.sxsbsxs.biliandyt.ui.components.EditorialSectionHeader
import com.sxsbsxs.biliandyt.ui.components.InkActionButton
import com.sxsbsxs.biliandyt.ui.components.InkPanel
import com.sxsbsxs.biliandyt.ui.components.InkQuietButton
import com.sxsbsxs.biliandyt.ui.components.StudioEyebrow
import com.sxsbsxs.biliandyt.ui.theme.EditorialEyebrowStyle
import com.sxsbsxs.biliandyt.ui.theme.Ink
import com.sxsbsxs.biliandyt.ui.theme.InkBlue
import com.sxsbsxs.biliandyt.ui.theme.InkLine
import com.sxsbsxs.biliandyt.ui.theme.InkMuted
import com.sxsbsxs.biliandyt.ui.theme.InkRaised
import com.sxsbsxs.biliandyt.ui.theme.InkText
import com.sxsbsxs.biliandyt.ui.theme.LocalDownloadColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI

@Composable
fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    onAdd: () -> Unit,
    recentTasks: List<DownloadTask>,
    onShowDownloads: () -> Unit,
    quickDownload: Boolean = false,
    onQuickDownloadChange: (Boolean) -> Unit = {},
    recentQueries: List<String> = emptyList(),
    onQuickVideo: (String) -> Unit = {},
    onQuickAudio: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }

    val pasteFromClipboard = {
        val latest = runCatching { clipboard.getText()?.text }.getOrNull().orEmpty()
        if (latest.isBlank()) Toast.makeText(context, "剪贴板没有可粘贴的文本", Toast.LENGTH_SHORT).show()
        else onUrlChange(latest)
    }
    val clipboardText = remember { runCatching { clipboard.getText()?.text }.getOrNull().orEmpty() }
    val checkClipboardPref = remember {
        context.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE)
            .getBoolean("check_clipboard", true)
    }
    val clipboardUrl = remember(clipboardText, url, checkClipboardPref) {
        if (!checkClipboardPref) null else clipboardText
            .takeIf { it.isNotBlank() && it.trim() != url.trim() }
            ?.let { text -> runCatching { LinkInputParser.extractUrls(text).firstOrNull() }.getOrNull() }
    }
    val importTextLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                            reader.readText().take(200_000)
                        }
                    }.getOrNull()
                }
                if (!text.isNullOrBlank()) onUrlChange(text)
            }
        }
    }
    val links = remember(url) { runCatching { LinkInputParser.extractUrls(url) }.getOrDefault(emptyList()) }
    val singleLink = links.singleOrNull()
    val recent = remember(recentTasks) { recentTasks.sortedByDescending { it.updatedAt }.take(6) }
    val singleIsBili = remember(singleLink) {
        singleLink != null && runCatching { BiliLinkParser.isBilibiliUrl(singleLink) }.getOrDefault(false)
    }
    val matchedTask = remember(singleLink, recentTasks) {
        singleLink?.let { link -> recentTasks.firstOrNull { it.sourceUrl == link || it.normalizedUrl == link } }
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    MaterialTheme.colorScheme.background,
                    MaterialTheme.colorScheme.background
                )
            )
        )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                InkPanel(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().animateContentSize().padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                                    .background(InkText.copy(alpha = 0.09f))
                                    .border(1.dp, InkLine, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Download, contentDescription = null,
                                    tint = InkText, modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    "媒体下载器",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkText
                                )
                                Text(
                                    "PRIVATE MEDIA STUDIO",
                                    style = EditorialEyebrowStyle,
                                    color = InkMuted
                                )
                            }
                            Row(
                                Modifier.clip(RoundedCornerShape(999.dp))
                                    .background(InkText.copy(alpha = 0.07f))
                                    .border(1.dp, InkLine.copy(alpha = 0.8f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    Modifier.size(6.dp).clip(CircleShape).background(
                                        MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                                Text(
                                    "本地引擎",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkText
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Box {
                                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(40.dp)) {
                                    Icon(
                                        Icons.Outlined.MoreVert,
                                        contentDescription = "更多输入选项",
                                        tint = InkText
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (quickDownload) "关闭快速下载" else "开启快速下载（跳过确认）") },
                                        onClick = { menuExpanded = false; onQuickDownloadChange(!quickDownload) }
                                    )
                                    if (url.isNotBlank()) DropdownMenuItem(
                                        text = { Text("清空输入") },
                                        onClick = { menuExpanded = false; onUrlChange("") }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "把喜欢的内容，\n留在本地。",
                                style = MaterialTheme.typography.displaySmall,
                                color = InkText
                            )
                            Text(
                                "粘贴链接或整段分享文本，解析后自由选择格式。\n支持单个或多个链接，全部处理都在本机完成。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkMuted
                            )
                        }

                        OutlinedTextField(
                            value = url,
                            onValueChange = onUrlChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("粘贴视频、音乐或分享文本…") },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Link, contentDescription = null,
                                    tint = InkBlue, modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (url.isNotBlank()) {
                                    IconButton(onClick = { onUrlChange("") }) {
                                        Icon(
                                            Icons.Outlined.Close, contentDescription = "清空输入",
                                            tint = InkMuted, modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            },
                            minLines = 2,
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            shape = RoundedCornerShape(18.dp),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkText),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = InkText,
                                unfocusedTextColor = InkText,
                                focusedContainerColor = Color(0xFF080C12),
                                unfocusedContainerColor = Color(0xFF080C12),
                                disabledContainerColor = Color(0xFF080C12),
                                cursorColor = InkBlue,
                                focusedBorderColor = InkBlue,
                                unfocusedBorderColor = InkLine,
                                focusedPlaceholderColor = InkMuted.copy(alpha = 0.72f),
                                unfocusedPlaceholderColor = InkMuted.copy(alpha = 0.72f),
                                focusedLeadingIconColor = InkBlue,
                                unfocusedLeadingIconColor = InkBlue,
                                focusedTrailingIconColor = InkMuted,
                                unfocusedTrailingIconColor = InkMuted
                            )
                        )

                        when {
                            links.size > 1 -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(InkBlue))
                                Text(
                                    "已识别 ${links.size} 条链接",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkBlue
                                )
                            }
                            singleLink != null -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(InkBlue))
                                Text(
                                    "已识别 1 条链接 · ${if (singleIsBili) "哔哩哔哩" else hostOf(singleLink)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = clipboardUrl != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            clipboardUrl?.let { detected ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = InkRaised.copy(alpha = 0.82f),
                                    border = BorderStroke(1.dp, InkLine)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 13.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.ContentPaste,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = InkBlue
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                "剪贴板中有链接",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = InkText
                                            )
                                            Text(
                                                hostOf(detected),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TextButton(onClick = { onUrlChange(detected) }) {
                                            Text("填入", color = InkBlue, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }

                        if (singleLink != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = InkRaised.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, InkLine)
                            ) {
                                Column(
                                    Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(11.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                                    ) {
                                        MediaThumbnail(
                                            coverUrl = matchedTask?.coverUrl,
                                            title = matchedTask?.title ?: singleLink,
                                            size = Modifier.size(72.dp, 50.dp)
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                matchedTask?.title?.takeIf { it.isNotBlank() }
                                                    ?: if (singleIsBili) "哔哩哔哩链接" else "已识别媒体链接",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = InkText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                listOfNotNull(
                                                    matchedTask?.uploader?.takeIf { it.isNotBlank() },
                                                    hostOf(singleLink)
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        InkQuietButton(
                                            text = "选择格式",
                                            onClick = { onQuickVideo(singleLink) },
                                            icon = Icons.Outlined.Videocam,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!singleIsBili) {
                                            InkQuietButton(
                                                text = "仅音频",
                                                onClick = { onQuickAudio(singleLink) },
                                                icon = Icons.Outlined.MusicNote,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InkQuietButton(
                                text = "粘贴",
                                onClick = pasteFromClipboard,
                                icon = Icons.Outlined.ContentPaste,
                                modifier = Modifier.weight(1f)
                            )
                            InkQuietButton(
                                text = "导入文本",
                                onClick = { importTextLauncher.launch(arrayOf("text/plain", "*/*")) },
                                icon = Icons.Outlined.FileOpen,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        InkActionButton(
                            text = if (links.isNotEmpty()) "解析链接并选择格式" else "搜索并解析",
                            onClick = onAdd,
                            enabled = url.isNotBlank(),
                            icon = Icons.Outlined.Search,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = InkMuted
                            )
                            Text(
                                "本机解析 · 无广告 · 无遥测",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        }
                    }
                }
            }

            if (recentQueries.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorialSectionHeader(
                            title = "最近使用",
                            eyebrow = "RECENT"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(recentQueries.take(8)) { query ->
                                Surface(
                                    onClick = { onUrlChange(query) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            query,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (recent.isNotEmpty()) {
                item {
                    EditorialSectionHeader(
                        title = "最近任务",
                        eyebrow = "LIBRARY",
                        actionText = "全部记录",
                        onAction = onShowDownloads
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(recent, key = { it.id }) { task ->
                            RecentMediaCard(task = task, onClick = onShowDownloads)
                        }
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorialSectionHeader(title = "为本地而设计", eyebrow = "WHY IT FEELS DIFFERENT")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioPromise(
                                icon = Icons.Outlined.Download,
                                title = "自由格式",
                                detail = "画质、音轨与封装",
                                modifier = Modifier.weight(1f)
                            )
                            StudioPromise(
                                icon = Icons.Outlined.Shield,
                                title = "隐私优先",
                                detail = "无广告与遥测",
                                modifier = Modifier.weight(1f)
                            )
                            StudioPromise(
                                icon = Icons.Outlined.Schedule,
                                title = "自动追更",
                                detail = "订阅频道与队列",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioPromise(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.padding(horizontal = 11.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    detail, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun MediaThumbnail(
    coverUrl: String?,
    title: String,
    size: Modifier = Modifier
) {
    if (!coverUrl.isNullOrBlank()) {
        AsyncImage(
            model = coverUrl,
            contentDescription = title,
            modifier = size.clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = size
                .clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun RecentMediaCard(task: DownloadTask, onClick: () -> Unit) {
    val statusColor = recentStatusColor(task.status)
    Surface(
        onClick = onClick,
        modifier = Modifier.width(232.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(122.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
                if (!task.coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = task.coverUrl,
                        contentDescription = task.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Download, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF0D1117).copy(alpha = 0.82f),
                    contentColor = Color.White
                ) {
                    Row(
                        Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(statusColor))
                        Text(
                            recentStatusText(task),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
            Column(
                Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    task.title?.takeIf { it.isNotBlank() } ?: task.sourceUrl,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    minLines = 2
                )
                Text(
                    listOfNotNull(
                        task.uploader?.takeIf { it.isNotBlank() },
                        task.quality?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ").ifBlank { "本地任务" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun recentStatusText(task: DownloadTask): String = when (task.status) {
    DownloadStatus.COMPLETED -> "已完成"
    DownloadStatus.DOWNLOADING -> "${task.progress.toInt()}%"
    DownloadStatus.MERGING -> "正在封装 ${task.progress.toInt()}%"
    DownloadStatus.FETCHING_INFO -> "正在解析"
    DownloadStatus.QUEUED -> "队列中"
    DownloadStatus.PENDING, DownloadStatus.READY -> "等待开始"
    DownloadStatus.PAUSED -> "已暂停"
    DownloadStatus.FAILED -> "下载失败"
    DownloadStatus.CANCELLED -> "已取消"
}

@Composable
private fun recentStatusColor(status: DownloadStatus) = when (status) {
    DownloadStatus.COMPLETED -> LocalDownloadColors.current.success
    DownloadStatus.FAILED -> LocalDownloadColors.current.error
    DownloadStatus.PAUSED, DownloadStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.primary
}

private fun hostOf(link: String): String = runCatching {
    URI(link).host?.removePrefix("www.") ?: link
}.getOrDefault(link)
