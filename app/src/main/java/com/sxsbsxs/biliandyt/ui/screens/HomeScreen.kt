package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val recent = remember(recentTasks) { recentTasks.sortedByDescending { it.updatedAt }.take(5) }
    val activeCount = remember(recentTasks) {
        recentTasks.count { it.status !in setOf(DownloadStatus.COMPLETED, DownloadStatus.CANCELLED) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("新建下载", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "粘贴链接、分享内容，或输入媒体名称进行搜索。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(34.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Download, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(19.dp))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("媒体链接", style = MaterialTheme.typography.titleMedium)
                            Text("支持多个链接、分享文本和搜索词",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (url.isNotBlank()) {
                            IconButton(onClick = { onUrlChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "清空输入")
                            }
                        }
                    }
                    OutlinedTextField(
                        value = url,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp, max = 176.dp),
                        placeholder = { Text("粘贴一个或多个媒体链接\n也可以输入标题或关键词") },
                        minLines = 3,
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = MaterialTheme.shapes.large,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                        )
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = pasteFromClipboard,
                            modifier = Modifier.weight(1f).height(48.dp),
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
                            modifier = Modifier.weight(1.35f).height(48.dp),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Icon(if (links.isEmpty()) Icons.Outlined.Search else Icons.Outlined.Download, contentDescription = null)
                            Spacer(Modifier.width(7.dp))
                            Text(if (links.isEmpty()) "搜索媒体" else "解析媒体")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = if (url.isBlank()) MaterialTheme.colorScheme.surfaceVariant
                            else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                when {
                                    url.isBlank() -> "等待输入"
                                    links.size > 1 -> "识别到 " + links.size + " 条链接"
                                    links.size == 1 -> "已识别 1 条链接"
                                    else -> "将按关键词搜索"
                                },
                                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (url.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text("自动识别媒体来源", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("最近任务", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (recentTasks.isEmpty()) "新建的任务会显示在这里"
                        else activeCount.toString() + " 个未完成 · 最近更新",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (recentTasks.isNotEmpty()) TextButton(onClick = onShowDownloads) { Text("全部任务") }
            }
        }
        if (recent.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(58.dp),
                            shape = RoundedCornerShape(19.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Download, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(28.dp))
                            }
                        }
                        Text("还没有下载任务", style = MaterialTheme.typography.titleMedium)
                        Text("添加链接并完成解析后，任务状态会在这里更新。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = pasteFromClipboard, shape = MaterialTheme.shapes.large) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("粘贴剪贴板内容")
                        }
                    }
                }
            }
        } else {
            items(recent, key = { it.id }) { task ->
                val active = task.status in setOf(
                    DownloadStatus.PENDING, DownloadStatus.FETCHING_INFO, DownloadStatus.READY,
                    DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED,
                    DownloadStatus.MERGING
                )
                Surface(
                    onClick = onShowDownloads,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!task.coverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = task.coverUrl, contentDescription = task.title,
                                modifier = Modifier.size(82.dp, 56.dp),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            Surface(Modifier.size(82.dp, 56.dp), shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Download, contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl,
                                style = MaterialTheme.typography.titleSmall, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            Text(homeStatusText(task.status), style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    task.status == DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                                    task.status == DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                })
                            if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.MERGING) {
                                LinearProgressIndicator(
                                    progress = { (task.progress / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(4.dp)
                                )
                            }
                        }
                        if (active && task.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.MERGING)) {
                            Text(task.progress.toInt().toString() + "%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    }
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
