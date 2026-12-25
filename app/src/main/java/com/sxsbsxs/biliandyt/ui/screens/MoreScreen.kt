package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Mirrors YTDLnis fragment_more.xml: centered icon + flat 16sp bold icon rows, no group cards. */
@Composable
fun MoreScreen(
    versionName: String,
    activeCount: Int,
    completedCount: Int,
    logCount: Int,
    onOpenDownloads: () -> Unit,
    onOpenQueue: () -> Unit = {},
    onOpenLogs: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenCookies: () -> Unit = onOpenAccounts,
    onOpenQrLogin: () -> Unit = onOpenAccounts,
    onOpenSettings: () -> Unit,
    onOpenUpdates: () -> Unit,
    onCleanup: () -> Unit,
    onOpenCommandTemplates: () -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onOpenObserveSources: () -> Unit = {},
    onOpenOnboarding: () -> Unit = {}
) {
    var showAbout by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)
    ) {
        Surface(
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 22.dp).size(88.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Download, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(46.dp))
            }
        }

        FlatMoreRow(Icons.Outlined.Terminal, "终端") { onOpenTerminal() }
        FlatMoreRow(Icons.Outlined.Notes, "日志") { onOpenLogs() }
        FlatMoreRow(Icons.Outlined.Code, "命令模板") { onOpenCommandTemplates() }
        FlatMoreRow(Icons.Outlined.Download, "下载记录") { onOpenDownloads() }
        FlatMoreRow(Icons.Outlined.Download, "下载队列") { onOpenQueue() }
        FlatMoreRow(Icons.Outlined.AccountCircle, "Cookies") { onOpenCookies() }
        FlatMoreRow(Icons.Outlined.AccountCircle, "扫码登录") { onOpenQrLogin() }
        FlatMoreRow(Icons.Outlined.RssFeed, "订阅源监控") { onOpenObserveSources() }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(8.dp))

        FlatMoreRow(Icons.Outlined.Settings, "设置") { onOpenSettings() }
        FlatMoreRow(Icons.Outlined.Update, "更新与组件") { onOpenUpdates() }
        FlatMoreRow(Icons.Outlined.Info, "新手引导") { onOpenOnboarding() }
        FlatMoreRow(Icons.Outlined.Info, "关于") { showAbout = true }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("关于媒体下载器") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("版本 $versionName", style = MaterialTheme.typography.titleSmall)
                    Text("部分来源使用原生 Kotlin 解析与音视频封装，其余站点通过内置通用解析引擎处理。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("应用 GPL-3.0；Cookie 与 PO Token 流程参考并适配自 YTDLnis。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("关闭") } },
            dismissButton = {
                TextButton(onClick = { uriHandler.openUri("https://github.com/sxsbsxs/video-downloader") }) {
                    Text("打开项目主页")
                }
            }
        )
    }
}

@Composable
private fun FlatMoreRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(28.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
