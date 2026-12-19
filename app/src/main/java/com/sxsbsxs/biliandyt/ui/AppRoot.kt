package com.sxsbsxs.biliandyt.ui
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.settings.AppSettingsStore
import com.sxsbsxs.biliandyt.data.settings.ThemePreference
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.DownloadManager
import com.sxsbsxs.biliandyt.ui.screens.*
import com.sxsbsxs.biliandyt.ui.theme.AppThemeMode
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme
import kotlinx.coroutines.launch
private enum class MainTab(val label:String,val glyph:String){HOME("首页","⌂"),QUEUE("队列","↓"),COMPLETED("已完成","✓"),SETTINGS("设置","⚙")}
private enum class SubPage{NONE,FORMATS,BILI_LOGIN,YOUTUBE_LOGIN}
@Composable fun AppRoot(repository:DownloadRepository,manager:DownloadManager,sharedUrl:String?){
 val context=LocalContext.current
 val store=remember(context){AppSettingsStore(context)}
 val storedTheme by store.theme.collectAsState(initial=ThemePreference.SYSTEM)
 val dynamicColor by store.dynamicColor.collectAsState(initial=true)
 val defaultQuality by store.defaultQuality.collectAsState(initial="1080P")
 val scope=rememberCoroutineScope()
 var themeMode by remember{mutableStateOf(storedTheme.toAppThemeMode())}
 var accent by remember{mutableStateOf<Color?>(null)}
 LaunchedEffect(storedTheme){themeMode=storedTheme.toAppThemeMode()}
 BiliAndYtTheme(mode=themeMode,dynamicColor=dynamicColor,accentOverride=accent){
  AppContent(repository,manager,sharedUrl,themeMode,{v->themeMode=v;scope.launch{store.setTheme(v.toThemePreference())}},dynamicColor,{v->scope.launch{store.setDynamicColor(v)}},accent,{accent=it},defaultQuality,{v->scope.launch{store.setDefaultQuality(v)}})
 }
}
@Composable private fun AppContent(repository:DownloadRepository,manager:DownloadManager,sharedUrl:String?,themeMode:AppThemeMode,onThemeChange:(AppThemeMode)->Unit,dynamicColor:Boolean,onDynamicColorChange:(Boolean)->Unit,accent:Color?,onAccentChange:(Color?)->Unit,defaultQuality:String,onDefaultQualityChange:(String)->Unit){
 var selectedTab by remember{mutableStateOf(MainTab.HOME)}
 var subPage by remember{mutableStateOf(SubPage.NONE)}
 var url by remember(sharedUrl){mutableStateOf(sharedUrl.orEmpty())}
 var pendingInput by remember{mutableStateOf("")}
 var message by remember{mutableStateOf<String?>(null)}
 val tasks by repository.observeTasks().collectAsState(initial=emptyList())
 val scope=rememberCoroutineScope()
 val snackbar=remember{SnackbarHostState()}
 val pending=tasks.count{it.status !in setOf(DownloadStatus.COMPLETED,DownloadStatus.CANCELLED)}
 LaunchedEffect(message){message?.let{snackbar.showSnackbar(it);message=null}}
 BackHandler(enabled=subPage!=SubPage.NONE){subPage=SubPage.NONE}
 fun runAction(action:suspend()->Unit){scope.launch{try{action()}catch(e:Exception){message=e.message?:"操作失败，请稍后重试"}}}
 Scaffold(containerColor=MaterialTheme.colorScheme.background,snackbarHost={SnackbarHost(snackbar)},bottomBar={
  if(subPage==SubPage.NONE)NavigationBar(modifier=Modifier.heightIn(min=80.dp),containerColor=MaterialTheme.colorScheme.surface){
   MainTab.entries.forEach{tab->NavigationBarItem(selected=selectedTab==tab,onClick={selectedTab=tab},icon={if(tab==MainTab.QUEUE&&pending>0)BadgedBox(badge={Badge{Text(pending.coerceAtMost(99).toString())}}){Text(tab.glyph,style=MaterialTheme.typography.titleLarge)}else Text(tab.glyph,style=MaterialTheme.typography.titleLarge)},label={Text(tab.label,style=MaterialTheme.typography.labelMedium)})}
  }
 }){insets->Box(Modifier.fillMaxSize().padding(insets)){
  when(subPage){
   SubPage.FORMATS->FormatSelectionScreen(sourceText=pendingInput,defaultQuality=defaultQuality,onBack={subPage=SubPage.NONE},onDownload={quality->runAction{val added=manager.enqueueAll(pendingInput,quality);url="";pendingInput="";subPage=SubPage.NONE;selectedTab=MainTab.QUEUE;message="已将 ${added.size} 条任务按 $quality 清晰度加入队列。"}})
   SubPage.BILI_LOGIN->BiliQrLoginScreen(onBack={subPage=SubPage.NONE},onManualImport={subPage=SubPage.NONE;message="Cookie 导入尚未接入；没有保存任何凭证。"})
   SubPage.YOUTUBE_LOGIN->YoutubeCookieLoginScreen(onBack={subPage=SubPage.NONE},onSave={subPage=SubPage.NONE;message="Cookie 捕获与保存后端尚未接入。"})
   SubPage.NONE->when(selectedTab){
    MainTab.HOME->HomeScreen(url=url,onUrlChange={url=it},tasks=tasks,message=null,onAdd={pendingInput=url;subPage=SubPage.FORMATS},onQueue={selectedTab=MainTab.QUEUE},onBiliLogin={subPage=SubPage.BILI_LOGIN},onYoutubeLogin={subPage=SubPage.YOUTUBE_LOGIN})
    MainTab.QUEUE->QueueScreen(tasks=tasks.filter{it.status !in setOf(DownloadStatus.COMPLETED,DownloadStatus.CANCELLED)},message=null,onPause={id->runAction{manager.pause(id)}},onResume={id->runAction{manager.resume(id)}},onRetry={id->runAction{manager.retry(id)}},onCancel={id->runAction{manager.cancel(id)}},onDelete={id->runAction{manager.delete(id,false)}},onPauseAll={tasks.filter{it.status==DownloadStatus.DOWNLOADING}.forEach{t->runAction{manager.pause(t.id)}}},onResumeAll={tasks.filter{it.status==DownloadStatus.PAUSED}.forEach{t->runAction{manager.resume(t.id)}}})
    MainTab.COMPLETED->CompletedScreen(tasks.filter{it.status==DownloadStatus.COMPLETED},onDelete={id->runAction{manager.delete(id,false)}})
    MainTab.SETTINGS->SettingsScreen(taskCount=tasks.size,themeMode=themeMode,onThemeChange=onThemeChange,dynamicColor=dynamicColor,onDynamicColorChange=onDynamicColorChange,accent=accent,onAccentChange=onAccentChange,defaultQuality=defaultQuality,onDefaultQualityChange=onDefaultQualityChange)
   }
  }
 }}
}
private fun ThemePreference.toAppThemeMode()=when(this){ThemePreference.SYSTEM->AppThemeMode.SYSTEM;ThemePreference.LIGHT->AppThemeMode.LIGHT;ThemePreference.DARK->AppThemeMode.DARK;ThemePreference.OLED->AppThemeMode.OLED}
private fun AppThemeMode.toThemePreference()=when(this){AppThemeMode.SYSTEM->ThemePreference.SYSTEM;AppThemeMode.LIGHT->ThemePreference.LIGHT;AppThemeMode.DARK->ThemePreference.DARK;AppThemeMode.OLED->ThemePreference.OLED}
