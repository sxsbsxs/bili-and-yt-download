package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

private enum class DownloadSection { ACTIVE, COMPLETED }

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
    onGoHome: () -> Unit,
    onOpenUpdateSettings: () -> Unit
) {
    var section by remember { mutableStateOf(DownloadSection.ACTIVE) }
    var query by remember { mutableStateOf("") }
    val activeAll = remember(tasks) {
        tasks.filter { it.status !in setOf(DownloadStatus.COMPLETED, DownloadStatus.CANCELLED) }
            .sortedByDescending { it.updatedAt }
    }
    val completedAll = remember(tasks) {
        tasks.filter { it.status == DownloadStatus.COMPLETED }
            .sortedByDescending { it.updatedAt }
    }
    val matches: (DownloadTask) -> Boolean = { task ->
        query.isBlank() || listOfNotNull(task.title, task.uploader, task.sourceUrl, task.errorMessage)
            .any { it.contains(query.trim(), ignoreCase = true) }
    }
    val active = activeAll.filter(matches)
    val completed = completedAll.filter(matches)
    val canPause = activeAll.any { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }
    val canResume = activeAll.any { it.status == DownloadStatus.PAUSED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("下载", style = MaterialTheme.typography.headlineMedium)
                if (section == DownloadSection.ACTIVE && (canPause || canResume)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (canPause) TextButton(onClick = onPauseAll) { Text("全部暂停") }
                        if (canResume) TextButton(onClick = onResumeAll) { Text("全部继续") }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("搜索标题、作者或链接") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("清除") }
                },
                shape = MaterialTheme.shapes.large
            )
        }
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = section == DownloadSection.ACTIVE,
                    onClick = { section = DownloadSection.ACTIVE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) { Text("进行中  ${activeAll.size}") }
                SegmentedButton(
                    selected = section == DownloadSection.COMPLETED,
                    onClick = { section = DownloadSection.COMPLETED },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) { Text("已完成  ${completedAll.size}") }
            }
        }
        if (section == DownloadSection.ACTIVE) {
            if (active.isEmpty()) {
                item {
                    Box(Modifier.fillParentMaxHeight(0.68f), contentAlignment = Alignment.Center) {
                        if (activeAll.isEmpty() && query.isBlank()) {
                            EmptyState("暂无下载任务", "粘贴链接并解析后，任务会显示在这里。", "去粘贴链接", onGoHome)
                        } else {
                            EmptyState("没有匹配的任务", "检查关键词，或切换到已完成记录。")
                        }
                    }
                }
            } else {
                items(active, key = { it.id }) { task ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DownloadQueueItem(
                            task,
                            onPause = if (task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)) ({ onPause(task.id) }) else null,
                            onResume = if (task.status == DownloadStatus.PAUSED) ({ onResume(task.id) }) else null,
                            onRetry = if (task.status == DownloadStatus.FAILED) ({ onRetry(task.id) }) else null,
                            onCancel = if (task.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED)) ({ onCancel(task.id) }) else null,
                            onDelete = { onDelete(task.id) }
                        )
                        if (task.status == DownloadStatus.FAILED && task.errorCode == "YOUTUBE_PLAYER_URL") {
                            OutlinedButton(onClick = onOpenUpdateSettings, modifier = Modifier.fillMaxWidth()) {
                                Text("检查解析组件更新")
                            }
                        }
                    }
                }
            }
        } else {
            if (completed.isEmpty()) {
                item {
                    Box(Modifier.fillParentMaxHeight(0.68f), contentAlignment = Alignment.Center) {
                        EmptyState(
                            if (completedAll.isEmpty()) "还没有已完成的下载" else "没有匹配的记录",
                            if (completedAll.isEmpty()) "下载完成的媒体会自动归档在这里。" else "尝试更换搜索关键词。"
                        )
                    }
                }
            } else {
                items(completed, key = { it.id }) { task ->
                    var confirm by remember(task.id) { mutableStateOf(false) }
                    var deleteFile by remember(task.id) { mutableStateOf(false) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DownloadQueueItem(task)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
                        ) {
                            TextButton(onClick = { onOpen(task) }, enabled = !task.outputPath.isNullOrBlank()) { Text("打开") }
                            TextButton(onClick = { onShare(task) }, enabled = !task.outputPath.isNullOrBlank()) { Text("分享") }
                            TextButton(onClick = { deleteFile = false; confirm = true }) { Text("移除记录") }
                            TextButton(onClick = { deleteFile = true; confirm = true }) { Text("删除文件") }
                        }
                    }
                    if (confirm) {
                        AlertDialog(
                            onDismissRequest = { confirm = false },
                            title = { Text(if (deleteFile) "删除下载文件？" else "移除任务记录？") },
                            text = {
                                Text(
                                    if (deleteFile) "将删除设备中的媒体文件和对应任务记录。此操作不可撤销。"
                                    else "只移除应用中的记录，已下载的文件会保留。"
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirm = false
                                    if (deleteFile) onDeleteFile(task.id) else onRemoveRecord(task.id)
                                }) { Text("确认") }
                            },
                            dismissButton = { TextButton(onClick = { confirm = false }) { Text("取消") } }
                        )
                    }
                }
            }
        }
    }
}
