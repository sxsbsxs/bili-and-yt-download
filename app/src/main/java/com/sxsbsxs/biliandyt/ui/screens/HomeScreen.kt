package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.ui.components.*
import com.sxsbsxs.biliandyt.ui.theme.Dimens

@Composable
fun HomeScreen(url:String,onUrlChange:(String)->Unit,tasks:List<DownloadTask>,message:String?,onAdd:()->Unit,onQueue:()->Unit,onBiliLogin:()->Unit,onYoutubeLogin:()->Unit,onFormats:()->Unit) {
 val clipboard= LocalClipboardManager.current
 val count=remember(url){runCatching{LinkInputParser.extractUrls(url).size}.getOrDefault(0)}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=Dimens.pageHorizontal,vertical=20.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
  item { Column(verticalArrangement=Arrangement.spacedBy(4.dp)){Text("解析下载",style=MaterialTheme.typography.headlineMedium);Text("一个入口管理 Bilibili、YouTube 和其他站点",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)} }
  item {
   ElevatedCard(shape=MaterialTheme.shapes.large,colors=CardDefaults.elevatedCardColors(containerColor=MaterialTheme.colorScheme.surface)) {
    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Text("添加视频链接",style=MaterialTheme.typography.titleLarge);Text("批量输入",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)}
     OutlinedTextField(value=url,onValueChange=onUrlChange,modifier=Modifier.fillMaxWidth(),placeholder={Text("粘贴分享文案、多个网址、BV / av 号")},minLines=3,maxLines=5,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri),shape=MaterialTheme.shapes.medium,trailingIcon={if(url.isNotEmpty()) TextButton(onClick={onUrlChange("")}){Text("清空")}})
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
      TonalButton("粘贴",onClick={clipboard.getText()?.text?.let(onUrlChange)})
      Text(if(count>0) "已识别 $count 条链接" else "支持混合文字与连续链接",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.weight(1f))
     }
     PrimaryButton(if(count>1) "加入 $count 条下载任务" else "解析链接",onClick=onAdd,modifier=Modifier.fillMaxWidth(),enabled=count>0)
     message?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)}
     TextButton(onClick=onFormats){Text("查看格式选择界面示例")}
    }
   }
  }
  item { Text("账号与站点",style=MaterialTheme.typography.titleLarge) }
  item { Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
   LoginBanner("Bilibili","二维码登录状态由账号模块提供","账号设置",onBiliLogin)
   LoginBanner("YouTube","应用内 WebView Cookie 登录入口","登录",onYoutubeLogin)
  } }
  item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("最近任务",style=MaterialTheme.typography.titleLarge);TextButton(onClick=onQueue){Text("查看队列")}} }
  if(tasks.isEmpty()) item { EmptyState("还没有下载任务","粘贴视频链接后，任务会显示在这里。") }
  else items(tasks.sortedByDescending{it.updatedAt}.take(3),key={it.id}) { DownloadQueueItem(it) }
  item { Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.medium) { Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text("双引擎下载",style=MaterialTheme.typography.titleMedium);Text("Bilibili 使用独立 Kotlin 引擎；其他站点交由 yt-dlp。任务记录由本地数据库保存。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)} } }
 }
}
