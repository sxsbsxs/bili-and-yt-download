package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.ui.components.*
import com.sxsbsxs.biliandyt.ui.theme.Dimens

@Composable
fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    tasks: List<DownloadTask>,
    message: String?,
    biliLoginSaved: Boolean,
    youtubeLoginSaved: Boolean,
    onAdd: () -> Unit,
    onQueue: () -> Unit,
    onBiliLogin: () -> Unit,
    onYoutubeLogin: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val links = remember(url) {
        runCatching { LinkInputParser.extractUrls(url) }.getOrDefault(emptyList())
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Dimens.pageHorizontal, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("解析下载", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "粘贴链接，先读取源站信息，再选择格式和下载范围。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("添加视频链接", style = MaterialTheme.typography.titleLarge)
                        if (links.isNotEmpty()) AssistChip(onClick = {}, label = { Text("${links.size} 条") })
                    }
                    OutlinedTextField(
                        value = url,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("粘贴分享文案、网址、BV / av 号；支持多条") },
                        minLines = 3,
                        maxLines = 5,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = MaterialTheme.shapes.medium,
                        trailingIcon = {
                            if (url.isNotEmpty()) TextButton(onClick = { onUrlChange("") }) { Text("清空") }
                        }
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TonalButton("粘贴", onClick = { clipboard.getText()?.text?.let(onUrlChange) })
                        Text(
                            if (links.isNotEmpty()) "识别到 ${links.size} 条有效链接"
                            else "支持混合文字、连续链接和分享短链",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PrimaryButton(
                        if (links.size > 1) "下一步：解析 ${links.size} 条链接" else "下一步：解析链接",
                        onClick = onAdd,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = links.isNotEmpty()
                    )
                    message?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item { Text("账号与站点", style = MaterialTheme.typography.titleLarge) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LoginBanner(
                    "Bilibili",
                    if (biliLoginSaved) "已登录 · 凭证加密保存在本机" else "未登录 · 部分清晰度需要登录",
                    if (biliLoginSaved) "重新登录" else "登录",
                    onBiliLogin
                )
                LoginBanner(
                    "YouTube",
                    if (youtubeLoginSaved) "已保存登录凭证 · 可访问需要登录的视频" else "未登录 · 可下载公开可访问的视频",
                    if (youtubeLoginSaved) "重新登录" else "登录",
                    onYoutubeLogin
                )
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("最近任务", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onQueue) { Text("查看队列") }
            }
        }
        if (tasks.isEmpty()) {
            item { EmptyState("还没有下载任务", "粘贴视频链接，选择源站格式后开始下载。") }
        } else {
            items(tasks.sortedByDescending { it.updatedAt }.take(3), key = { it.id }) {
                DownloadQueueItem(it)
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("双引擎下载", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Bilibili 使用原生解析与下载引擎；YouTube 使用嵌入式 yt-dlp。两端任务共享队列和文件管理。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
