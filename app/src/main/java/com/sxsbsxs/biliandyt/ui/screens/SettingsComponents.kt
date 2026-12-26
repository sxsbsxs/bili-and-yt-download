package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.components.InkPanel
import com.sxsbsxs.biliandyt.ui.components.StudioEyebrow
import com.sxsbsxs.biliandyt.ui.theme.InkBlue
import com.sxsbsxs.biliandyt.ui.theme.InkLine
import com.sxsbsxs.biliandyt.ui.theme.InkMuted
import com.sxsbsxs.biliandyt.ui.theme.InkText

internal enum class SettingsPage(val title: String, val subtitle: String, val icon: ImageVector) {
    APPEARANCE("外观与常规", "主题模式、动态取色与强调色", Icons.Outlined.Palette),
    FOLDERS("目录", "音乐/视频保存位置、子目录与文件名模板", Icons.Outlined.Folder),
    DOWNLOAD("下载", "画质、并发数、重复任务与下载行为", Icons.Outlined.Download),
    NETWORK("网络", "代理、IPv4、请求头、超时与限速", Icons.Outlined.Wifi),
    PROCESSING("媒体处理", "音频、视频、字幕、封面与元数据", Icons.Outlined.VideoFile),
    UPDATING("更新", "应用版本、yt-dlp 运行时与组件", Icons.Outlined.Update),
    ADVANCED("高级", "解析参数、PO Token、备份与开发者选项", Icons.Outlined.Tune),
    ABOUT("关于", "版本、许可与开源项目信息", Icons.Outlined.Info),
    ACCOUNTS("登录与授权", "扫码登录与网页 Cookie 管理", Icons.Outlined.AccountCircle)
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
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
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
                    page.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(page.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                summary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun SettingsSectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
    )
}

@Composable
internal fun SettingsHeroCard(
    defaultQuality: String,
    themeLabel: String,
    accountCount: Int,
    dynamicColor: Boolean,
    taskCount: Int
) {
    InkPanel(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioEyebrow("ACTIVE PROFILE", color = InkBlue)
                Text(
                    "按你的方式，\n整理每一次下载。",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkText
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ProfileStat("默认画质", defaultQuality, Modifier.weight(1f))
                Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(36.dp).background(InkLine))
                ProfileStat("外观", themeLabel, Modifier.weight(1f))
                Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(36.dp).background(InkLine))
                ProfileStat("已配置账号", "${accountCount} / 2", Modifier.weight(1f))
            }
            Text(
                "${if (dynamicColor) "跟随壁纸动态取色" else "固定编辑色板"} · $taskCount 条任务记录 · 所有设置保存在本机",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted
            )
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = InkText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted, maxLines = 1)
    }
}

@Composable
internal fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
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
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                detail,
                style = MaterialTheme.typography.labelSmall,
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
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(8.dp).clip(RoundedCornerShape(999.dp)).background(
                if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
        )
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Surface(
            shape = MaterialTheme.shapes.small,
            color = if (connected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                value,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = if (connected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun InfoRow(title: String, value: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
