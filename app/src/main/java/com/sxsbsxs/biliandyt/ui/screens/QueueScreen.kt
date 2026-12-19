package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun QueueScreen(tasks: List<DownloadTask>, message: String?, onPause: (String) -> Unit, onResume: (String) -> Unit,
    onRetry: (String) -> Unit, onCancel: (String) -> Unit, onDelete: (String) -> Unit,
    onPauseAll: () -> Unit, onResumeAll: () -> Unit) {
    val sections = listOf(
        "进行中" to tasks.filter { it.status in setOf(DownloadStatus.FETCHING_INFO, DownloadStatus.DOWNLOADING, DownloadStatus.MERGING) },
        "排队中" to tasks.filter { it.status in setOf(DownloadStatus.PENDING, DownloadStatus.READY, DownloadStatus.QUEUED) },
        "已暂停" to tasks.filter { it.status == DownloadStatus.PAUSED },
        "失败" to tasks.filter { it.status == DownloadStatus.FAILED }
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("下载队列", style = MaterialTheme.typography.headlineMedium)
                    Text("${tasks.size} 个未完成任务", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    TextButton(onClick = onPauseAll, enabled = tasks.any { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }) { Text("暂停全部") }
                    TextButton(onClick = onResumeAll, enabled = tasks.any { it.status == DownloadStatus.PAUSED }) { Text("继续全部") }
                }
            }
        }
        message?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        sections.forEach { (title, group) ->
            if (group.isNotEmpty()) {
                item { Text(title, style = MaterialTheme.typography.titleMedium) }
                items(group, key = { it.id }) { task ->
                    DownloadQueueItem(
                        task,
                        onPause = if (task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)) ({ onPause(task.id) }) else null,
                        onResume = if (task.status == DownloadStatus.PAUSED) ({ onResume(task.id) }) else null,
                        onRetry = if (task.status == DownloadStatus.FAILED) ({ onRetry(task.id) }) else null,
                        onCancel = if (task.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED)) ({ onCancel(task.id) }) else null,
                        onDelete = { onDelete(task.id) }
                    )
                }
            }
        }
        if (tasks.isEmpty()) item { EmptyState("暂无下载任务", "从首页粘贴链接，任务会出现在这里。") }
    }
}
