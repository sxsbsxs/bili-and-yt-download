package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow

internal enum class SettingsPage(val title: String, val subtitle: String, val icon: ImageVector) {
    ACCOUNTS("网站授权", "管理需要登录的网站访问权限", Icons.Outlined.AccountCircle),
    DOWNLOAD("下载任务", "最高画质、并发、队列与重复下载", Icons.Outlined.Download),
    NETWORK("网络与连接", "代理、IPv4、超时、重试和流量限制", Icons.Outlined.Wifi),
    PROCESSING("媒体处理", "视频、音频、字幕、封面和元数据", Icons.Outlined.VideoFile),
    FOLDERS("保存位置与文件名", "输出目录和文件名模板", Icons.Outlined.Folder),
    ADVANCED("高级解析", "播放器兼容、登录验证与开发者选项", Icons.Outlined.Tune),
    APPEARANCE("外观", "主题模式、动态颜色和强调色", Icons.Outlined.Palette),
    UPDATING("更新与组件", "应用版本与 yt-dlp 组件说明", Icons.Outlined.Update),
    ABOUT("关于", "项目、引擎和许可信息", Icons.Outlined.Info)
}

internal fun SettingsPage.searchTerms(): String = when (this) {
    SettingsPage.ACCOUNTS -> "bilibili b站 youtube cookie 登录 登出 账号 账户 授权 二维码 扫码 导入凭证"
    SettingsPage.DOWNLOAD -> "画质 清晰度 自动最佳 best quality 并发 分段数 队列 同时任务 wifi 流量 计费网络 通知 失败 临时文件 归档 重复 覆盖 跳过 下载延迟 sleep"
    SettingsPage.NETWORK -> "代理 proxy ipv4 ipv6 超时 timeout socket 重试 retry 速度 限速 缓冲 buffer 证书 tls 网络 cookies cookie User-Agent header 请求间隔"
    SettingsPage.PROCESSING -> "音频 仅音频 mp3 m4a opus wav flac 码率 编码器 format id 格式排序 容器 mp4 mkv webm 字幕 手动 自动 语言 封面 缩略图 元数据 章节 分章 keyframe 描述 sponsorblock 歌词 lrc 烧录 dearrow"
    SettingsPage.FOLDERS -> "路径 目录 保存位置 文件名 命名 模板 后缀 输出 字符 音频模板 视频模板 按站点分目录 播放列表目录"
    SettingsPage.ADVANCED -> "播放器客户端 player client web safari android tv po token botguard ejs javascript quickjs extractor 参数 格式排序 format sort 命令模板 aria2c"
    SettingsPage.APPEARANCE -> "主题 亮色 暗色 深色 oled 系统 动态颜色 壁纸 强调色 accent"
    SettingsPage.UPDATING -> "版本 更新 release github yt-dlp python 组件 runtime quickjs"
    SettingsPage.ABOUT -> "项目 github 许可 license 开源 使用说明"
}

@Composable
internal fun SettingsEntry(page: SettingsPage, summary: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 70.dp).padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        page.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(page.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingsSectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp, bottom = 3.dp)
    )
}

@Composable
internal fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
                content = content
            )
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun AccountStatusRow(label: String, value: String, connected: Boolean) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 42.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            Modifier.size(9.dp).background(
                if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                CircleShape
            )
        )
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun InfoRow(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlowRowCompat(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}
