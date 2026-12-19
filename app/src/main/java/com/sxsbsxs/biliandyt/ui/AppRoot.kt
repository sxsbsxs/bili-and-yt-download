package com.sxsbsxs.biliandyt.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.DownloadManager
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.ui.theme.LocalDownloadColors
import kotlinx.coroutines.launch

private enum class MainTab(val label: String, val symbol: String) {
    HOME("首页", "⌂"),
    QUEUE("队列", "↓"),
    COMPLETED("已完成", "✓"),
    SETTINGS("设置", "⚙")
}

@Composable
fun AppRoot(repository: DownloadRepository, manager: DownloadManager, sharedUrl: String?) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var url by remember(sharedUrl) { mutableStateOf(sharedUrl.orEmpty()) }
    var message by remember { mutableStateOf<String?>(null) }
    val tasks by repository.observeTasks().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    fun runAction(action: suspend () -> Unit) {
        scope.launch {
            message = null
            try {
                action()
            } catch (failure: Exception) {
                message = failure.message ?: "操作失败，请稍后重试"
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                MainTab.entries.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Text(tab.symbol, fontSize = 21.sp) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { insets ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(insets)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (MainTab.entries[selectedTab]) {
                MainTab.HOME -> HomeScreen(
                    url = url,
                    onUrlChange = { url = it },
                    tasks = tasks,
                    message = message,
                    onAdd = {
                        val submitted = url.trim()
                        runAction {
                            val added = manager.enqueueAll(submitted)
                            url = ""
                            message = "已识别并加入 " + added.size + " 条任务；每条链接独立解析和下载。"
                        }
                    },
                    onOpenQueue = { selectedTab = 1 }
                )
                MainTab.QUEUE -> QueueScreen(
                    tasks = tasks.filter { it.status !in setOf(DownloadStatus.COMPLETED, DownloadStatus.CANCELLED) },
                    message = message,
                    onPause = { id -> runAction { manager.pause(id) } },
                    onResume = { id -> runAction { manager.resume(id) } },
                    onRetry = { id -> runAction { manager.retry(id) } },
                    onCancel = { id -> runAction { manager.cancel(id) } },
                    onDelete = { id -> runAction { manager.delete(id, false) } }
                )
                MainTab.COMPLETED -> CompletedScreen(
                    tasks = tasks.filter { it.status == DownloadStatus.COMPLETED },
                    onDelete = { id -> runAction { manager.delete(id, false) } }
                )
                MainTab.SETTINGS -> SettingsScreen(taskCount = tasks.size)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    tasks: List<DownloadTask>,
    message: String?,
    onAdd: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val recent = tasks.sortedByDescending { it.updatedAt }.take(3)
    val detectedLinks = remember(url) { runCatching { LinkInputParser.extractUrls(url).size }.getOrDefault(0) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("解析下载", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "支持 Bilibili、YouTube 与其他站点链接",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("视频链接", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = url,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("粘贴分享文字、多个网址或 BV / av 号") },
                        minLines = 3,
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = RoundedCornerShape(12.dp)
                    )
                    if (detectedLinks > 0) {
                        Text(
                            "已识别 " + detectedLinks + " 条链接 · 支持混合文字、换行和连续粘贴",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(
                        onClick = onAdd,
                        enabled = detectedLinks > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (detectedLinks > 1) "批量加入 " + detectedLinks + " 条任务" else "解析并加入下载队列")
                    }
                    message?.let { InlineNotice(it) }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("最近任务", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onOpenQueue) { Text("查看全部") }
            }
        }
        if (recent.isEmpty()) {
            item { EmptyState("粘贴视频链接开始", "任务保存后会出现在下载队列中。") }
        } else {
            items(recent, key = { "recent-${it.id}" }) { task -> TaskRow(task) }
        }
        item { EngineAvailabilityNotice() }
    }
}

@Composable
private fun QueueScreen(
    tasks: List<DownloadTask>,
    message: String?,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val groups = listOf(
        "正在处理" to tasks.filter { it.status in setOf(DownloadStatus.FETCHING_INFO, DownloadStatus.DOWNLOADING, DownloadStatus.MERGING) },
        "等待队列" to tasks.filter { it.status in setOf(DownloadStatus.PENDING, DownloadStatus.READY, DownloadStatus.QUEUED) },
        "已暂停" to tasks.filter { it.status == DownloadStatus.PAUSED },
        "失败" to tasks.filter { it.status == DownloadStatus.FAILED }
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("下载队列", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text("${tasks.size} 个未完成任务", color = MaterialTheme.colorScheme.onSurfaceVariant)
            message?.let { InlineNotice(it) }
        }
        groups.forEach { (title, group) ->
            if (group.isNotEmpty()) {
                item { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(group, key = { it.id }) { task ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TaskRow(task)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            when (task.status) {
                                DownloadStatus.DOWNLOADING -> TextButton(onClick = { onPause(task.id) }) { Text("暂停") }
                                DownloadStatus.PAUSED -> TextButton(onClick = { onResume(task.id) }) { Text("继续") }
                                DownloadStatus.FAILED -> TextButton(onClick = { onRetry(task.id) }) { Text("重试") }
                                DownloadStatus.QUEUED, DownloadStatus.PENDING, DownloadStatus.READY -> TextButton(onClick = { onCancel(task.id) }) { Text("取消") }
                                else -> Unit
                            }
                            TextButton(onClick = { onDelete(task.id) }) { Text("删除任务") }
                        }
                    }
                }
            }
        }
        if (tasks.isEmpty()) item { EmptyState("暂无下载任务", "从首页粘贴链接，创建新的下载任务。") }
    }
}

@Composable
private fun CompletedScreen(tasks: List<DownloadTask>, onDelete: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("已完成", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text("${tasks.size} 个已完成任务", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(tasks, key = { it.id }) { task ->
            Column {
                TaskRow(task)
                TextButton(onClick = { onDelete(task.id) }) { Text("从历史记录删除") }
            }
        }
        if (tasks.isEmpty()) item { EmptyState("还没有完成的任务", "下载成功的内容会归档在这里。") }
    }
}

@Composable
private fun SettingsScreen(taskCount: Int) {
    var concurrency by remember { mutableFloatStateOf(3f) }
    var wifiOnly by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("设置", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        SettingsGroup("账号与登录") {
            SettingLine("Bilibili", "尚未连接登录流程")
            SettingLine("YouTube", "仅计划使用应用内 WebView Cookie 登录")
        }
        SettingsGroup("下载偏好") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("最大并发任务")
                Text(concurrency.toInt().toString(), fontWeight = FontWeight.SemiBold)
            }
            Slider(value = concurrency, onValueChange = { concurrency = it }, valueRange = 1f..8f, steps = 6)
            SettingLine("仅 Wi-Fi 下载", if (wifiOnly) "开启" else "关闭", onClick = { wifiOnly = !wifiOnly })
            SettingLine("输出目录", "尚未配置")
        }
        SettingsGroup("外观与隐私") {
            SettingLine("主题", "跟随系统（主题选择器待接入）")
            SettingLine("隐私保护", "Cookie 使用独立加密存储；不写入普通日志")
        }
        SettingsGroup("关于") {
            SettingLine("本地任务记录", "${taskCount} 项")
            SettingLine("合规范围", "不支持 DRM 破解、付费内容或权限绕过")
        }
    }
}

@Composable
private fun TaskRow(task: DownloadTask) {
    val semantic = LocalDownloadColors.current
    val statusColor = when (task.status) {
        DownloadStatus.FAILED -> semantic.error
        DownloadStatus.PAUSED -> semantic.warning
        DownloadStatus.COMPLETED -> semantic.success
        DownloadStatus.MERGING -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    task.title ?: task.sourceUrl,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(task.sourceType.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(statusLabel(task.status), color = statusColor, style = MaterialTheme.typography.labelMedium)
                Text(
                    if (task.totalBytes != null && task.totalBytes > 0) "${task.progress.toInt()}%" else formatBytes(task.downloadedBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (task.status == DownloadStatus.DOWNLOADING || task.progress > 0f) {
                LinearProgressIndicator(
                    progress = { (task.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
            task.errorMessage?.let { Text(it, color = semantic.error, style = MaterialTheme.typography.bodySmall) }
            if (task.quality != null || task.format != null) {
                Text(
                    listOfNotNull(task.quality, task.format, task.codec).joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun EngineAvailabilityNotice() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("引擎接入状态", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "Bilibili 原生引擎支持 BV / av、b23.tv 与 bili2233.cn 分享链接，并可处理 DURL 与 DASH 音视频合并。其他站点由 yt-dlp 处理；下载任务由 WorkManager 持久化调度。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingLine(title: String, value: String, onClick: (() -> Unit)? = null) {
    if (onClick == null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title)
                Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, description: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun InlineNotice(message: String) {
    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

private fun statusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.PENDING -> "等待处理"
    DownloadStatus.FETCHING_INFO -> "正在解析"
    DownloadStatus.READY -> "已就绪"
    DownloadStatus.QUEUED -> "队列中"
    DownloadStatus.DOWNLOADING -> "下载中"
    DownloadStatus.PAUSED -> "已暂停"
    DownloadStatus.MERGING -> "合并中"
    DownloadStatus.COMPLETED -> "已完成"
    DownloadStatus.FAILED -> "下载失败"
    DownloadStatus.CANCELLED -> "已取消"
}

private fun formatBytes(value: Long): String = when {
    value >= 1024L * 1024L -> "${"%.1f".format(value / (1024.0 * 1024.0))} MB"
    value >= 1024L -> "${"%.1f".format(value / 1024.0)} KB"
    else -> "$value B"
}
