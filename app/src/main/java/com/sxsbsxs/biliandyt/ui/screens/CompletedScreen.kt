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
 var filter by remember{mutableStateOf("全部")}
 val visible=tasks.filter{filter=="全部" || when(filter){"B站"->it.sourceType.name=="BILIBILI";"YouTube"->it.sourceType.name=="YOUTUBE";"其他"->it.sourceType.name=="OTHER";"仅音频"->it.format?.contains("audio",true)==true;else->true}}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item { Text("已完成",style=MaterialTheme.typography.headlineMedium);Text("${visible.size} 个文件已完成",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
  item { Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("全部","B站","YouTube","其他","仅音频").forEach{QualityChip(it,filter==it,{filter=it})}} }
  items(visible,key={it.id}){task->var confirm by remember{mutableStateOf(false)};DownloadQueueItem(task,onDelete={confirm=true});if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("删除任务记录？")},text={Text("此操作只删除任务记录，不会删除已下载文件。")},confirmButton={DangerButton("删除",onClick={onDelete(task.id))},dismissButton={TextButton(onClick={confirm=false}){Text("取消")}})}
  if(visible.isEmpty()) item { EmptyState("没有匹配的已完成任务","完成的下载会自动归档在这里。") }
 }
}
