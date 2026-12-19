package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.theme.*
private enum class SettingsPage(val title:String,val subtitle:String,val glyph:String){DOWNLOAD("下载偏好","默认清晰度与输出行为","↓"),APPEARANCE("外观","主题、动态取色与强调色","◐"),ACCOUNTS("账号与隐私","站点登录与凭证说明","◎"),ADVANCED("高级","诊断与兼容性信息","⌘"),ABOUT("关于","版本、许可与项目信息","ⓘ")}
@Composable fun SettingsScreen(taskCount:Int,themeMode:AppThemeMode,onThemeChange:(AppThemeMode)->Unit,dynamicColor:Boolean,onDynamicColorChange:(Boolean)->Unit,accent:Color?,onAccentChange:(Color?)->Unit,defaultQuality:String,onDefaultQualityChange:(String)->Unit){
 var page by remember{mutableStateOf<SettingsPage?>(null)}
 Column(Modifier.fillMaxSize()){
  Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=18.dp),verticalAlignment=Alignment.CenterVertically){if(page!=null){TextButton(onClick={page=null}){Text("‹ 返回")};Spacer(Modifier.width(8.dp))};Column{Text(page?.title?:"设置",style=MaterialTheme.typography.headlineMedium);if(page==null)Text("按类别管理应用偏好",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   if(page==null){
    SettingsPage.entries.forEach{entry->Surface(Modifier.fillMaxWidth().clickable{page=entry},shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){Surface(Modifier.size(44.dp),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.secondaryContainer){Box(contentAlignment=Alignment.Center){Text(entry.glyph,style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSecondaryContainer)}};Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){Text(entry.title,style=MaterialTheme.typography.titleMedium);Text(entry.subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)};Text("›",style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
    Surface(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.medium){Text("只展示当前确实可用的设置；尚未接入调度器的并发、限速、Wi-Fi 和目录选项不会伪装成已生效开关。",Modifier.padding(14.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
   }else when(page){
    SettingsPage.DOWNLOAD->{SettingsGroup("默认清晰度"){Text("新任务默认使用此清晰度；每次下载仍可单独修改。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);listOf("自动","8K · 4320P","4K · 2160P","1080P","720P","480P","360P").forEach{q->Row(Modifier.fillMaxWidth().clickable{onDefaultQualityChange(q)}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){RadioButton(defaultQuality==q,{onDefaultQualityChange(q)});Text(q,style=MaterialTheme.typography.bodyLarge)}}};SettingsGroup("输出格式"){InfoRow("Bilibili","当前引擎输出 MP4");InfoRow("其他站点","由 yt-dlp 按站点格式选择")}}
    SettingsPage.APPEARANCE->{SettingsGroup("主题模式"){listOf(AppThemeMode.SYSTEM to "跟随系统",AppThemeMode.LIGHT to "浅色",AppThemeMode.DARK to "深色",AppThemeMode.OLED to "纯黑 OLED").forEach{(mode,label)->Row(Modifier.fillMaxWidth().clickable{onThemeChange(mode)}.padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){RadioButton(themeMode==mode,{onThemeChange(mode)});Text(label)}}};SettingsGroup("动态取色"){Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("跟随系统壁纸颜色",style=MaterialTheme.typography.bodyMedium);Text("Android 12 及以上设备可用",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)};Switch(dynamicColor,onDynamicColorChange)}};SettingsGroup("强调色"){Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(null,BrandCyan,AccentTeal,AccentIndigo).forEachIndexed{index,color->FilterChip(selected=accent==color,onClick={onAccentChange(color)},label={Text(listOf("默认","青蓝","青绿","靛蓝")[index])})}}}}
    SettingsPage.ACCOUNTS->{SettingsGroup("Bilibili"){InfoRow("登录状态","扫码登录后端尚未接入");InfoRow("凭证存储","计划使用本机加密存储；界面不会显示 Cookie")};SettingsGroup("YouTube"){InfoRow("登录方式","仅计划使用应用内 WebView Cookie");InfoRow("当前状态","Cookie 捕获与保存尚未接入")}}
    SettingsPage.ADVANCED->{SettingsGroup("诊断"){InfoRow("任务记录","${taskCount} 条本地记录");InfoRow("日志","敏感字段脱敏后保留");InfoRow("下载参数","不开放任意命令执行")};SettingsGroup("暂不可用"){InfoRow("限速 / Wi-Fi 限制","尚未连接 WorkManager 调度策略");InfoRow("输出目录","SAF 目录选择器尚未接入");InfoRow("并发下载数","当前调度器尚未读取并发偏好")}}
    SettingsPage.ABOUT->{SettingsGroup("应用信息"){InfoRow("项目","Bili & YT Download");InfoRow("架构","Bilibili 原生 Kotlin + 其他站点 yt-dlp");InfoRow("开源许可","GPL-3.0")};SettingsGroup("使用边界"){Text("仅下载你有权访问和保存的内容。不提供 DRM 绕过、付费内容绕过或平台安全机制规避。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
    null->Unit
   }
   Spacer(Modifier.height(18.dp))
  }
 }
}
@Composable private fun SettingsGroup(title:String,content:@Composable ColumnScope.()->Unit){Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Text(title,style=MaterialTheme.typography.titleMedium);Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)}}}
@Composable private fun InfoRow(title:String,value:String){Column(verticalArrangement=Arrangement.spacedBy(2.dp)){Text(title,style=MaterialTheme.typography.bodyMedium);Text(value,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
