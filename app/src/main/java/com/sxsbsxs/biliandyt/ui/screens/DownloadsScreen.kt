package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.SourceType
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onOpen: (DownloadTask) -> Unit,
    onShare: (DownloadTask) -> Unit,
    onDeleteFile: (String) -> Unit,
    onRemoveRecord: (String) -> Unit,
    onGoHome: () -> Unit = {}
) {
    var section by remember { mutableStateOf("进行中") }
    var sourceFilter by remember { mutableStateOf("全部") }
    var searchQuery by remember { mutableStateOf("") }
    val filteredTasks = tasks.filter { task ->
        val sourceMatches = when (sourceFilter) {
            "B站" -> task.sourceType == SourceType.BILIBILI
            "YouTube" -> task.sourceType == SourceType.YOUTUBE
            else -> true
        }
        sourceMatches && (searchQuery.isBlank() || listOfNotNull(task.title, task.sourceUrl).any { it.contains(searchQuery.trim(), ignoreCase = true) })
    }
    val active = filteredTasks.filter {
        it.status !in setOf(DownloadStatus.COMPLETED, DownloadStatus.CANCELLED)
    }.sortedByDescending { it.updatedAt }
    val completed = filteredTasks.filter { it.status == DownloadStatus.COMPLETED }
        .sortedByDescending { it.updatedAt }
    val visibleCompleted = completed

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("下载", style = MaterialTheme.typography.headlineMedium)
                }
                if (section == "进行中" && active.any { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = onPauseAll,
                            enabled = active.any {
                                it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)
                            }
                        ) { Text("全部暂停") }
                        TextButton(
                            onClick = onResumeAll,
                            enabled = active.any { it.status == DownloadStatus.PAUSED }
                        ) { Text("全部继续") }
                    }
                }
            }
        }
        item {
            OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("搜索下载任务") }, leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) }, shape = MaterialTheme.shapes.medium)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("全部", "B站", "YouTube").forEach { source ->
                    FilterChip(selected = sourceFilter == source, onClick = { sourceFilter = source }, label = { Text(source) })
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = section == "进行中",
                    onClick = { section = "进行中" },
                    label = { Text("进行中 · ${active.size}") }
                )
                FilterChip(
                    selected = section == "已完成",
                    onClick = { section = "已完成" },
                    label = { Text("已完成 · ${completed.size}") }
                )
            }
        }

        if (section == "进行中") {
            if (active.isEmpty()) {
                item { EmptyState("暂无进行中的任务", "从首页粘贴视频链接，解析后即可加入下载。", "去粘贴链接", onGoHome) }
            } else {
                items(active, key = { it.id }) { task ->
                    DownloadQueueItem(
                        task,
                        onPause = if (task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)) {
                            { onPause(task.id) }
                        } else null,
                        onResume = if (task.status == DownloadStatus.PAUSED) {
                            { onResume(task.id) }
                        } else null,
                        onRetry = if (task.status == DownloadStatus.FAILED) {
                            { onRetry(task.id) }
                        } else null,
                        onCancel = if (task.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED)) {
                            { onCancel(task.id) }
                        } else null,
                        onDelete = { onDelete(task.id) }
                    )
                }
            }
        } else {
            if (visibleCompleted.isEmpty()) {
                item { EmptyState("还没有已完成的视频", "下载完成的文件会自动归档在这里。", "去粘贴链接", onGoHome) }
            } else {
                items(visibleCompleted, key = { it.id }) { task ->
                    var confirm by remember(task.id) { mutableStateOf(false) }
                    var deleteFile by remember(task.id) { mutableStateOf(false) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DownloadQueueItem(task)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
                        ) {
                            TextButton(
                                onClick = { onOpen(task) },
                                enabled = !task.outputPath.isNullOrBlank()
                            ) { Text("打开") }
                            TextButton(
                                onClick = { onShare(task) },
                                enabled = !task.outputPath.isNullOrBlank()
                            ) { Text("分享") }
                            TextButton(onClick = { deleteFile = false; confirm = true }) {
                                Text("移除记录")
                            }
                            TextButton(onClick = { deleteFile = true; confirm = true }) {
                                Text("删除文件")
                            }
                        }
                    }
                    if (confirm) {
                        AlertDialog(
                            onDismissRequest = { confirm = false },
                            title = { Text(if (deleteFile) "删除下载文件？" else "移除任务记录？") },
                            text = {
                                Text(
                                    if (deleteFile) "将删除设备中的视频文件和对应任务记录。此操作不可撤销。"
                                    else "只移除应用中的记录，保留已经下载的视频文件。"
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirm = false
                                    if (deleteFile) onDeleteFile(task.id) else onRemoveRecord(task.id)
                                }) { Text("确认") }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirm = false }) { Text("取消") }
                            }
                        )
                    }
                }
            }
        }
    }
}
