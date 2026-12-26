package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        MoreHeaderCard(versionName, activeCount, completedCount, logCount)

        MoreSection("任务与工具") {
            MoreActionRow(
                Icons.Outlined.Downloading, "下载队列", "管理等待、进行中与暂停的任务",
                onOpenQueue, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Download, "下载记录", "查看历史任务、文件与失败原因",
                onOpenDownloads, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Notes, "运行日志", "$logCount 条可检索的本地解析与下载日志",
                onOpenLogs, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Code, "命令模板", "保存常用的附加参数组合",
                onOpenCommandTemplates, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Terminal, "终端", "直接运行诊断命令与查看输出",
                onOpenTerminal
            )
        }

        MoreSection("来源与自动化") {
            MoreActionRow(
                Icons.Outlined.RssFeed, "订阅源监控", "追踪频道与播放列表的新内容",
                onOpenObserveSources, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.AccountCircle, "Cookie 管理", "加密保存网页登录与来源凭证",
                onOpenCookies, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Tune, "扫码登录", "哔哩哔哩与其他平台的授权入口",
                onOpenQrLogin
            )
        }

        MoreSection("应用") {
            MoreActionRow(
                Icons.Outlined.Settings, "设置", "外观、下载、网络、媒体处理与高级选项",
                onOpenSettings, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Update, "更新与组件", "应用版本、yt-dlp 运行时与依赖",
                onOpenUpdates, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Info, "新手引导", "重新查看核心功能与隐私说明",
                onOpenOnboarding, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Info, "关于", "版本 $versionName · 开源许可与项目主页",
                { showAbout = true }
            )
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("关于媒体下载器", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Download, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    "媒体下载器", style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "版本 $versionName", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .78f)
                                )
                            }
                        }
                    }
                    Text(
                        "部分来源使用原生 Kotlin 解析与音视频封装，其余站点通过内置通用解析引擎处理。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "应用 GPL-3.0；Cookie 与 PO Token 流程参考并适配自 YTDLnis。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
private fun MoreHeaderCard(versionName: String, activeCount: Int, completedCount: Int, logCount: Int) {
    val context = androidx.compose.ui.platform.LocalContext.current
    fun openQueue() = Unit
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                    )
                )
            ).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(17.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Download, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "媒体下载器",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            Modifier.size(6.dp).clip(RoundedCornerShape(999.dp))
                                .background(com.sxsbsxs.biliandyt.ui.theme.LocalDownloadColors.current.success)
                        )
                        Text(
                            "本地处理 · 无广告 · 无遥测",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "v$versionName",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoreMetric("进行中", activeCount.toString(), Modifier.weight(1f))
                MoreMetric("已完成", completedCount.toString(), Modifier.weight(1f))
                MoreMetric("日志", logCount.toString(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MoreMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MoreSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(Modifier.padding(4.dp), content = content)
        }
    }
}

@Composable
private fun MoreActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    showDivider: Boolean = false
) {
    Column {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Outlined.ChevronRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 62.dp, end = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .72f)
            )
        }
    }
}
