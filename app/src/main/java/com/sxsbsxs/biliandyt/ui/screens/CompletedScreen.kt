package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun CompletedScreen(
    tasks: List<DownloadTask>,
    onOpen: (DownloadTask) -> Unit,
    onShare: (DownloadTask) -> Unit,
    onDeleteFile: (String) -> Unit,
    onRemoveRecord: (String) -> Unit
) {
    var filter by remember { mutableStateOf("全部") }
    var query by remember { mutableStateOf("") }
    val filters = listOf("全部", "视频", "音频")
    val visible = tasks.filter { task ->
        val mediaMatches = when (filter) {
            "音频" -> task.format?.contains("audio", ignoreCase = true) == true
            "视频" -> task.format?.contains("audio", ignoreCase = true) != true
            else -> true
        }
        mediaMatches && (query.isBlank() ||
            listOfNotNull(task.title, task.uploader, task.sourceUrl).any { it.contains(query, true) })
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("已完成", style = MaterialTheme.typography.headlineMedium)
                Text(visible.size.toString() + " 个文件已归档", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("搜索已下载的媒体") },
                shape = MaterialTheme.shapes.large
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEach { label ->
                    QualityChip(label, filter == label, { filter = label })
                }
            }
        }
        items(visible, key = { it.id }) { task ->
            var confirm by remember(task.id) { mutableStateOf(false) }
            var deleteMode by remember(task.id) { mutableStateOf("record") }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DownloadQueueItem(task)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onOpen(task) }, enabled = !task.outputPath.isNullOrBlank()) { Text("打开") }
                    TextButton(onClick = { onShare(task) }, enabled = !task.outputPath.isNullOrBlank()) { Text("分享") }
                    TextButton(onClick = { deleteMode = "record"; confirm = true }) { Text("移除记录") }
                    TextButton(onClick = { deleteMode = "file"; confirm = true }) {
                        Text("删除文件", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            if (confirm) AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text(if (deleteMode == "file") "删除媒体文件？" else "移除任务记录？") },
                text = {
                    Text(
                        if (deleteMode == "file") "同时删除设备中的媒体文件和对应任务记录。此操作不可撤销。"
                        else "只移除应用中的记录，已下载的文件会保留。"
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        confirm = false
                        if (deleteMode == "file") onDeleteFile(task.id) else onRemoveRecord(task.id)
                    }) { Text("确认", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("取消") } }
            )
        }
        if (visible.isEmpty()) item {
            Box(Modifier.fillParentMaxHeight(0.58f), contentAlignment = Alignment.Center) {
                EmptyState("没有已完成的媒体", "成功下载的文件会自动出现在这里。")
            }
        }
    }
}
