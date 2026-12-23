package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

private enum class DownloadSection { ACTIVE, COMPLETED }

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
    val activeAll = remember(tasks) {
        tasks.filter { it.status != DownloadStatus.COMPLETED }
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
    val canPause = activeAll.any {
        it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)
    }
    val canResume = activeAll.any { it.status == DownloadStatus.PAUSED }
    val activeGroups = listOf(
        "正在处理" to active.filter {
            it.status in setOf(DownloadStatus.FETCHING_INFO, DownloadStatus.DOWNLOADING, DownloadStatus.MERGING)
        },
        "等待开始" to active.filter {
            it.status in setOf(DownloadStatus.PENDING, DownloadStatus.READY, DownloadStatus.QUEUED)
        },
        "已暂停" to active.filter { it.status == DownloadStatus.PAUSED },
        "需要处理" to active.filter { it.status == DownloadStatus.FAILED },
        "已取消" to active.filter { it.status == DownloadStatus.CANCELLED }
    ).filter { it.second.isNotEmpty() }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("下载管理", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        activeAll.size.toString() + " 个任务 · " + completedAll.size + " 个已完成",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (section == DownloadSection.ACTIVE && (canPause || canResume)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (canPause) {
                            TextButton(onClick = onPauseAll, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("全部暂停")
                            }
                        }
                        if (canResume) {
                            TextButton(onClick = onResumeAll, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("继续任务")
                            }
                        }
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
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "清除搜索")
                        }
                    }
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
                ) {
                    Text("任务  " + activeAll.size)
                }
                SegmentedButton(
                    selected = section == DownloadSection.COMPLETED,
                    onClick = { section = DownloadSection.COMPLETED },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("已完成  " + completedAll.size)
                }
            }
        }

        if (section == DownloadSection.ACTIVE) {
            if (active.isEmpty()) {
                item {
                    Box(Modifier.fillParentMaxHeight(0.62f), contentAlignment = Alignment.Center) {
                        if (activeAll.isEmpty() && query.isBlank()) {
                            EmptyState(
                                "队列暂时为空",
                                "粘贴媒体链接并解析，任务会自动出现在这里。",
                                "新建下载",
                                onGoHome
                            )
                        } else {
                            EmptyState("没有匹配的任务", "检查关键词，或切换到已完成记录。")
                        }
                    }
                }
            } else {
                activeGroups.forEach { (title, group) ->
                    item(key = "section-$title") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                group.size.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(group, key = { it.id }) { task ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                onDelete = { onDelete(task.id) },
                                onDetails = { selectedTask = task }
                            )
                            if (task.status == DownloadStatus.FAILED && task.errorCode == "YOUTUBE_PLAYER_URL") {
                                OutlinedButton(
                                    onClick = onOpenUpdateSettings,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("检查解析组件更新")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (completed.isEmpty()) {
                item {
                    Box(Modifier.fillParentMaxHeight(0.62f), contentAlignment = Alignment.Center) {
                        EmptyState(
                            if (completedAll.isEmpty()) "还没有已完成的媒体" else "没有匹配的记录",
                            if (completedAll.isEmpty()) "下载完成的文件会自动归档在这里。" else "尝试更换搜索关键词。"
                        )
                    }
                }
            } else {
                items(completed, key = { it.id }) { task ->
                    var confirm by remember(task.id) { mutableStateOf(false) }
                    var deleteFile by remember(task.id) { mutableStateOf(false) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DownloadQueueItem(task, onDetails = { selectedTask = task })
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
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
                                Text("删除文件", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (confirm) {
                        AlertDialog(
                            onDismissRequest = { confirm = false },
                            title = { Text(if (deleteFile) "删除下载文件？" else "移除任务记录？") },
                            text = {
                                Text(
                                    if (deleteFile) {
                                        "将删除设备中的媒体文件和对应任务记录。此操作不可撤销。"
                                    } else {
                                        "只移除应用中的记录，已下载的文件会保留。"
                                    }
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirm = false
                                    if (deleteFile) onDeleteFile(task.id) else onRemoveRecord(task.id)
                                }) {
                                    Text("确认", color = if (deleteFile) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                }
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

        selectedTask?.let { task ->
            ModalBottomSheet(onDismissRequest = { selectedTask = null }) {
                Column(
                    Modifier.fillMaxWidth()
                        .heightIn(max = 620.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("任务详情", style = MaterialTheme.typography.titleLarge)
                    Text(
                        task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl,
                        style = MaterialTheme.typography.titleMedium
                    )
                    TaskDetailLine("任务状态", detailStatusLabel(task.status))
                    TaskDetailLine("来源链接", task.sourceUrl)
                    if (task.normalizedUrl != task.sourceUrl) {
                        TaskDetailLine("规范化链接", task.normalizedUrl)
                    }
                    task.uploader?.takeIf(String::isNotBlank)?.let {
                        TaskDetailLine("发布者", it)
                    }
                    task.fileName?.takeIf(String::isNotBlank)?.let {
                        TaskDetailLine("文件名", it)
                    }
                    task.outputPath?.takeIf(String::isNotBlank)?.let {
                        TaskDetailLine("保存位置", it)
                    }
                    task.quality?.let { TaskDetailLine("画质", it) }
                    task.format?.let { TaskDetailLine("格式", it) }
                    task.codec?.let { TaskDetailLine("编码", it) }
                    TaskDetailLine("已接收", detailBytes(task.downloadedBytes))
                    task.totalBytes?.let {
                        TaskDetailLine("总大小", detailBytes(it))
                    }
                    TaskDetailLine("进度", task.progress.toInt().toString() + "%")
                    TaskDetailLine("创建时间", detailTime(task.createdAt))
                    TaskDetailLine("最近更新", detailTime(task.updatedAt))
                    task.errorMessage?.takeIf(String::isNotBlank)?.let {
                        Text("错误信息", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        SelectionContainer {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TaskDetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer {
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun detailTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

private fun detailStatusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.PENDING -> "等待处理"
    DownloadStatus.FETCHING_INFO -> "正在解析"
    DownloadStatus.READY -> "已就绪"
    DownloadStatus.QUEUED -> "排队中"
    DownloadStatus.DOWNLOADING -> "下载中"
    DownloadStatus.PAUSED -> "已暂停"
    DownloadStatus.MERGING -> "正在封装"
    DownloadStatus.COMPLETED -> "已完成"
    DownloadStatus.FAILED -> "失败"
    DownloadStatus.CANCELLED -> "已取消"
}

private fun detailBytes(bytes: Long): String {
    val value = bytes.coerceAtLeast(0L)
    return when {
        value >= (1L shl 30) -> "%.2f GB".format(value / (1L shl 30).toDouble())
        value >= (1L shl 20) -> "%.1f MB".format(value / (1L shl 20).toDouble())
        value >= (1L shl 10) -> "%.0f KB".format(value / (1L shl 10).toDouble())
        else -> value.toString() + " B"
    }
}
