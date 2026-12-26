package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.components.InkPanel
import com.sxsbsxs.biliandyt.ui.components.InkQuietButton
import com.sxsbsxs.biliandyt.ui.components.StudioEyebrow
import com.sxsbsxs.biliandyt.ui.theme.AppThemeMode
import com.sxsbsxs.biliandyt.ui.theme.EditorialEyebrowStyle
import com.sxsbsxs.biliandyt.ui.theme.InkBlue
import com.sxsbsxs.biliandyt.ui.theme.InkLine
import com.sxsbsxs.biliandyt.ui.theme.InkMuted
import com.sxsbsxs.biliandyt.ui.theme.InkRaised
import com.sxsbsxs.biliandyt.ui.theme.InkText
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    defaultQuality: String,
    onDefaultQualityChange: (String) -> Unit,
    wifiOnly: Boolean,
    onWifiOnlyChange: (Boolean) -> Unit,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit,
    onBiliLogin: () -> Unit,
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.onSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Download, contentDescription = null,
                        tint = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("媒体下载器", style = MaterialTheme.typography.titleSmall)
                    Text("PRIVATE MEDIA STUDIO", style = EditorialEyebrowStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "0${pagerState.currentPage + 1} / 03",
                    style = EditorialEyebrowStyle,
                    color = MaterialTheme.colorScheme.primary
                )
                if (pagerState.currentPage < 2) {
                    TextButton(onClick = onFinish) { Text("跳过", style = MaterialTheme.typography.labelLarge) }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    when (page) {
                        0 -> WelcomePage()
                        1 -> PreferencesPage(
                            defaultQuality = defaultQuality,
                            onDefaultQualityChange = onDefaultQualityChange,
                            wifiOnly = wifiOnly,
                            onWifiOnlyChange = onWifiOnlyChange,
                            themeMode = themeMode,
                            onThemeChange = onThemeChange
                        )
                        2 -> AccountPage(onBiliLogin = onBiliLogin)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(3) { index ->
                                val active = pagerState.currentPage == index
                                val width by animateDpAsState(if (active) 30.dp else 8.dp, label = "onboarding-dot")
                                Box(
                                    Modifier.size(width = width, height = 8.dp).background(
                                        if (active) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        CircleShape
                                    )
                                )
                            }
                        }
                        Text(
                            when (pagerState.currentPage) {
                                0 -> "链接、格式、队列，一步到位"
                                1 -> "随时可在设置中调整"
                                else -> "所有凭证都只保存在本机"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (pagerState.currentPage > 0) {
                        TextButton(onClick = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }) { Text("上一步") }
                        Spacer(Modifier.width(4.dp))
                    }
                    Button(
                        onClick = {
                            if (pagerState.currentPage < 2) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            } else onFinish()
                        },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(start = 20.dp, end = 14.dp)
                    ) {
                        Text(if (pagerState.currentPage < 2) "继续" else "开始使用", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    InkPanel(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            StudioEyebrow("01 · INTAKE", color = InkBlue)
            Text(
                "把喜欢的内容，\n留在本地。",
                style = MaterialTheme.typography.displaySmall,
                color = InkText
            )
            Text(
                "粘贴链接、分享文本或整段播放列表，解析后可自由选择画质、音轨与封装。",
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = InkRaised.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, InkLine)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FormatSlip("4K", "2160P · H.264 / HEVC", "VIDEO")
                    FormatSlip("1080P", "高码率 · MP4", "VIDEO")
                    FormatSlip("FLAC", "无损音轨 · 仅音频", "AUDIO")
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioFeature(
            number = "01",
            title = "一次解析，多种输出",
            detail = "视频、仅音频、具体码率与封装容器随心切换。"
        )
        StudioFeature(
            number = "02",
            title = "批量与自动追更",
            detail = "播放列表入队、定时开始，失败自动重试。"
        )
        StudioFeature(
            number = "03",
            title = "独立引擎，本机处理",
            detail = "原生 Bilibili 解析 + 通用 yt-dlp 引擎。"
        )
    }
}

@Composable
private fun FormatSlip(badge: String, note: String, tag: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF080C12).copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(InkText.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = InkBlue, modifier = Modifier.size(16.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(badge, style = MaterialTheme.typography.titleSmall, color = InkText)
            Text(note, style = MaterialTheme.typography.labelSmall, color = InkMuted)
        }
        Text(tag, style = EditorialEyebrowStyle, color = InkMuted)
    }
}

@Composable
private fun StudioFeature(number: String, title: String, detail: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            number,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(28.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PreferencesPage(
    defaultQuality: String,
    onDefaultQualityChange: (String) -> Unit,
    wifiOnly: Boolean,
    onWifiOnlyChange: (Boolean) -> Unit,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioEyebrow("02 · TASTE")
        Text("按你的习惯\n输出。", style = MaterialTheme.typography.displaySmall)
        Text(
            "先选一个最常用的偏好，之后随时可在设置中修改。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("默认画质", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("2160P", "1080P", "720P", "BEST").forEach { q ->
                        QualityPill(
                            label = q,
                            selected = defaultQuality == q,
                            onClick = { onDefaultQualityChange(q) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("仅在 Wi-Fi 下下载", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "避免使用移动数据产生流量费用",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(wifiOnly, onWifiOnlyChange)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("外观", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AppThemeMode.SYSTEM to "跟随系统",
                        AppThemeMode.LIGHT to "浅色",
                        AppThemeMode.DARK to "深色"
                    ).forEach { (mode, label) ->
                        QualityPill(
                            label = label,
                            selected = themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Outlined.Search, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                "设置支持全文搜索：画质、字幕、代理、PO Token 都能快速找到。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QualityPill(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(13.dp),
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AccountPage(onBiliLogin: () -> Unit) {
    InkPanel(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            StudioEyebrow("03 · ACCOUNT", color = InkBlue)
            Text(
                "解锁更高画质\n与会员内容。",
                style = MaterialTheme.typography.displaySmall,
                color = InkText
            )
            Text(
                "登录后可使用平台的会员清晰度，并导入网页 Cookie 通过部分访问验证。所有凭证仅加密保存在本机。",
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InkBenefit("更高画质与会员清晰度")
                InkBenefit("网页 Cookie 在设备内加密保存")
                InkBenefit("随时退出并清除全部凭证")
            }
            InkQuietButton(
                text = "前往扫码登录中心",
                onClick = onBiliLogin,
                icon = Icons.Outlined.Lock,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("尊重创作者与平台规则", style = MaterialTheme.typography.titleSmall)
            Text(
                "请仅下载你有权保存的内容，并遵守来源网站的服务条款。应用不包含广告、统计或遥测。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InkBenefit(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(InkText.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = InkBlue, modifier = Modifier.size(13.dp))
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = InkText)
    }
}
