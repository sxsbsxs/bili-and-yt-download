package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun CompletedScreen(tasks: List<DownloadTask>, onOpen: (DownloadTask) -> Unit, onShare: (DownloadTask) -> Unit,
    onDeleteFile: (String) -> Unit, onRemoveRecord: (String) -> Unit) {
    var filter by remember { mutableStateOf("全部") }
    val filters = listOf("全部", "B站", "YouTube", "其他", "仅音频")
    val visible = tasks.filter { task ->
        when (filter) {
            "全部" -> true
            "B站" -> task.sourceType.name == "BILIBILI"
            "YouTube" -> task.sourceType.name == "YOUTUBE"
            "其他" -> task.sourceType.name == "OTHER"
            "仅音频" -> task.format?.contains("audio", ignoreCase = true) == true
            else -> true
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("已完成", style = MaterialTheme.typography.headlineMedium)
            Text("${visible.size} 个已完成任务", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { filters.forEach { label -> QualityChip(label, filter == label, { filter = label }) } } }
        items(visible, key = { it.id }) { task ->
            var confirm by remember(task.id) { mutableStateOf(false) }
            var deleteMode by remember(task.id) { mutableStateOf("record") }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DownloadQueueItem(task)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End)) {
                    OutlinedButton(onClick = { onOpen(task) }, enabled = !task.outputPath.isNullOrBlank()) { Text("打开") }
                    OutlinedButton(onClick = { onShare(task) }, enabled = !task.outputPath.isNullOrBlank()) { Text("分享") }
                    TextButton(onClick = { deleteMode = "record"; confirm = true }) { Text("删除任务") }
                    TextButton(onClick = { deleteMode = "file"; confirm = true }) { Text("删除源文件") }
                }
            }
            if (confirm) AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text(if (deleteMode == "file") "删除已下载文件？" else "删除任务记录？") },
                text = { Text(if (deleteMode == "file") "将同时移除任务记录和设备内的原始下载文件。此操作不可撤销。" else "只删除应用中的任务记录，不会删除已下载文件。") },
                confirmButton = {
                    DangerButton("确认删除", onClick = {
                        confirm = false
                        if (deleteMode == "file") onDeleteFile(task.id) else onRemoveRecord(task.id)
                    })
                },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("取消") } }
            )
        }
        if (visible.isEmpty()) item { EmptyState("没有匹配的任务", "完成的下载会自动归档在这里。") }
    }
}
