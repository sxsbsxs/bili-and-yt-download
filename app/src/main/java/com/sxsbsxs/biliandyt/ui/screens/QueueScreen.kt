package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun QueueScreen(tasks: List<DownloadTask>, message: String?, onPause: (String) -> Unit,
    onResume: (String) -> Unit, onRetry: (String) -> Unit, onCancel: (String) -> Unit,
    onDelete: (String) -> Unit, onPauseAll: () -> Unit, onResumeAll: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val groups = listOf(
        "正在处理" to tasks.filter { it.status in setOf(DownloadStatus.FETCHING_INFO, DownloadStatus.DOWNLOADING, DownloadStatus.MERGING) },
        "等待开始" to tasks.filter { it.status in setOf(DownloadStatus.PENDING, DownloadStatus.READY, DownloadStatus.QUEUED) },
        "已暂停" to tasks.filter { it.status == DownloadStatus.PAUSED },
        "需要处理" to tasks.filter { it.status == DownloadStatus.FAILED }
    )
    val visibleGroups = groups.map { (title, values) ->
        title to values.filter { task ->
            query.isBlank() || listOfNotNull(task.title, task.uploader, task.sourceUrl, task.errorMessage)
                .any { it.contains(query.trim(), ignoreCase = true) }
        }
    }.filter { it.second.isNotEmpty() }
    val canPause = tasks.any { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }
    val canResume = tasks.any { it.status == DownloadStatus.PAUSED }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("下载队列", style = MaterialTheme.typography.headlineMedium)
                    Text("${tasks.size} 个待处理任务", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canPause) TextButton(onClick = onPauseAll) { Text("全部暂停") }
                if (canResume) TextButton(onClick = onResumeAll) { Text("全部继续") }
            }
        }
        item {
            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                singleLine = true, placeholder = { Text("搜索队列任务") }, shape = MaterialTheme.shapes.large)
        }
        message?.let { text ->
            item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.large) {
                    SelectionContainer { Text(text, Modifier.fillMaxWidth().padding(13.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        visibleGroups.forEach { (title, group) ->
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    Text(group.size.toString(), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(group, key = { it.id }) { task ->
                DownloadQueueItem(task = task,
                    onPause = if (task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)) ({ onPause(task.id) }) else null,
                    onResume = if (task.status == DownloadStatus.PAUSED) ({ onResume(task.id) }) else null,
                    onRetry = if (task.status == DownloadStatus.FAILED) ({ onRetry(task.id) }) else null,
                    onCancel = if (task.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED, DownloadStatus.FAILED)) ({ onCancel(task.id) }) else null,
                    onDelete = { onDelete(task.id) })
            }
        }
        if (visibleGroups.isEmpty()) item {
            Box(Modifier.fillParentMaxHeight(0.62f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyState(if (query.isBlank()) "队列为空" else "没有匹配的任务",
                    if (query.isBlank()) "从首页添加媒体，解析并确认后即可开始下载。" else "尝试其他标题、作者或链接关键词。")
            }
        }
    }
}
