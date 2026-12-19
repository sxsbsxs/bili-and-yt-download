package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.components.QualityChip
import com.sxsbsxs.biliandyt.ui.theme.AccentIndigo
import com.sxsbsxs.biliandyt.ui.theme.AccentTeal
import com.sxsbsxs.biliandyt.ui.theme.AppThemeMode
import com.sxsbsxs.biliandyt.ui.theme.BrandCyan

@Composable
fun SettingsScreen(
    taskCount:Int,
    themeMode:AppThemeMode,
    onThemeChange:(AppThemeMode)->Unit,
    dynamicColor:Boolean,
    onDynamicColorChange:(Boolean)->Unit,
    accent:Color?,
    onAccentChange:(Color?)->Unit,
    maxConcurrent:Int,
    onConcurrencyChange:(Int)->Unit,
    wifiOnly:Boolean,
    onWifiOnlyChange:(Boolean)->Unit
) {
    var limit by remember { mutableStateOf("不限速") }
    Column(Modifier.fillMaxSize()) {
        Text("设置",Modifier.padding(start=16.dp,top=20.dp,bottom=12.dp),style=MaterialTheme.typography.headlineMedium)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            SettingsSection("账号与登录") {
                SettingRow("Bilibili","登录状态由账号模块提供")
                SettingRow("YouTube","仅使用应用内 WebView Cookie 登录")
            }
            SettingsSection("下载") {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("并发任务数（仅保存偏好，调度器尚未读取）")
                    Text(maxConcurrent.toString(),style=MaterialTheme.typography.labelLarge)
                }
                Slider(value=maxConcurrent.toFloat(),onValueChange={onConcurrencyChange(it.toInt().coerceIn(1,8))},valueRange=1f..8f,steps=6)
                SettingRow("仅 Wi-Fi（当前未约束下载网络）",if(wifiOnly)"偏好开启" else "偏好关闭",action={onWifiOnlyChange(!wifiOnly)})
                SettingRow("速度限制",limit,action={limit=if(limit=="不限速")"2 MB/s" else "不限速"})
                SettingRow("输出目录","系统文件夹选择器待接入")
            }
            SettingsSection("外观") {
                Text("主题模式",style=MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    listOf(AppThemeMode.SYSTEM,AppThemeMode.LIGHT,AppThemeMode.DARK,AppThemeMode.OLED).forEach { mode ->
                        QualityChip(when(mode){AppThemeMode.SYSTEM->"跟随";AppThemeMode.LIGHT->"浅色";AppThemeMode.DARK->"深色";AppThemeMode.OLED->"纯黑"},themeMode==mode,{onThemeChange(mode)})
                    }
                }
                SettingRow("动态取色",if(dynamicColor)"开启" else "关闭",action={onDynamicColorChange(!dynamicColor)})
                Text("强调色",style=MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(null,BrandCyan,AccentTeal,AccentIndigo).forEachIndexed { index,color ->
                        FilterChip(selected=accent==color,onClick={onAccentChange(color)},label={Text(listOf("默认","青蓝","青绿","靛蓝")[index])})
                    }
                }
            }
            SettingsSection("高级与隐私") {
                SettingRow("yt-dlp 参数","安全白名单策略")
                SettingRow("诊断日志","本地脱敏")
                SettingRow("Cookie 管理","凭证仅保存在本机")
            }
            SettingsSection("关于") {
                SettingRow("本地任务记录","$taskCount 项")
                SettingRow("许可与合规","GPL-3.0 · 不支持 DRM / 付费绕过")
                SettingRow("隐私政策","不上传账号凭证")
            }
        }
    }
}

@Composable
private fun SettingsSection(title:String,content:@Composable ColumnScope.()->Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(title,style=MaterialTheme.typography.titleMedium)
        Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
        }
    }
}

@Composable
private fun SettingRow(title:String,value:String,action:(()->Unit)?=null) {
    Row(Modifier.fillMaxWidth().heightIn(min=40.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        Text(title,style=MaterialTheme.typography.bodyMedium)
        if(action!=null) TextButton(onClick=action){Text(value.ifBlank{"设置"})}
        else Text(value,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
