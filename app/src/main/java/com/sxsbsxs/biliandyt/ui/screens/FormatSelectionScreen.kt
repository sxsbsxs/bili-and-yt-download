package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.ui.components.AppIconButton
import com.sxsbsxs.biliandyt.ui.components.PrimaryButton
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme
private val qualityOptions=listOf("自动" to "由引擎选择当前可用质量","8K · 4320P" to "最高 4320P；源站提供且账号有权限时可用","4K · 2160P" to "最高 2160P；源站提供且账号有权限时可用","1080P" to "最高 1080P","720P" to "最高 720P","480P" to "最高 480P","360P" to "最高 360P")
@Composable fun FormatSelectionScreen(sourceText:String,defaultQuality:String,onBack:()->Unit,onDownload:(String)->Unit){
 var selected by remember(defaultQuality){mutableStateOf(defaultQuality)}
 val links=remember(sourceText){runCatching{LinkInputParser.extractUrls(sourceText)}.getOrDefault(emptyList())}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  item{Row(verticalAlignment=Alignment.CenterVertically){AppIconButton("‹","返回",onBack);Spacer(Modifier.width(8.dp));Column{Text("下载设置",style=MaterialTheme.typography.headlineMedium);Text("选择本次任务的清晰度",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
  item{Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text(if(links.size>1)"批量下载来源" else "下载来源",style=MaterialTheme.typography.titleMedium);Text("${links.size} 条有效链接",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary);links.take(4).forEachIndexed{index,link->Text("${index+1}. $link",style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)};if(links.size>4)Text("另有 ${links.size-4} 条链接",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
  item{Column(verticalArrangement=Arrangement.spacedBy(10.dp)){Text("视频清晰度",style=MaterialTheme.typography.titleLarge);Text("这是清晰度上限，不代表源站一定提供该档位。登录权限、视频本身和站点限制都会影响实际可用质量。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);qualityOptions.forEach{(label,description)->Surface(onClick={selected=label},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,color=if(selected==label)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,border=BorderStroke(if(selected==label)2.dp else 1.dp,if(selected==label)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)){Row(Modifier.padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){RadioButton(selected==label,{selected=label});Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){Text(label,style=MaterialTheme.typography.titleMedium);Text(description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}}}}
  item{Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surfaceVariant){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text("格式能力说明",style=MaterialTheme.typography.titleSmall);Text("当前 Bilibili 引擎输出 MP4；yt-dlp 按站点格式选择匹配流。当前版本尚未提供真实格式探测接口，因此暂不展示虚构的编码、码率、音轨或字幕列表。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
  item{PrimaryButton(if(links.size>1)"加入 ${links.size} 条任务 · $selected" else "开始下载 · $selected",onClick={onDownload(selected)},modifier=Modifier.fillMaxWidth(),enabled=links.isNotEmpty())}
 }
}
@Preview(showBackground=true) @Composable private fun FormatSelectionPreview(){BiliAndYtTheme{FormatSelectionScreen("https://www.bilibili.com/video/BV1xx411c7mD","1080P",{}, {})}}
