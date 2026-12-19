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
fun CompletedScreen(tasks:List<DownloadTask>,onDelete:(String)->Unit) {
 var filter by remember { mutableStateOf("全部") }
 val filters=listOf("全部","B站","YouTube","其他","仅音频")
 val visible=tasks.filter { task ->
  when(filter) {
   "全部" -> true
   "B站" -> task.sourceType.name=="BILIBILI"
   "YouTube" -> task.sourceType.name=="YOUTUBE"
   "其他" -> task.sourceType.name=="OTHER"
   "仅音频" -> task.format?.contains("audio",ignoreCase=true)==true
   else -> true
  }
 }
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item {
   Text("已完成",style=MaterialTheme.typography.headlineMedium)
   Text("${visible.size} 个文件已完成",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
  }
  item { Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){ filters.forEach { label -> QualityChip(label,filter==label,{filter=label}) } } }
  items(visible,key={it.id}) { task ->
   var confirm by remember(task.id) { mutableStateOf(false) }
   DownloadQueueItem(task,onDelete={confirm=true})
   if(confirm) AlertDialog(
    onDismissRequest={confirm=false},
    title={Text("删除任务记录？")},
    text={Text("此操作只删除任务记录，不会删除已下载文件。")},
    confirmButton={DangerButton("删除",onClick={confirm=false;onDelete(task.id)})},
    dismissButton={TextButton(onClick={confirm=false}){Text("取消")}}
   )
  }
  if(visible.isEmpty()) item { EmptyState("没有匹配的已完成任务","完成的下载会自动归档在这里。") }
 }
}
