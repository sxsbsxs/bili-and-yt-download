package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.subscriptions.ObserveSource
import com.sxsbsxs.biliandyt.data.subscriptions.ObserveSourceLogic
import com.sxsbsxs.biliandyt.data.subscriptions.ObserveSourceStore
import com.sxsbsxs.biliandyt.engine.ytdlp.ObserveSourceChecker
import com.sxsbsxs.biliandyt.engine.ytdlp.model.YtDlpPlaylistEntry
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpProbeOptions
import com.sxsbsxs.biliandyt.worker.ObserveSourceScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PendingNewSource(
    val source: ObserveSource,
    val displayTitle: String,
    val entries: List<YtDlpPlaylistEntry>,
    val currentIds: List<String>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObserveSourcesScreen(
    onBack: () -> Unit,
    onEnqueueUrls: (urls: List<String>, audioOnly: Boolean) -> Unit
) {
    val context = LocalContext.current
    val store = remember { ObserveSourceStore(context) }
    val checker = remember { ObserveSourceChecker(context) }
    val scope = rememberCoroutineScope()

    var sources by remember { mutableStateOf(store.load()) }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ObserveSource?>(null) }
    var checkingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var banner by remember { mutableStateOf<String?>(null) }
    var pendingNew by remember { mutableStateOf<List<PendingNewSource>>(emptyList()) }
    var bgEnabled by remember { mutableStateOf(ObserveSourceScheduler.isEnabled(context)) }
    var bgHours by remember { mutableStateOf(ObserveSourceScheduler.intervalHours(context)) }

    fun persist(next: List<ObserveSource>) {
        sources = next
        scope.launch(Dispatchers.IO) { store.save(next) }
    }

    suspend fun runCheck(source: ObserveSource) {
        if (source.id in checkingIds) return
        checkingIds = checkingIds + source.id
        try {
            val info = withContext(Dispatchers.IO) { checker.fetchLatest(source.url) }
            val entries = info.entries
            val currentIds = entries.map { it.id }.filter(String::isNotBlank).distinct()
            val title = source.title.ifBlank { info.title.take(60) }
            val now = System.currentTimeMillis()
            if (source.knownIds.isEmpty()) {
                persist(sources.map {
                    if (it.id == source.id) it.copy(
                        title = title, knownIds = currentIds.take(500),
                        lastCheckedAt = now, lastNewCount = 0
                    ) else it
                })
                banner = "「$title」已记录当前 ${currentIds.size} 条内容作为基线，之后只处理新增内容。"
                return
            }
            val newIds = ObserveSourceLogic.findNewIds(source.knownIds, currentIds).toSet()
            val newEntries = entries.filter { it.id in newIds }.distinctBy { it.id }
            if (newEntries.isEmpty()) {
                persist(sources.map {
                    if (it.id == source.id) it.copy(
                        title = title,
                        knownIds = ObserveSourceLogic.mergeKnownIds(source.knownIds, currentIds),
                        lastCheckedAt = now,
                        lastNewCount = 0
                    ) else it
                })
                banner = "「$title」暂无新增内容（共比对 ${currentIds.size} 条）。"
                return
            }
            if (source.autoDownload) {
                val queued = newEntries.take(20)
                val queuedIds = queued.map { it.id }.toSet()
                onEnqueueUrls(queued.map { it.webpageUrl }.distinct(), source.audioOnly)
                val mergedKnown = if (newEntries.size <= 20) {
                    ObserveSourceLogic.mergeKnownIds(source.knownIds, currentIds)
                } else {
                    (queued.map { it.id } + source.knownIds).distinct().take(500)
                }
                persist(sources.map {
                    if (it.id == source.id) it.copy(
                        title = title,
                        knownIds = mergedKnown,
                        lastCheckedAt = now,
                        lastNewCount = if (newEntries.size <= 20) newEntries.size else queued.filter { it.id in queuedIds }.size
                    ) else it
                })
                banner = if (newEntries.size <= 20) {
                    "「$title」发现 ${newEntries.size} 条新内容，已加入下载队列。"
                } else {
                    "「$title」发现 ${newEntries.size} 条新内容，已加入 ${queued.size} 条；其余会在下次检查时继续入队。"
                }
            } else {
                val pending = PendingNewSource(source, title, newEntries, currentIds)
                pendingNew = pendingNew.filterNot { it.source.id == source.id } + pending
                banner = "「$title」发现 ${newEntries.size} 条新内容，请确认是否加入队列。"
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            banner = "检查失败：${e.message ?: "网络或解析错误"}"
        } finally {
            checkingIds = checkingIds - source.id
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("订阅源监控") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") } },
                actions = {
                    IconButton(
                        onClick = {
                            scope.launch {
                                for (source in sources.filter { it.enabled }) runCheck(source)
                            }
                        },
                        enabled = sources.any { it.enabled } && checkingIds.isEmpty()
                    ) { Icon(Icons.Outlined.Refresh, contentDescription = "全部检查更新") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(onClick = { editing = null; showAdd = true }, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("添加频道或播放列表")
                }
            }
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("后台定时自动检查", style = MaterialTheme.typography.titleSmall)
                                Text("按周期检查启用中的来源；任务下载仍遵循网络与 Wi-Fi 约束。",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = bgEnabled, onCheckedChange = { checked ->
                                ObserveSourceScheduler.setEnabled(context, checked)
                                bgEnabled = checked
                            })
                        }
                        if (bgEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(6, 12, 24).forEach { hours ->
                                    FilterChip(
                                        selected = bgHours == hours,
                                        onClick = {
                                            ObserveSourceScheduler.setIntervalHours(context, hours)
                                            bgHours = hours
                                        },
                                        label = { Text("每 ${hours} 小时") }
                                    )
                                }
                            }
                            val prefs = context.getSharedPreferences("observe_prefs", android.content.Context.MODE_PRIVATE)
                            val lastAt = prefs.getLong("last_bg_run_at", 0L)
                            if (lastAt > 0L) {
                                Text(
                                    "上次后台运行：" + SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(lastAt)) +
                                        " · " + prefs.getString("last_bg_summary", "").orEmpty(),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text("周期任务已登记（系统会在满足条件时调度，首次可能略有延迟）。",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "订阅视频频道、播放列表或其他支持的列表页。首次检查建立基线，之后对比找出新投稿；开启“自动下载”后新内容会直接入队。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            banner?.let { text ->
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer)
                            TextButton(onClick = { banner = null }) { Text("知道了") }
                        }
                    }
                }
            }
            if (sources.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Subscriptions, contentDescription = null,
                            modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("还没有订阅来源", style = MaterialTheme.typography.titleMedium)
                        Text("添加频道或播放列表后，可以手动或批量检查新投稿。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(sources, key = { it.id }) { source ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(source.title.ifBlank { source.url }, style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(source.url, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Switch(checked = source.enabled, onCheckedChange = { checked ->
                                    persist(sources.map { if (it.id == source.id) it.copy(enabled = checked) else it })
                                })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (source.autoDownload) AssistChip(onClick = {}, enabled = false, label = { Text("自动下载") })
                                if (source.audioOnly) AssistChip(onClick = {}, enabled = false, label = { Text("仅音频") })
                            }
                            Text(
                                (source.lastCheckedAt?.let { "上次检查 " + SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(it)) }
                                    ?: "尚未检查") + " · 已知 ${source.knownIds.size} 条" +
                                    (if (source.lastNewCount > 0) " · 上次新增 ${source.lastNewCount}" else ""),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { scope.launch { runCheck(source) } },
                                    enabled = source.id !in checkingIds,
                                    shape = RoundedCornerShape(11.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    if (source.id in checkingIds) {
                                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(if (source.id in checkingIds) "检查中" else "立即检查", style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { editing = source; showAdd = true }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "编辑订阅", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    persist(sources.filterNot { it.id == source.id })
                                }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "删除订阅",
                                        tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        val existing = editing
        var urlText by remember(existing) { mutableStateOf(existing?.url.orEmpty()) }
        var nameText by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
        var enabled by remember(existing) { mutableStateOf(existing?.enabled ?: true) }
        var autoDownload by remember(existing) { mutableStateOf(existing?.autoDownload ?: false) }
        var audioOnly by remember(existing) { mutableStateOf(existing?.audioOnly ?: false) }
        var error by remember(existing) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(if (existing == null) "添加订阅来源" else "编辑订阅来源") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = urlText, onValueChange = { urlText = it; error = null },
                        label = { Text("频道 / 播放列表链接") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nameText, onValueChange = { nameText = it.take(60) },
                        label = { Text("备注名称（可选）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("启用监控", Modifier.weight(1f)); Switch(enabled, { enabled = it })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("发现新内容时自动下载", Modifier.weight(1f)); Switch(autoDownload, { autoDownload = it })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("优先下载音频（部分来源不支持）", Modifier.weight(1f)); Switch(audioOnly, { audioOnly = it })
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleanUrl = urlText.trim()
                    if (!YtDlpProbeOptions.isSafeHttpUrl(cleanUrl)) {
                        error = "请输入有效的 HTTP 或 HTTPS 链接"
                        return@TextButton
                    }
                    if (sources.any { it.id != existing?.id && it.url == cleanUrl }) {
                        error = "该链接已在订阅列表中"
                        return@TextButton
                    }
                    val next = if (existing == null) {
                        sources + ObserveSource(url = cleanUrl, title = nameText.trim(), enabled = enabled,
                            autoDownload = autoDownload, audioOnly = audioOnly)
                    } else {
                        sources.map {
                            if (it.id == existing.id) it.copy(url = cleanUrl, title = nameText.trim(),
                                enabled = enabled, autoDownload = autoDownload, audioOnly = audioOnly,
                                knownIds = if (it.url == cleanUrl) it.knownIds else emptyList()
                            ) else it
                        }
                    }
                    persist(next)
                    showAdd = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("取消") } }
        )
    }

    pendingNew.firstOrNull()?.let { pending ->
        val entries = pending.entries
        AlertDialog(
            onDismissRequest = { pendingNew = pendingNew.drop(1) },
            title = { Text("发现 ${entries.size} 条新内容") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 360.dp)) {
                    entries.take(12).forEach { entry ->
                        Text("· " + entry.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (entries.size > 12) {
                        Text("…以及其余 ${entries.size - 12} 条", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("关闭窗口不会丢失这批内容；选择“暂不下载”会将其标记为已知，仍可从源页手动下载。",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val queue = entries.take(20)
                    onEnqueueUrls(queue.map { it.webpageUrl }.distinct(), pending.source.audioOnly)
                    val mergedKnown = if (entries.size <= 20) {
                        ObserveSourceLogic.mergeKnownIds(pending.source.knownIds, pending.currentIds)
                    } else {
                        (queue.map { it.id } + pending.source.knownIds).distinct().take(500)
                    }
                    persist(sources.map {
                        if (it.id == pending.source.id) it.copy(
                            title = pending.displayTitle,
                            knownIds = mergedKnown,
                            lastCheckedAt = System.currentTimeMillis(),
                            lastNewCount = entries.size
                        ) else it
                    })
                    pendingNew = pendingNew.drop(1)
                    banner = if (entries.size <= 20) "已选择 ${queue.size} 条新内容加入下载队列。"
                    else "已选择 ${queue.size} 条新内容加入下载队列；其余会在下次检查时继续提示。"
                }) { Text("加入下载队列") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val mergedKnown = ObserveSourceLogic.mergeKnownIds(pending.source.knownIds, pending.currentIds)
                    persist(sources.map {
                        if (it.id == pending.source.id) it.copy(
                            title = pending.displayTitle,
                            knownIds = mergedKnown,
                            lastCheckedAt = System.currentTimeMillis(),
                            lastNewCount = entries.size
                        ) else it
                    })
                    pendingNew = pendingNew.drop(1)
                }) { Text("暂不下载") }
            }
        )
    }
}
