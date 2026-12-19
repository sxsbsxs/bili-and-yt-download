package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun FormatSelectionScreen(onBack:()->Unit,onDownload:()->Unit) {
 var quality by remember{mutableStateOf("1080P · H.264 · 42 MB")}
 var advanced by remember{mutableStateOf(false)}
 var danmaku by remember{mutableStateOf(true)}
 var subtitles by remember{mutableStateOf(true)}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
  item { Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){TextButton(onClick=onBack){Text("‹ 返回")};Text("格式与清晰度",style=MaterialTheme.typography.headlineMedium)} }
  item { Surface(Modifier.fillMaxWidth().height(190.dp),shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surfaceVariant){Box(contentAlignment=androidx.compose.ui.Alignment.Center){Text("16:9 视频封面预览",color=MaterialTheme.colorScheme.onSurfaceVariant)}} }
  item { Text("视频标题预览：解析结果将在这里显示",style=MaterialTheme.typography.titleLarge);Text("UP 主 / 频道 · 时长",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
  item { Text("格式与清晰度",style=MaterialTheme.typography.titleMedium) }
  item { Column(verticalArrangement=Arrangement.spacedBy(8.dp)){listOf("8K · HEVC · 需登录","4K · HEVC · 需登录","1080P · H.264 · 42 MB","720P · H.264 · 28 MB","音频 · M4A · 4 MB").forEach{FormatSelectCard(it.substringBefore(" · "),it.substringAfter(" · "),if(it.contains("需登录"))"当前账号权限未验证" else "DASH / MP4 · 预估大小仅为界面示例",quality==it,enabled=!it.contains("需登录")){quality=it}}} }
  item { Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.medium){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text("高级选项",style=MaterialTheme.typography.titleMedium);TextButton(onClick={advanced=!advanced}){Text(if(advanced)"收起选项" else "展开选项")};if(advanced){Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("弹幕 XML / ASS");Spacer(Modifier.weight(1f));Switch(danmaku,{danmaku=it})};Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("下载字幕");Spacer(Modifier.weight(1f));Switch(subtitles,{subtitles=it})};Text("封面与元数据：默认导出",style=MaterialTheme.typography.bodySmall)}}} }
  item { PrimaryButton("开始下载",onDownload,Modifier.fillMaxWidth()) }
 }
}
