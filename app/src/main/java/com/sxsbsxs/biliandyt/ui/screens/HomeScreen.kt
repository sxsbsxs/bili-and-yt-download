package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.ui.theme.Dimens

@Composable
fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    onAdd: () -> Unit,
    recentTasks: List<DownloadTask>,
    onShowDownloads: () -> Unit
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val clipboardText = clipboard.getText()?.text.orEmpty()
    val links = remember(url) {
        runCatching { LinkInputParser.extractUrls(url) }.getOrDefault(emptyList())
    }
    val recent = remember(recentTasks) {
        recentTasks.sortedByDescending { it.updatedAt }.take(3)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Dimens.pageHorizontal, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("粘贴媒体链接", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "支持单条链接、分享文本和批量网址。",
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
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = onUrlChange,
                            modifier = Modifier.weight(1f).heightIn(min = 68.dp),
                            placeholder = { Text("粘贴视频网址或分享内容") },
                            minLines = 2,
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            shape = MaterialTheme.shapes.large,
                            trailingIcon = {
                                if (url.isNotEmpty()) {
                                    IconButton(onClick = { onUrlChange("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "清空链接")
                                    }
                                }
                            }
                        )
                        Button(
                            onClick = onAdd,
                            enabled = links.isNotEmpty(),
                            modifier = Modifier.width(84.dp).height(56.dp),
                            shape = MaterialTheme.shapes.large,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.Download, contentDescription = null)
                                Text("解析", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (clipboardText.isNotBlank()) onUrlChange(clipboardText) },
                            enabled = clipboardText.isNotBlank(),
                            modifier = Modifier.height(42.dp),
                            shape = MaterialTheme.shapes.large,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("粘贴")
                        }
                        Text(
                            if (links.isEmpty()) "链接会在解析前自动识别" else "已识别 ${links.size} 条链接",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("最近任务", style = MaterialTheme.typography.titleLarge)
                if (recent.isNotEmpty()) TextButton(onClick = onShowDownloads) { Text("查看全部") }
            }
        }
        if (recent.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp, horizontal = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("还没有下载任务", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "粘贴链接并解析，下载记录会显示在这里。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { if (clipboardText.isNotBlank()) onUrlChange(clipboardText) },
                            enabled = clipboardText.isNotBlank(),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("从剪贴板粘贴")
                        }
                    }
                }
            }
        } else {
            items(recent.size) { index ->
                val task = recent[index]
                val status = when (task.status) {
                    DownloadStatus.COMPLETED -> "已完成"
                    DownloadStatus.FAILED -> "失败"
                    DownloadStatus.PAUSED -> "已暂停"
                    DownloadStatus.DOWNLOADING -> "下载中"
                    DownloadStatus.MERGING -> "正在封装"
                    DownloadStatus.QUEUED, DownloadStatus.READY, DownloadStatus.PENDING -> "排队中"
                    DownloadStatus.FETCHING_INFO -> "正在解析"
                    DownloadStatus.CANCELLED -> "已取消"
                }
                Surface(
                    onClick = onShowDownloads,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Download,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (task.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.MERGING) {
                            Text(
                                "${task.progress.toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
