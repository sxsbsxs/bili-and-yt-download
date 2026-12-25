package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.theme.AppThemeMode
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
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("媒体下载器", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.weight(1f))
                if (pagerState.currentPage < 2) {
                    TextButton(onClick = onFinish) { Text("跳过") }
                }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (page) {
                        0 -> {
                            WelcomeIllustration(Icons.Outlined.Download)
                            Text("粘贴或分享，即可下载", style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("支持多平台原生解析与 1000+ 通用站点。把链接分享或粘贴进来，就能在底部卡片或首页一键下载。",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center)
                            OnboardingBullet("格式自由", "视频、仅音频、具体码率与封装容器随心切换")
                            OnboardingBullet("队列与定时", "批量加入播放列表、定时开始、失败自动重试")
                            OnboardingBullet("追更监控", "订阅频道和播放列表，新内容自动下载")
                        }
                        1 -> {
                            WelcomeIllustration(Icons.Outlined.Tune)
                            Text("按你的习惯输出", style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("先选一个最常用的偏好，之后随时可在设置中修改。",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text("默认画质", style = MaterialTheme.typography.labelLarge)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("2160P", "1080P", "720P", "BEST").forEach { q ->
                                            FilterChip(selected = defaultQuality == q, onClick = { onDefaultQualityChange(q) },
                                                label = { Text(q) })
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("仅在 Wi-Fi 下下载", style = MaterialTheme.typography.bodyLarge)
                                            Text("避免使用移动数据产生流量费用", style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(wifiOnly, onWifiOnlyChange)
                                    }
                                    Text("外观", style = MaterialTheme.typography.labelLarge)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(AppThemeMode.SYSTEM to "跟随系统", AppThemeMode.LIGHT to "浅色", AppThemeMode.DARK to "深色")
                                            .forEach { (mode, label) ->
                                                FilterChip(selected = themeMode == mode, onClick = { onThemeChange(mode) },
                                                    label = { Text(label) })
                                            }
                                    }
                                }
                            }
                        }
                        2 -> {
                            WelcomeIllustration(Icons.Outlined.AccountCircle)
                            Text("解锁更高画质与会员内容", style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("登录平台账号可获取更高画质与会员清晰度，导入网页 Cookie 可通过部分访问验证。所有凭证仅加密保存在本机。",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center)
                            OutlinedButton(onClick = onBiliLogin, modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(16.dp)) { Text("前往扫码登录") }
                            Text("请仅下载你有权保存的内容，并遵守来源网站的服务条款。",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    repeat(3) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            Modifier.padding(horizontal = 4.dp)
                                .size(width = if (active) 24.dp else 8.dp, height = 8.dp)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape
                                )
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (pagerState.currentPage > 0) {
                        TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
                            Text("上一步")
                        }
                    } else Spacer(Modifier.width(64.dp))
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (pagerState.currentPage < 2) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            } else onFinish()
                        },
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text(if (pagerState.currentPage < 2) "下一步" else "开始使用") }
                }
            }
        }
    }
}

@Composable
private fun WelcomeIllustration(icon: ImageVector) {
    Surface(
        modifier = Modifier.size(104.dp),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun OnboardingBullet(title: String, desc: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
