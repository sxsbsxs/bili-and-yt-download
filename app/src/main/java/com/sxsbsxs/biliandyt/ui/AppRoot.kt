package com.sxsbsxs.biliandyt.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.DownloadManager
import com.sxsbsxs.biliandyt.ui.screens.*
import com.sxsbsxs.biliandyt.ui.theme.AppThemeMode
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme
import kotlinx.coroutines.launch

private enum class MainTab(val label:String,val glyph:String){HOME("首页","⌂"),QUEUE("队列","↓"),COMPLETED("已完成","✓"),SETTINGS("设置","⚙")}
private enum class SubPage { NONE, FORMATS, BILI_LOGIN, YOUTUBE_LOGIN }

@Composable
fun AppRoot(repository:DownloadRepository,manager:DownloadManager,sharedUrl:String?) {
 var themeMode by remember{mutableStateOf(AppThemeMode.SYSTEM)}
 var dynamicColor by remember{mutableStateOf(true)}
 var accent by remember{mutableStateOf<Color?>(null)}
 BiliAndYtTheme(mode=themeMode,dynamicColor=dynamicColor,accentOverride=accent) {
  AppContent(repository,manager,sharedUrl,themeMode,{themeMode=it},dynamicColor,{dynamicColor=it},accent,{accent=it})
 }
}

@Composable
private fun AppContent(repository:DownloadRepository,manager:DownloadManager,sharedUrl:String?,themeMode:AppThemeMode,onThemeChange:(AppThemeMode)->Unit,dynamicColor:Boolean,onDynamicColorChange:(Boolean)->Unit,accent:Color?,onAccentChange:(Color?)->Unit) {
 var selectedTab by remember{mutableStateOf(MainTab.HOME)}
 var subPage by remember{mutableStateOf(SubPage.NONE)}
 var url by remember(sharedUrl){mutableStateOf(sharedUrl.orEmpty())}
 var message by remember{mutableStateOf<String?>(null)}
 val tasks by repository.observeTasks().collectAsState(initial=emptyList())
 val scope= rememberCoroutineScope()
 val pending=tasks.count{it.status !in setOf(DownloadStatus.COMPLETED,DownloadStatus.CANCELLED)}
 fun runAction(action:suspend()->Unit){scope.launch{message=null;try{action()}catch(t:Throwable){message=t.message?: "操作失败，请稍后重试"}}}
 Scaffold(
  containerColor=MaterialTheme.colorScheme.background,
  bottomBar={if(subPage==SubPage.NONE) NavigationBar(modifier=Modifier.heightIn(min=80.dp),containerColor=MaterialTheme.colorScheme.surface) {
   MainTab.entries.forEach{tab->NavigationBarItem(selected=selectedTab==tab,onClick={selectedTab=tab;message=null},icon={if(tab==MainTab.QUEUE&&pending>0) BadgedBox(badge={Badge{Text(pending.coerceAtMost(99).toString())}}){Text(tab.glyph,style=MaterialTheme.typography.titleLarge)} else Text(tab.glyph,style=MaterialTheme.typography.titleLarge)},label={Text(tab.label,style=MaterialTheme.typography.labelMedium)})}
  }}
 ) { insets->
  Box(Modifier.fillMaxSize().padding(insets)) {
   when(subPage) {
    SubPage.FORMATS -> FormatSelectionScreen(onBack={subPage=SubPage.NONE},onDownload={subPage=SubPage.NONE;selectedTab=MainTab.QUEUE;message="格式示例页面尚未连接解析结果；真实下载仍从首页链接入口创建任务。"})
    SubPage.BILI_LOGIN -> BiliQrLoginScreen(onBack={subPage=SubPage.NONE},onManualImport={subPage=SubPage.NONE;message="Cookie 导入入口尚未接入；没有保存任何凭证。"})
    SubPage.YOUTUBE_LOGIN -> YoutubeCookieLoginScreen(onBack={subPage=SubPage.NONE},onSave={subPage=SubPage.NONE;message="WebView 页面已关闭；Cookie 捕获与保存后端尚未接入。"})
    SubPage.NONE -> when(selectedTab) {
     MainTab.HOME -> HomeScreen(url,{url=it},tasks,message,{val value=url;runAction{val created=manager.enqueueAll(value);url="";message="已加入 ${created.size} 条独立下载任务。"}},{selectedTab=MainTab.QUEUE},{subPage=SubPage.BILI_LOGIN},{subPage=SubPage.YOUTUBE_LOGIN},{subPage=SubPage.FORMATS})
     MainTab.QUEUE -> QueueScreen(tasks.filter{it.status !in setOf(DownloadStatus.COMPLETED,DownloadStatus.CANCELLED)},message,{id->runAction{manager.pause(id)}},{id->runAction{manager.resume(id)}},{id->runAction{manager.retry(id)}},{id->runAction{manager.cancel(id)}},{id->runAction{manager.delete(id,false)}},{tasks.filter{it.status==DownloadStatus.DOWNLOADING}.forEach{manager.pause(it.id)}},{tasks.filter{it.status in setOf(DownloadStatus.PAUSED,DownloadStatus.QUEUED,DownloadStatus.PENDING)}.forEach{if(it.status==DownloadStatus.PAUSED)manager.resume(it.id)}})
     MainTab.COMPLETED -> CompletedScreen(tasks.filter{it.status==DownloadStatus.COMPLETED},{id->runAction{manager.delete(id,false)}})
     MainTab.SETTINGS -> SettingsScreen(tasks.size,themeMode,onThemeChange,dynamicColor,onDynamicColorChange,accent,onAccentChange)
    }
   }
   if(message!=null && subPage==SubPage.NONE) {
    SnackbarHost(hostState= remember{SnackbarHostState()},modifier=Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
   }
  }
 }
}
