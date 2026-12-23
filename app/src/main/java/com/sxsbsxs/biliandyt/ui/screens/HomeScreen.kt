package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.engine.LinkInputParser

@Composable
fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    onAdd: () -> Unit,
    recentTasks: List<DownloadTask>,
    onShowDownloads: () -> Unit
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val pasteFromClipboard = {
        val latest = clipboard.getText()?.text.orEmpty()
        if (latest.isBlank()) {
            android.widget.Toast.makeText(context, "剪贴板没有可粘贴的文本", android.widget.Toast.LENGTH_SHORT).show()
        } else onUrlChange(latest)
    }
    val links = remember(url) {
        runCatching { LinkInputParser.extractUrls(url) }.getOrDefault(emptyList())
    }
    val recent = remember(recentTasks) { recentTasks.sortedByDescending { it.updatedAt }.take(6) }
    val activeCount = remember(recentTasks) {
        recentTasks.count {
            it.status in setOf(
                DownloadStatus.PENDING, DownloadStatus.FETCHING_INFO, DownloadStatus.READY,
                DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED,
                DownloadStatus.MERGING
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("新建下载", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "粘贴媒体链接，解析后再决定下载内容。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Link, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("媒体来源", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (url.isNotBlank()) {
                                IconButton(onClick = { onUrlChange("") }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Outlined.Close, contentDescription = "清空输入")
                                }
                            }
                        }
                        OutlinedTextField(
                            value = url,
                            onValueChange = onUrlChange,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 92.dp, max = 160.dp),
                            placeholder = { Text("在此粘贴一个或多个链接，也可以粘贴分享文本或输入搜索词。") },
                            minLines = 3,
                            maxLines = 5,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            shape = MaterialTheme.shapes.large,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f)
                            )
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = pasteFromClipboard,
                                modifier = Modifier.weight(0.9f).height(50.dp),
                                shape = MaterialTheme.shapes.large,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Icon(Icons.Outlined.ContentPaste, contentDescription = null)
                                Spacer(Modifier.width(7.dp))
                                Text("粘贴")
                            }
                            Button(
                                onClick = onAdd,
                                enabled = url.isNotBlank(),
                                modifier = Modifier.weight(1.5f).height(50.dp),
                                shape = MaterialTheme.shapes.large
                            ) {
                                Icon(if (links.isEmpty()) Icons.Outlined.Search else Icons.Outlined.Download, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (links.isEmpty()) "搜索媒体" else "解析链接")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                when {
                                    url.isBlank() -> "等待输入"
                                    links.size > 1 -> "已识别 ${links.size} 条链接"
                                    links.size == 1 -> "已识别 1 条链接"
                                    else -> "将按关键词搜索"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (url.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.weight(1f))
                            Text("多链接 · 分享文本 · 搜索", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("最近活动", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (recentTasks.isEmpty()) "完成解析并加入队列后，任务会显示在这里。"
                        else "${activeCount} 个未完成任务 · 最近更新",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (recentTasks.isNotEmpty()) TextButton(onClick = onShowDownloads) { Text("查看全部") }
            }
        }
        if (recent.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(Modifier.size(64.dp), shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Download, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(29.dp))
                        }
                    }
                    Text("还没有下载记录", style = MaterialTheme.typography.titleMedium)
                    Text("先添加媒体链接，解析结果确认后才会创建下载任务。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = pasteFromClipboard, shape = MaterialTheme.shapes.large) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = null)
                        Spacer(Modifier.width(7.dp))
                        Text("粘贴剪贴板内容")
                    }
                }
            }
        } else {
            items(recent, key = { it.id }) { task ->
                val statusColor = when (task.status) {
                    DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                    DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                    DownloadStatus.PAUSED -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column {
                    Surface(
                        onClick = onShowDownloads,
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Row(
                            Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!task.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = task.coverUrl, contentDescription = task.title,
                                    modifier = Modifier.size(92.dp, 62.dp), contentScale = ContentScale.Crop
                                )
                            } else {
                                Surface(Modifier.size(92.dp, 62.dp), shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Outlined.Download, contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl,
                                    style = MaterialTheme.typography.titleSmall, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(homeStatusText(task.status), style = MaterialTheme.typography.labelSmall,
                                    color = statusColor)
                                if (task.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.MERGING)) {
                                    LinearProgressIndicator(
                                        progress = { (task.progress / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(4.dp)
                                    )
                                }
                            }
                            if (task.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.MERGING)) {
                                Text("${task.progress.toInt()}%", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                }
            }
        }
    }
}

private fun homeStatusText(status: DownloadStatus): String = when (status) {
    DownloadStatus.PENDING -> "等待处理"
    DownloadStatus.FETCHING_INFO -> "正在解析"
    DownloadStatus.READY, DownloadStatus.QUEUED -> "等待下载"
    DownloadStatus.DOWNLOADING -> "下载中"
    DownloadStatus.PAUSED -> "已暂停"
    DownloadStatus.MERGING -> "正在封装"
    DownloadStatus.COMPLETED -> "已完成"
    DownloadStatus.FAILED -> "下载失败"
    DownloadStatus.CANCELLED -> "已取消"
}
