package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.sxsbsxs.biliandyt.ui.theme.BrandCyan
import com.sxsbsxs.biliandyt.ui.theme.AccentTeal
import com.sxsbsxs.biliandyt.ui.theme.AccentIndigo
import com.sxsbsxs.biliandyt.ui.components.*
import com.sxsbsxs.biliandyt.ui.theme.AppThemeMode

@Composable
fun SettingsScreen(taskCount:Int,themeMode:AppThemeMode,onThemeChange:(AppThemeMode)->Unit,dynamicColor:Boolean,onDynamicColorChange:(Boolean)->Unit,accent:Color?,onAccentChange:(Color?)->Unit) {
 var concurrency by remember{mutableFloatStateOf(3f)}
 var wifiOnly by remember{mutableStateOf(false)}
 var limit by remember{mutableStateOf("不限速")}
 val modeLabel=when(themeMode){AppThemeMode.SYSTEM->"跟随系统";AppThemeMode.LIGHT->"浅色";AppThemeMode.DARK->"深色";AppThemeMode.OLED->"纯黑 OLED"}
 Column(Modifier.fillMaxSize()) {
  Text("设置",Modifier.padding(start=16.dp,top=20.dp,bottom=12.dp),style=MaterialTheme.typography.headlineMedium)
  Column(Modifier.weight(1f).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
   SettingsSection("账号与登录") { SettingRow("Bilibili","登录流程由账号模块管理");SettingRow("YouTube","WebView Cookie 登录，不使用设备码流程") }
   SettingsSection("下载") {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("并发任务数");Text(concurrency.toInt().toString(),style=MaterialTheme.typography.labelLarge)}
    Slider(value=concurrency,onValueChange={concurrency=it},valueRange=1f..8f,steps=6)
    SettingRow("仅 Wi-Fi 下载",if(wifiOnly)"开启" else "关闭",action={wifiOnly=!wifiOnly})
    SettingRow("速度限制",limit,action={limit=if(limit=="不限速")"2 MB/s" else "不限速"})
    SettingRow("输出目录","使用系统文件夹选择器（待接入）")
   }
   SettingsSection("外观") {
    Text("主题模式",style=MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf(AppThemeMode.SYSTEM,AppThemeMode.LIGHT,AppThemeMode.DARK,AppThemeMode.OLED).forEach{m->QualityChip(when(m){AppThemeMode.SYSTEM->"跟随";AppThemeMode.LIGHT->"浅色";AppThemeMode.DARK->"深色";AppThemeMode.OLED->"纯黑"},themeMode==m,{onThemeChange(m)})}}
    SettingRow("动态取色",if(dynamicColor)"开启" else "关闭",action={onDynamicColorChange(!dynamicColor)})
    Text("强调色",style=MaterialTheme.typography.labelLarge)\n    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){\n     listOf(null,BrandCyan,AccentTeal,AccentIndigo).forEachIndexed{index,color->\n      FilterChip(selected=accent==color,onClick={onAccentChange(color)},label={Text(listOf("默认","青蓝","青绿","靛蓝")[index])})\n     }\n    }
   }
   SettingsSection("高级与隐私") { SettingRow("yt-dlp 参数","安全白名单策略");SettingRow("诊断日志","本地脱敏");SettingRow("清理缓存","") }
   SettingsSection("关于") { SettingRow("本地任务记录","$taskCount 项");SettingRow("许可与合规","GPL-3.0 · 不支持 DRM / 付费绕过");SettingRow("隐私政策","不上传账号凭证") }
  }
 }
}
@Composable private fun SettingsSection(title:String,content:@Composable ColumnScope.()->Unit){Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Text(title,style=MaterialTheme.typography.titleMedium);Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface,border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)}}}
@Composable private fun SettingRow(title:String,value:String,action:(()->Unit)?=null){Row(Modifier.fillMaxWidth().then(if(action!=null)Modifier.heightIn(min=40.dp) else Modifier),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text(title,style=MaterialTheme.typography.bodyMedium);if(action!=null)TextButton(onClick=action){Text(value.ifBlank{"设置"})}else Text(value,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
