package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.components.EditorialSectionHeader
import com.sxsbsxs.biliandyt.ui.components.InkPanel
import com.sxsbsxs.biliandyt.ui.components.MetricNumber
import com.sxsbsxs.biliandyt.ui.components.StudioEyebrow
import com.sxsbsxs.biliandyt.ui.theme.EditorialEyebrowStyle
import com.sxsbsxs.biliandyt.ui.theme.Ink
import com.sxsbsxs.biliandyt.ui.theme.InkBlue
import com.sxsbsxs.biliandyt.ui.theme.InkLine
import com.sxsbsxs.biliandyt.ui.theme.InkMuted
import com.sxsbsxs.biliandyt.ui.theme.InkText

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
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        MoreHeaderCard(versionName, activeCount, completedCount, logCount, onOpenQueue, onOpenDownloads, onOpenLogs)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EditorialSectionHeader(title = "快捷控制台", eyebrow = "WORKSPACE")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BentoActionTile(
                    icon = Icons.Outlined.Downloading,
                    title = "下载队列",
                    meta = "等待、进行中与暂停",
                    onClick = onOpenQueue,
                    modifier = Modifier.weight(1f),
                    highlighted = activeCount > 0
                )
                BentoActionTile(
                    icon = Icons.Outlined.Download,
                    title = "下载记录",
                    meta = "历史文件与任务详情",
                    onClick = onOpenDownloads,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BentoActionTile(
                    icon = Icons.Outlined.Notes,
                    title = "运行日志",
                    meta = "解析与下载诊断",
                    onClick = onOpenLogs,
                    modifier = Modifier.weight(1f)
                )
                BentoActionTile(
                    icon = Icons.Outlined.Settings,
                    title = "设置",
                    meta = "外观、网络与引擎",
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        MoreSection("来源与自动化", "SOURCES") {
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

        MoreSection("高级工具", "TOOLBOX") {
            MoreActionRow(
                Icons.Outlined.Code, "命令模板", "保存常用的附加参数组合",
                onOpenCommandTemplates, showDivider = true
            )
            MoreActionRow(
                Icons.Outlined.Terminal, "终端", "直接运行诊断命令与查看输出",
                onOpenTerminal
            )
        }

        MoreSection("应用与系统", "APPLICATION") {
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
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StudioEyebrow("ABOUT")
                    Text("关于媒体下载器", style = MaterialTheme.typography.headlineSmall)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Download, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Column {
                                Text("媒体下载器", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "版本 $versionName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("关闭") }
            },
            dismissButton = {
                TextButton(onClick = { uriHandler.openUri("https://github.com/sxsbsxs/video-downloader") }) {
                    Text("打开项目主页")
                }
            }
        )
    }
}

@Composable
private fun MoreHeaderCard(
    versionName: String,
    activeCount: Int,
    completedCount: Int,
    logCount: Int,
    onOpenQueue: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLogs: () -> Unit
) {
    InkPanel(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                        .background(InkText.copy(alpha = 0.09f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Download, contentDescription = null,
                        tint = InkText, modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("媒体下载器", style = MaterialTheme.typography.titleMedium, color = InkText)
                    Text("PRIVATE MEDIA STUDIO", style = EditorialEyebrowStyle, color = InkMuted)
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = InkText.copy(alpha = 0.07f),
                    border = BorderStroke(1.dp, InkLine)
                ) {
                    Text(
                        "v$versionName",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkText,
                        maxLines = 1
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "掌控每一次\n下载与归档。",
                    style = MaterialTheme.typography.displaySmall,
                    color = InkText
                )
                Text(
                    "本地处理 · 无广告 · 无遥测",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderMetric(
                    value = activeCount.toString(),
                    label = "进行中",
                    onClick = onOpenQueue,
                    modifier = Modifier.weight(1f)
                )
                HeaderMetricDivider()
                HeaderMetric(
                    value = completedCount.toString(),
                    label = "已完成",
                    onClick = onOpenDownloads,
                    modifier = Modifier.weight(1f)
                )
                HeaderMetricDivider()
                HeaderMetric(
                    value = logCount.toString(),
                    label = "日志",
                    onClick = onOpenLogs,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeaderMetric(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = InkText)
        Text(label, style = EditorialEyebrowStyle, color = InkMuted)
    }
}

@Composable
private fun HeaderMetricDivider() {
    Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(38.dp).background(InkLine))
}

@Composable
private fun BentoActionTile(
    icon: ImageVector,
    title: String,
    meta: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(142.dp),
        shape = RoundedCornerShape(24.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(
                        if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon, contentDescription = null,
                        tint = if (highlighted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(
                        if (highlighted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = if (highlighted) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MoreSection(eyebrow: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(title = title, eyebrow = eyebrow)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(Modifier.padding(6.dp), content = content)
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
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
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
                modifier = Modifier.size(19.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 64.dp, end = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.68f)
            )
        }
    }
}
