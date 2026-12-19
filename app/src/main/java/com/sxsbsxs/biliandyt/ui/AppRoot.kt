package com.sxsbsxs.biliandyt.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.*
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.DownloadManager
import kotlinx.coroutines.launch
private val Accent=Color(0xFFFB7299)
@Composable fun AppRoot(repository:DownloadRepository,manager:DownloadManager,sharedUrl:String?) {
 var tab by remember { mutableIntStateOf(0) }
 var url by remember(sharedUrl) { mutableStateOf(sharedUrl.orEmpty()) }
 var actionError by remember { mutableStateOf<String?>(null) }
 val tasks by repository.observeTasks().collectAsState(initial=emptyList())
 val scope=rememberCoroutineScope()
 fun perform(action:suspend ()->Unit) {
  scope.launch {
   try { action(); actionError=null }
   catch(error:Exception) { actionError=error.message ?: "操作失败" }
  }
 }
 Scaffold(containerColor=Color(0xFFF7F8FA),bottomBar={
  NavigationBar(containerColor=Color.White) {
   listOf("首页","下载","我的").forEachIndexed { index,label ->
    NavigationBarItem(selected=tab==index,onClick={tab=index},icon={Text(listOf("⌂","↓","○")[index])},label={Text(label)})
   }
  }
 }) { padding ->
  Column(Modifier.fillMaxSize().padding(padding).background(Color(0xFFF7F8FA))) {
   if(tab==0) HomeTab(url,{url=it;actionError=null},tasks,actionError) {
    perform { manager.enqueue(url); url="" }
   }
   else if(tab==1) DownloadsTab(tasks,actionError,
    { id -> perform { manager.pause(id) } },
    { id -> perform { manager.resume(id) } },
    { id -> perform { manager.retry(id) } },
    { id -> perform { manager.cancel(id) } },
    { id -> perform { manager.delete(id,false) } })
   else ProfileTab(tasks.size)
  }
 }
}
@Composable private fun HomeTab(url:String,onUrl:(String)->Unit,tasks:List<DownloadTask>,error:String?,add:()->Unit) {
 Column(Modifier.fillMaxSize().padding(horizontal=18.dp,vertical=14.dp)) {
  Text("视频下载",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
  Text("粘贴 Bilibili、YouTube 或其他网站链接",style=MaterialTheme.typography.bodySmall,color=Color(0xFF737780))
  Spacer(Modifier.height(18.dp))
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(18.dp)) {
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
    Text("添加下载链接",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
    OutlinedTextField(value=url,onValueChange=onUrl,modifier=Modifier.fillMaxWidth(),placeholder={Text("粘贴视频链接…")},minLines=2,maxLines=3)
    error?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
    Button(onClick=add,enabled=url.startsWith("https://")||url.startsWith("http://"),modifier=Modifier.fillMaxWidth()) { Text("加入下载队列") }
   }
  }
  Spacer(Modifier.height(20.dp))
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
   Text("下载任务",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
   Text("${tasks.size} 项",style=MaterialTheme.typography.labelMedium,color=Color(0xFF858A93))
  }
  Spacer(Modifier.height(8.dp))
  if(tasks.isEmpty()) EmptyState("暂无下载任务","添加链接后，任务会保存在这里")
  else tasks.take(4).forEach { TaskCard(it) }
 }
}
@Composable private fun DownloadsTab(tasks:List<DownloadTask>,error:String?,pause:(String)->Unit,resume:(String)->Unit,retry:(String)->Unit,cancel:(String)->Unit,delete:(String)->Unit) {
 Column(Modifier.fillMaxSize().padding(horizontal=18.dp,vertical=14.dp)) {
  Text("下载",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
  Text("${tasks.size} 个任务 · 状态实时同步",style=MaterialTheme.typography.bodySmall,color=Color(0xFF737780))
  error?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
  Spacer(Modifier.height(14.dp))
  if(tasks.isEmpty()) EmptyState("下载列表为空","从首页粘贴链接创建任务")
  else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
   items(tasks,key={it.id}) { task ->
    Column {
     TaskCard(task)
     Row {
      when(task.status) {
       DownloadStatus.DOWNLOADING -> TextButton(onClick={pause(task.id)}) { Text("暂停") }
       DownloadStatus.PAUSED -> TextButton(onClick={resume(task.id)}) { Text("继续") }
       DownloadStatus.FAILED -> TextButton(onClick={retry(task.id)}) { Text("重试") }
       DownloadStatus.QUEUED -> TextButton(onClick={cancel(task.id)}) { Text("取消") }
       else -> Unit
      }
      TextButton(onClick={delete(task.id)}) { Text("删除任务") }
     }
    }
   }
  }
 }
}
@Composable private fun TaskCard(task:DownloadTask) {
 Card(Modifier.fillMaxWidth().padding(bottom=6.dp),colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(14.dp)) {
  Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
   Text(task.title?:task.sourceUrl,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium,maxLines=2)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
    Text(task.sourceType.name,style=MaterialTheme.typography.labelSmall,color=Color(0xFF858A93))
    Text(statusText(task.status),style=MaterialTheme.typography.labelSmall,color=if(task.status==DownloadStatus.FAILED) MaterialTheme.colorScheme.error else Accent)
   }
   if(task.status==DownloadStatus.DOWNLOADING||task.progress>0f) {
    LinearProgressIndicator(progress={ (task.progress/100f).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth(),color=Accent)
    Text("${task.progress.toInt()}% · ${task.downloadedBytes} bytes",style=MaterialTheme.typography.labelSmall,color=Color(0xFF858A93))
   }
   task.errorMessage?.let { Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error) }
  }
 }
}
@Composable private fun ProfileTab(count:Int) {
 Column(Modifier.fillMaxSize().padding(18.dp)) {
  Text("我的",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
  Spacer(Modifier.height(16.dp))
  Card(colors=CardDefaults.cardColors(containerColor=Color.White)) {
   Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text("下载管理",fontWeight=FontWeight.SemiBold); Text("${count} 个本地任务",color=Color(0xFF737780),style=MaterialTheme.typography.bodySmall)
   }
  }
  Spacer(Modifier.height(12.dp))
  Card(colors=CardDefaults.cardColors(containerColor=Color.White)) {
   Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text("账号与隐私",fontWeight=FontWeight.SemiBold)
    Text("Bilibili 与 YouTube 会话采用独立加密存储。登录流程将在对应引擎阶段接入。",color=Color(0xFF737780),style=MaterialTheme.typography.bodySmall)
   }
  }
 }
}
@Composable private fun EmptyState(title:String,subtitle:String) {
 Surface(Modifier.fillMaxWidth().padding(top=24.dp),color=Color.White,shape=RoundedCornerShape(16.dp)) {
  Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
   Text(title,fontWeight=FontWeight.SemiBold); Text(subtitle,style=MaterialTheme.typography.bodySmall,color=Color(0xFF858A93))
  }
 }
}
private fun statusText(s:DownloadStatus)=when(s) {
 DownloadStatus.PENDING->"等待处理"; DownloadStatus.FETCHING_INFO->"正在解析"; DownloadStatus.READY->"已就绪"
 DownloadStatus.QUEUED->"队列中"; DownloadStatus.DOWNLOADING->"下载中"; DownloadStatus.PAUSED->"已暂停"
 DownloadStatus.MERGING->"合并中"; DownloadStatus.COMPLETED->"已完成"; DownloadStatus.FAILED->"失败"; DownloadStatus.CANCELLED->"已取消"
}
