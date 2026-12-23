package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun QueueScreen(
    tasks: List<DownloadTask>,
    message: String?,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit
) {
    val sections = listOf(
        "正在处理" to tasks.filter { it.status in setOf(DownloadStatus.FETCHING_INFO, DownloadStatus.DOWNLOADING, DownloadStatus.MERGING) },
        "等待开始" to tasks.filter { it.status in setOf(DownloadStatus.PENDING, DownloadStatus.READY, DownloadStatus.QUEUED) },
        "已暂停" to tasks.filter { it.status == DownloadStatus.PAUSED },
        "需要处理" to tasks.filter { it.status == DownloadStatus.FAILED }
    ).filter { it.second.isNotEmpty() }
    val canPause = tasks.any { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }
    val canResume = tasks.any { it.status == DownloadStatus.PAUSED }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("下载队列", style = MaterialTheme.typography.headlineMedium)
                    Text(tasks.size.toString() + " 个待处理任务", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canPause) IconButton(onClick = onPauseAll) {
                    Icon(Icons.Outlined.Pause, contentDescription = "暂停全部")
                }
                if (canResume) IconButton(onClick = onResumeAll) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "继续全部")
                }
            }
        }
        message?.let { item {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                Text(it, Modifier.fillMaxWidth().padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        } }
        sections.forEach { (title, group) ->
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(8.dp))
                    Text(group.size.toString(), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(group, key = { it.id }) { task ->
                DownloadQueueItem(
                    task,
                    onPause = if (task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)) ({ onPause(task.id) }) else null,
                    onResume = if (task.status == DownloadStatus.PAUSED) ({ onResume(task.id) }) else null,
                    onRetry = if (task.status == DownloadStatus.FAILED) ({ onRetry(task.id) }) else null,
                    onCancel = if (task.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED, DownloadStatus.FAILED)) ({ onCancel(task.id) }) else null,
                    onDelete = { onDelete(task.id) }
                )
            }
        }
        if (tasks.isEmpty()) item {
            Box(Modifier.fillParentMaxHeight(0.65f), contentAlignment = Alignment.Center) {
                EmptyState("队列为空", "从首页添加媒体，解析后即可开始下载。")
            }
        }
    }
}
