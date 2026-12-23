package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

private enum class DownloadSection(val label: String) {
    ACTIVE("进行中"), QUEUED("队列"), COMPLETED("已完成"), FAILED("失败"), CANCELLED("已取消")
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var selectedTask by remember { mutableStateOf<DownloadTask?>(null) }

    val activeStatuses = setOf(
        DownloadStatus.FETCHING_INFO, DownloadStatus.DOWNLOADING,
        DownloadStatus.MERGING, DownloadStatus.PAUSED
    )
    val queuedStatuses = setOf(DownloadStatus.PENDING, DownloadStatus.READY, DownloadStatus.QUEUED)
    val active = tasks.filter { it.status in activeStatuses }.sortedByDescending { it.updatedAt }
    val queued = tasks.filter { it.status in queuedStatuses }.sortedByDescending { it.updatedAt }
    val completed = tasks.filter { it.status == DownloadStatus.COMPLETED }.sortedByDescending { it.updatedAt }
    val failed = tasks.filter { it.status == DownloadStatus.FAILED }.sortedByDescending { it.updatedAt }
    val cancelled = tasks.filter { it.status == DownloadStatus.CANCELLED }.sortedByDescending { it.updatedAt }
    val current = when (section) {
        DownloadSection.ACTIVE -> active
        DownloadSection.QUEUED -> queued
        DownloadSection.COMPLETED -> completed
        DownloadSection.FAILED -> failed
        DownloadSection.CANCELLED -> cancelled
    }
    val visible = current.filter { task ->
        query.isBlank() || listOfNotNull(task.title, task.uploader, task.sourceUrl, task.errorMessage)
            .any { it.contains(query.trim(), ignoreCase = true) }
    }
    val canPause = active.any { it.status == DownloadStatus.DOWNLOADING } ||
        queued.any { it.status == DownloadStatus.QUEUED }
    val canResume = active.any { it.status == DownloadStatus.PAUSED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("下载任务", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${tasks.size} 个任务 · ${completed.size} 个已完成 · ${failed.size} 个失败 · ${cancelled.size} 个已取消",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (section == DownloadSection.ACTIVE || section == DownloadSection.QUEUED) {
                    if (canPause) TextButton(onClick = onPauseAll, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("全部暂停")
                    } else if (canResume) TextButton(onClick = onResumeAll, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("全部继续")
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                singleLine = true, placeholder = { Text("搜索标题、作者或链接") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotBlank()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "清除搜索")
                    }
                },
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                items(DownloadSection.entries.toList()) { tab ->
                    val count = when (tab) {
                        DownloadSection.ACTIVE -> active.size
                        DownloadSection.QUEUED -> queued.size
                        DownloadSection.COMPLETED -> completed.size
                        DownloadSection.FAILED -> failed.size
                        DownloadSection.CANCELLED -> cancelled.size
                    }
                    FilterChip(
                        selected = section == tab, onClick = { section = tab },
                        label = { Text("${tab.label}  ${count}") }, shape = MaterialTheme.shapes.large
                    )
                }
            }
        }
        if (visible.isEmpty()) {
            item {
                Box(Modifier.fillParentMaxHeight(0.58f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        query.isNotBlank() -> EmptyState("没有匹配的任务", "检查关键词，或切换到其他任务分类。")
                        section == DownloadSection.ACTIVE -> EmptyState("当前没有进行中的任务", "正在解析、下载或封装的任务会显示在这里。", "新建下载", onGoHome)
                        section == DownloadSection.QUEUED -> EmptyState("下载队列为空", "解析媒体后，可以将任务加入队列。", "新建下载", onGoHome)
                        section == DownloadSection.COMPLETED -> EmptyState("还没有完成的下载", "成功下载的媒体会自动归档在这里。")
                        section == DownloadSection.FAILED -> EmptyState("没有失败任务", "需要重试或检查原因的任务会显示在这里。")
                        else -> EmptyState("没有已取消任务", "手动取消的下载会单独归档在这里。")
                    }
                }
            }
        } else {
            items(visible, key = { it.id }) { task ->
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    DownloadQueueItem(
                        task = task,
                        onPause = if (task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)) ({ onPause(task.id) }) else null,
                        onResume = if (task.status == DownloadStatus.PAUSED) ({ onResume(task.id) }) else null,
                        onRetry = if (task.status in setOf(DownloadStatus.FAILED, DownloadStatus.CANCELLED)) ({ onRetry(task.id) }) else null,
                        onCancel = if (task.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED, DownloadStatus.FAILED)) ({ onCancel(task.id) }) else null,
                        onDelete = { onDelete(task.id) },
                        onDetails = { selectedTask = task }
                    )
                    if (task.status == DownloadStatus.COMPLETED) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onOpen(task) }, enabled = !task.outputPath.isNullOrBlank()) { Text("播放") }
                            TextButton(onClick = { onShare(task) }, enabled = !task.outputPath.isNullOrBlank()) { Text("分享") }
                            var deleteChoice by remember(task.id) { mutableStateOf(false) }
                            TextButton(onClick = { deleteChoice = true }) { Text("文件管理") }
                            if (deleteChoice) AlertDialog(
                                onDismissRequest = { deleteChoice = false },
                                title = { Text("管理已完成的文件") },
                                text = { Text("可以只移除任务记录，也可以同时删除设备中的媒体文件。") },
                                confirmButton = {
                                    TextButton(onClick = { deleteChoice = false; onDeleteFile(task.id) }) {
                                        Text("删除文件", color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                dismissButton = {
                                    Row {
                                        TextButton(onClick = { deleteChoice = false; onRemoveRecord(task.id) }) { Text("仅移除记录") }
                                        TextButton(onClick = { deleteChoice = false }) { Text("取消") }
                                    }
                                }
                            )
                        }
                    }
                    if (task.status == DownloadStatus.FAILED && task.errorCode == "YOUTUBE_PLAYER_URL") {
                        OutlinedButton(onClick = onOpenUpdateSettings, modifier = Modifier.fillMaxWidth()) {
                            Text("检查解析组件更新")
                        }
                    }
                }
            }
        }
    }

    selectedTask?.let { task ->
        ModalBottomSheet(onDismissRequest = { selectedTask = null }) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 660.dp).verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("任务详情", style = MaterialTheme.typography.titleLarge)
                Text(task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl, style = MaterialTheme.typography.titleMedium)
                TaskDetailLine("任务状态", detailStatusLabel(task.status))
                TaskDetailLine("来源链接", task.sourceUrl)
                if (task.normalizedUrl != task.sourceUrl) TaskDetailLine("规范化链接", task.normalizedUrl)
                task.uploader?.takeIf(String::isNotBlank)?.let { TaskDetailLine("发布者", it) }
                task.fileName?.takeIf(String::isNotBlank)?.let { TaskDetailLine("文件名", it) }
                task.outputPath?.takeIf(String::isNotBlank)?.let { TaskDetailLine("保存位置", it) }
                task.quality?.let { TaskDetailLine("画质", it) }
                task.format?.let { TaskDetailLine("格式", it) }
                task.codec?.let { TaskDetailLine("编码", it) }
                TaskDetailLine("已接收", detailBytes(task.downloadedBytes))
                task.totalBytes?.let { TaskDetailLine("总大小", detailBytes(it)) }
                TaskDetailLine("进度", task.progress.toInt().toString() + "%")
                TaskDetailLine("创建时间", detailTime(task.createdAt))
                TaskDetailLine("最近更新", detailTime(task.updatedAt))
                task.errorMessage?.takeIf(String::isNotBlank)?.let {
                    Text("错误信息", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    SelectionContainer { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun TaskDetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(value, style = MaterialTheme.typography.bodyMedium) }
    }
}

private fun detailTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

private fun detailStatusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.PENDING -> "等待处理"
    DownloadStatus.FETCHING_INFO -> "正在解析"
    DownloadStatus.READY -> "已就绪"
    DownloadStatus.QUEUED -> "队列中"
    DownloadStatus.DOWNLOADING -> "下载中"
    DownloadStatus.PAUSED -> "已暂停"
    DownloadStatus.MERGING -> "正在封装"
    DownloadStatus.COMPLETED -> "已完成"
    DownloadStatus.FAILED -> "下载失败"
    DownloadStatus.CANCELLED -> "已取消"
}

private fun detailBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
