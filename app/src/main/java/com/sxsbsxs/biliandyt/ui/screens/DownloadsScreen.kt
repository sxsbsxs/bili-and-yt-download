package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.SourceType
import com.sxsbsxs.biliandyt.ui.components.*
@Composable
fun DownloadsScreen(tasks:List<DownloadTask>,onPause:(String)->Unit,onResume:(String)->Unit,onRetry:(String)->Unit,onCancel:(String)->Unit,onDelete:(String)->Unit,onPauseAll:()->Unit,onResumeAll:()->Unit,onOpen:(DownloadTask)->Unit,onShare:(DownloadTask)->Unit,onDeleteFile:(String)->Unit,onRemoveRecord:(String)->Unit,onGoHome:()->Unit,onOpenUpdateSettings:()->Unit){
 var section by remember{mutableStateOf("进行中")}
 var sourceFilter by remember{mutableStateOf("全部")}
 var query by remember{mutableStateOf("")}
 val activeAll=tasks.filter{it.status !in setOf(DownloadStatus.COMPLETED,DownloadStatus.CANCELLED)}
 val completedAll=tasks.filter{it.status==DownloadStatus.COMPLETED}
 val sourceMatches:(DownloadTask)->Boolean={task->when(sourceFilter){"B站"->task.sourceType==SourceType.BILIBILI;"YouTube"->task.sourceType==SourceType.YOUTUBE;else->true}}
 val textMatches:(DownloadTask)->Boolean={task->query.isBlank()||listOfNotNull(task.title,task.uploader,task.sourceUrl,task.errorMessage).any{it.contains(query.trim(),ignoreCase=true)}}
 val active=activeAll.filter{sourceMatches(it)&&textMatches(it)}.sortedByDescending{it.updatedAt}
 val completed=completedAll.filter{sourceMatches(it)&&textMatches(it)}.sortedByDescending{it.updatedAt}
 val canPause=activeAll.any{it.status in setOf(DownloadStatus.QUEUED,DownloadStatus.DOWNLOADING)}
 val canResume=activeAll.any{it.status==DownloadStatus.PAUSED}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=16.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  item{
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
    Text("下载",style=MaterialTheme.typography.headlineMedium)
    if(section=="进行中"&&(canPause||canResume))Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
     if(canPause)TextButton(onClick=onPauseAll){Text("全部暂停")}
     if(canResume)TextButton(onClick=onResumeAll){Text("全部继续")}
    }
   }
  }
  item{
   OutlinedTextField(value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("搜索下载任务")},leadingIcon={Icon(Icons.Outlined.Search,contentDescription=null)},trailingIcon={if(query.isNotBlank())TextButton(onClick={query=""}){Text("清除")}},shape=MaterialTheme.shapes.medium)
  }
  item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("全部","B站","YouTube").forEach{source->FilterChip(selected=sourceFilter==source,onClick={sourceFilter=source},label={Text(source)})}}}
  item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   FilterChip(selected=section=="进行中",onClick={section="进行中"},label={Text("进行中 · ${activeAll.size}")})
   FilterChip(selected=section=="已完成",onClick={section="已完成"},label={Text("已完成 · ${completedAll.size}")})
  }}
  if(section=="进行中"){
   if(active.isEmpty())item{Box(Modifier.fillParentMaxHeight(0.68f),contentAlignment=Alignment.Center){
    if(activeAll.isEmpty()&&query.isBlank()&&sourceFilter=="全部")EmptyState("暂无进行中的任务","从首页粘贴视频链接，解析后即可加入下载。","去粘贴链接",onGoHome)
    else EmptyState("没有匹配的任务","试试更换站点分类或搜索关键词。")
   }}else items(active,key={it.id}){task->
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
     DownloadQueueItem(task,onPause=if(task.status in setOf(DownloadStatus.QUEUED,DownloadStatus.DOWNLOADING))({onPause(task.id)})else null,onResume=if(task.status==DownloadStatus.PAUSED)({onResume(task.id)})else null,onRetry=if(task.status==DownloadStatus.FAILED)({onRetry(task.id)})else null,onCancel=if(task.status !in setOf(DownloadStatus.CANCELLED,DownloadStatus.COMPLETED))({onCancel(task.id)})else null,onDelete={onDelete(task.id)})
     if (task.status == DownloadStatus.FAILED && task.errorCode == "YOUTUBE_PLAYER_URL") {
      OutlinedButton(onClick=onOpenUpdateSettings,modifier=Modifier.fillMaxWidth()) { Text("检查 yt-dlp 修复更新") }
     }
    }
   }
  }else{
   if(completed.isEmpty())item{Box(Modifier.fillParentMaxHeight(0.68f),contentAlignment=Alignment.Center){EmptyState(if(completedAll.isEmpty())"还没有已完成的视频" else "没有匹配的任务",if(completedAll.isEmpty())"下载完成的文件会自动归档在这里。" else "试试更换站点分类或搜索关键词。")}}
   else items(completed,key={it.id}){task->
    var confirm by remember(task.id){mutableStateOf(false)}
    var deleteFile by remember(task.id){mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
     DownloadQueueItem(task)
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp,Alignment.End)){
      TextButton(onClick={onOpen(task)},enabled=!task.outputPath.isNullOrBlank()){Text("打开")}
      TextButton(onClick={onShare(task)},enabled=!task.outputPath.isNullOrBlank()){Text("分享")}
      TextButton(onClick={deleteFile=false;confirm=true}){Text("移除记录")}
      TextButton(onClick={deleteFile=true;confirm=true}){Text("删除文件")}
     }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(if(deleteFile)"删除下载文件？" else "移除任务记录？")},text={Text(if(deleteFile)"将删除设备中的视频文件和对应任务记录。此操作不可撤销。" else "只移除应用中的记录，保留已经下载的视频文件。")},confirmButton={TextButton(onClick={confirm=false;if(deleteFile)onDeleteFile(task.id)else onRemoveRecord(task.id)}){Text("确认")}},dismissButton={TextButton(onClick={confirm=false}){Text("取消")}})
   }
  }
 }
}