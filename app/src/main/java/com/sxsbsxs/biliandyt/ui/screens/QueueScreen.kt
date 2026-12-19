package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun QueueScreen(tasks:List<DownloadTask>,message:String?,onPause:(String)->Unit,onResume:(String)->Unit,onRetry:(String)->Unit,onCancel:(String)->Unit,onDelete:(String)->Unit,onPauseAll:()->Unit,onResumeAll:()->Unit) {
 val sections=listOf("进行中" to tasks.filter{it.status in setOf(DownloadStatus.FETCHING_INFO,DownloadStatus.DOWNLOADING,DownloadStatus.MERGING)},"排队中" to tasks.filter{it.status in setOf(DownloadStatus.PENDING,DownloadStatus.READY,DownloadStatus.QUEUED)},"已暂停" to tasks.filter{it.status==DownloadStatus.PAUSED},"失败" to tasks.filter{it.status==DownloadStatus.FAILED})
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Column{Text("下载队列",style=MaterialTheme.typography.headlineMedium);Text("${tasks.size} 个未完成任务",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)};Row{TextButton(onClick=onPauseAll){Text("暂停全部")};TextButton(onClick=onResumeAll){Text("开始全部")}}} }
  message?.let{item{Text(it,color=MaterialTheme.colorScheme.error)}}
  sections.forEach{(title,group)->if(group.isNotEmpty()){item{Text(title,style=MaterialTheme.typography.titleMedium)};items(group,key={it.id}){task->DownloadQueueItem(task,onPause={onPause(task.id)},onResume={onResume(task.id)},onRetry={onRetry(task.id)},onCancel={onCancel(task.id)},onDelete={onDelete(task.id)})}}}
  if(tasks.isEmpty()) item { EmptyState("暂无下载任务","从首页粘贴链接，任务会出现在这里。") }
 }
}
