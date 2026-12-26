package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.ui.components.*

private enum class DownloadSection(val label: String) {
    ACTIVE("进行中"), QUEUED("队列"), COMPLETED("已完成"), FAILED("失败"), CANCELLED("已取消")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onOpen: (DownloadTask) -> Unit,
    onShare: (DownloadTask) -> Unit,
    onDeleteFile: (String) -> Unit,
    onRemoveRecord: (String) -> Unit,
    onGoHome: () -> Unit,
    onOpenUpdateSettings: () -> Unit,
    onSchedule: (String, Long) -> Unit = { _, _ -> },
    onStartNow: (String) -> Unit = {},
    onOpenLog: (DownloadTask) -> Unit = {},
    onOpenExternal: (DownloadTask) -> Unit = {},
    onOpenQueue: (() -> Unit)? = null
) {
    var section by remember { mutableStateOf(DownloadSection.ACTIVE) }
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    var sortBy by remember { mutableStateOf("time") }
    var sortMenu by remember { mutableStateOf(false) }
    var selectedTaskId by remember { mutableStateOf<String?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var bulkDeleteConfirm by remember { mutableStateOf(false) }
    var scheduleTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var scheduleDate by remember { mutableStateOf("") }
    var scheduleTime by remember { mutableStateOf("") }
    var scheduleError by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val activeStatuses = setOf(
        DownloadStatus.FETCHING_INFO, DownloadStatus.DOWNLOADING,
        DownloadStatus.MERGING, DownloadStatus.PAUSED
    )
    val queuedStatuses = setOf(DownloadStatus.PENDING, DownloadStatus.READY, DownloadStatus.QUEUED)
    val active = tasks.filter { it.status in activeStatuses }.sortedByDescending { it.updatedAt }
    val queued = tasks.filter { it.status in queuedStatuses }.sortedByDescending { it.updatedAt }
    val completed = tasks.filter { it.status == DownloadStatus.COMPLETED }.sortedByDescending { it.updatedAt }
    val failed = tasks.filter { it.status == DownloadStatus.FAILED }.sortedByDescending { it.updatedAt }
    val cancelled = tasks.filter { it.status == DownloadStatus.CANCELLED }.sortedByDescending { it.updatedAt }
    val current = when (section) {
        DownloadSection.ACTIVE -> active
        DownloadSection.QUEUED -> queued
        DownloadSection.COMPLETED -> completed
        DownloadSection.FAILED -> failed
        DownloadSection.CANCELLED -> cancelled
    }.let { list ->
        list.filter { task ->
            when (typeFilter) {
                "audio" -> task.format?.startsWith("audio:") == true
                "video" -> task.format?.startsWith("audio:") != true
                else -> true
            }
        }
    }.let { list ->
        when (sortBy) {
            "title" -> list.sortedBy { (it.title ?: it.sourceUrl).lowercase() }
            "size" -> list.sortedByDescending { it.totalBytes ?: 0L }
            else -> list.sortedByDescending { it.updatedAt }
        }
    }
    val visible = current.filter { task ->
        query.isBlank() || listOfNotNull(task.title, task.uploader, task.sourceUrl, task.errorMessage)
            .any { it.contains(query.trim(), ignoreCase = true) }
    }
    val canPause = active.any { it.status == DownloadStatus.DOWNLOADING } ||
        queued.any { it.status == DownloadStatus.QUEUED }
    val canResume = active.any { it.status == DownloadStatus.PAUSED }
    val selectedTasks = remember(tasks, selectedIds) { tasks.filter { it.id in selectedIds } }
    val canBulkPause = selectedTasks.any { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }
    val canBulkResume = selectedTasks.any { it.status == DownloadStatus.PAUSED }
    val canBulkRetry = selectedTasks.any { it.status in setOf(DownloadStatus.FAILED, DownloadStatus.CANCELLED) }
    val canBulkCancel = selectedTasks.any {
        it.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED, DownloadStatus.FAILED)
    }

    fun exitSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    fun toggleSelection(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun openScheduleDialog(task: DownloadTask) {
        val base = Calendar.getInstance().apply {
            add(Calendar.MINUTE, 10)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        scheduleDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(base.time)
        scheduleTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(base.time)
        scheduleError = null
        scheduleTarget = task
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp, end = 18.dp, top = 12.dp,
                bottom = if (selectionMode) 104.dp else 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (selectionMode) "已选 ${selectedIds.size} 项" else "下载",
                                style = MaterialTheme.typography.headlineLarge
                            )
                            Text(
                                "${active.size + queued.size} 个进行中 · ${completed.size} 个已完成",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selectionMode) {
                            TextButton(onClick = { selectedIds = visible.map { it.id }.toSet() }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("全选") }
                            TextButton(onClick = { exitSelection() }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("取消") }
                        } else {
                            if (onOpenQueue != null) DockAction("队列", onOpenQueue)
                            if (visible.isNotEmpty()) Spacer(Modifier.width(4.dp))
                            if (visible.isNotEmpty()) DockAction("选择") { selectionMode = true }
                        }
                    }
                    if (!selectionMode && (section == DownloadSection.ACTIVE || section == DownloadSection.QUEUED)) {
                        if (canPause) {
                            InkQuietButton(text = "全部暂停", onClick = onPauseAll, icon = Icons.Outlined.Pause, modifier = Modifier.fillMaxWidth())
                        } else if (canResume) {
                            InkQuietButton(text = "全部继续", onClick = onResumeAll, icon = Icons.Outlined.PlayArrow, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, placeholder = { Text("搜索任务") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (query.isNotBlank()) IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "清除搜索")
                        }
                    },
                    shape = RoundedCornerShape(22.dp),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                    items(DownloadSection.entries.toList()) { tab ->
                        val count = when (tab) {
                            DownloadSection.ACTIVE -> active.size
                            DownloadSection.QUEUED -> queued.size
                            DownloadSection.COMPLETED -> completed.size
                            DownloadSection.FAILED -> failed.size
                            DownloadSection.CANCELLED -> cancelled.size
                        }
                        LibraryTabPill(
                            label = tab.label,
                            count = count,
                            selected = section == tab,
                            onClick = { section = tab }
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        Surface(
                            onClick = { sortMenu = true },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Sort, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(when (sortBy) { "title" -> "按标题"; "size" -> "按大小"; else -> "最近更新" },
                                    style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            DropdownMenuItem(text = { Text("最近更新") }, onClick = { sortBy = "time"; sortMenu = false })
                            DropdownMenuItem(text = { Text("标题") }, onClick = { sortBy = "title"; sortMenu = false })
                            DropdownMenuItem(text = { Text("文件大小") }, onClick = { sortBy = "size"; sortMenu = false })
                        }
                    }
                    FilterChip(selected = typeFilter == "audio",
                        onClick = { typeFilter = if (typeFilter == "audio") "all" else "audio" },
                        label = { Text("音频") }, shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ), border = null)
                    FilterChip(selected = typeFilter == "video",
                        onClick = { typeFilter = if (typeFilter == "video") "all" else "video" },
                        label = { Text("视频") }, shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ), border = null)
                }
            }
            if (visible.isEmpty()) {
                item {
                    Box(Modifier.fillParentMaxHeight(0.58f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        when {
                            query.isNotBlank() -> EmptyState("没有匹配的任务", "换个关键词试试。")
                            section == DownloadSection.ACTIVE -> EmptyState("暂无进行中的任务", null, "新建下载", onGoHome)
                            section == DownloadSection.QUEUED -> EmptyState("队列为空", null, "新建下载", onGoHome)
                            section == DownloadSection.COMPLETED -> EmptyState("暂无已完成任务", null)
                            section == DownloadSection.FAILED -> EmptyState("没有失败任务", null)
                            else -> EmptyState("没有已取消任务", null)
                        }
                    }
                }
            } else {
                items(visible, key = { it.id }) { task ->
                    var deleteChoice by remember(task.id) { mutableStateOf(false) }
                    val toggleTaskSelection: () -> Unit = {
                        if (!selectionMode) {
                            selectionMode = true
                            selectedIds = setOf(task.id)
                        } else {
                            toggleSelection(task.id)
                        }
                    }
                    if (task.status == DownloadStatus.COMPLETED) {
                        CompletedBannerCard(
                            task = task,
                            selected = task.id in selectedIds,
                            selectionMode = selectionMode,
                            onClick = { if (selectionMode) toggleSelection(task.id) else selectedTaskId = task.id },
                            onLongClick = toggleTaskSelection,
                            onPlay = { onOpen(task) },
                            onDetails = { selectedTaskId = task.id },
                            onShare = { onShare(task) },
                            onExternal = { onOpenExternal(task) },
                            onManage = { deleteChoice = true },
                            onLog = { onOpenLog(task) }
                        )
                    } else {
                        val footer: (@Composable ColumnScope.() -> Unit)? = if (
                            task.status == DownloadStatus.FAILED && task.errorCode == "YOUTUBE_PLAYER_URL"
                        ) ({
                            OutlinedButton(onClick = onOpenUpdateSettings, modifier = Modifier.fillMaxWidth()) {
                                Text("检查解析组件更新")
                            }
                        }) else null
                        DownloadQueueItem(
                            task = task,
                            onPause = if (task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)) ({ onPause(task.id) }) else null,
                            onResume = if (task.status == DownloadStatus.PAUSED) ({ onResume(task.id) }) else null,
                            onRetry = if (task.status in setOf(DownloadStatus.FAILED, DownloadStatus.CANCELLED)) ({ onRetry(task.id) }) else null,
                            onCancel = if (task.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED, DownloadStatus.FAILED)) ({ onCancel(task.id) }) else null,
                            onDelete = { onDelete(task.id) },
                            onDetails = { selectedTaskId = task.id },
                            onViewLog = { onOpenLog(task) },
                            footer = footer,
                            selected = task.id in selectedIds,
                            selectionMode = selectionMode,
                            onClick = if (selectionMode) ({ toggleSelection(task.id) }) else null,
                            onLongClick = toggleTaskSelection
                        )
                    }
                    if (deleteChoice) AlertDialog(
                        onDismissRequest = { deleteChoice = false },
                        title = { Text("管理已完成的文件") },
                        text = { Text("可以只移除任务记录，也可以同时删除设备中的媒体文件。") },
                        confirmButton = {
                            TextButton(onClick = { deleteChoice = false; onDeleteFile(task.id) }) {
                                Text("删除文件", color = MaterialTheme.colorScheme.error)
                            }
                        },
                        dismissButton = {
                            Row {
                                TextButton(onClick = { deleteChoice = false; onRemoveRecord(task.id) }) { Text("仅移除记录") }
                                TextButton(onClick = { deleteChoice = false }) { Text("取消") }
                            }
                        }
                    )
                }
            }
        }

        if (selectionMode) {
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 8.dp
            ) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canBulkPause) TextButton(onClick = {
                        selectedTasks.filter { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }
                            .forEach { onPause(it.id) }
                    }) { Text("暂停") }
                    if (canBulkResume) TextButton(onClick = {
                        selectedTasks.filter { it.status == DownloadStatus.PAUSED }.forEach { onResume(it.id) }
                    }) { Text("继续") }
                    if (canBulkRetry) TextButton(onClick = {
                        selectedTasks.filter { it.status in setOf(DownloadStatus.FAILED, DownloadStatus.CANCELLED) }
                            .forEach { onRetry(it.id) }
                        exitSelection()
                    }) { Text("重试") }
                    if (canBulkCancel) TextButton(onClick = {
                        selectedTasks.filter {
                            it.status !in setOf(DownloadStatus.CANCELLED, DownloadStatus.COMPLETED, DownloadStatus.FAILED)
                        }.forEach { onCancel(it.id) }
                        exitSelection()
                    }) { Text("取消任务") }
                    TextButton(onClick = { bulkDeleteConfirm = true }) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { exitSelection() }) { Text("完成") }
                }
            }
        }
    }

    if (bulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { bulkDeleteConfirm = false },
            title = { Text("删除 ${selectedIds.size} 个任务？") },
            text = { Text("将移除所选任务的下载记录；已完成的媒体文件仍保留在设备中。") },
            confirmButton = {
                TextButton(onClick = {
                    bulkDeleteConfirm = false
                    selectedTasks.forEach { onDelete(it.id) }
                    exitSelection()
                }) { Text("删除记录", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { bulkDeleteConfirm = false }) { Text("取消") }
            }
        )
    }

    scheduleTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { scheduleTarget = null },
            title = { Text("定时开始") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        target.title?.takeIf(String::isNotBlank) ?: target.sourceUrl,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2
                    )
                    FlowRowCompat {
                        listOf(
                            "+10 分钟" to 10,
                            "+30 分钟" to 30,
                            "+1 小时" to 60
                        ).forEach { (label, minutes) ->
                            SuggestionChip(
                                onClick = {
                                    val time = Calendar.getInstance().apply {
                                        add(Calendar.MINUTE, minutes)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }.time
                                    scheduleDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(time)
                                    scheduleTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(time)
                                    scheduleError = null
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = scheduleDate,
                            onValueChange = { scheduleDate = it.take(10); scheduleError = null },
                            modifier = Modifier.weight(1f),
                            label = { Text("日期") },
                            placeholder = { Text("yyyy-MM-dd") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = scheduleTime,
                            onValueChange = { scheduleTime = it.take(5); scheduleError = null },
                            modifier = Modifier.weight(1f),
                            label = { Text("时间") },
                            placeholder = { Text("HH:mm") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Text(
                        "到点后任务会自动开始；需要网络约束满足（如仅 Wi-Fi）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    scheduleError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = runCatching {
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).apply {
                            isLenient = false
                        }.parse("${scheduleDate.trim()} ${scheduleTime.trim()}")
                    }.getOrNull()
                    when {
                        parsed == null -> scheduleError = "日期或时间格式无效，请使用 yyyy-MM-dd 和 HH:mm。"
                        parsed.time <= System.currentTimeMillis() -> scheduleError = "定时时间必须晚于当前时间。"
                        else -> {
                            onSchedule(target.id, parsed.time)
                            scheduleTarget = null
                        }
                    }
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { scheduleTarget = null }) { Text("取消") }
            }
        )
    }

    tasks.firstOrNull { it.id == selectedTaskId }?.let { task ->
        ModalBottomSheet(onDismissRequest = { selectedTaskId = null }) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 660.dp).verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("任务详情", style = MaterialTheme.typography.titleLarge)
                Text(task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl, style = MaterialTheme.typography.titleMedium)
                TaskDetailLine("任务状态", detailStatusLabel(task.status))
                task.scheduledAt?.takeIf { task.status == DownloadStatus.QUEUED }?.let {
                    TaskDetailLine("定时开始", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(it)))
                }
                TaskDetailLine("来源链接", task.sourceUrl)
                if (task.normalizedUrl != task.sourceUrl) TaskDetailLine("规范化链接", task.normalizedUrl)
                task.uploader?.takeIf(String::isNotBlank)?.let { TaskDetailLine("发布者", it) }
                task.fileName?.takeIf(String::isNotBlank)?.let { TaskDetailLine("文件名", it) }
                task.outputPath?.takeIf(String::isNotBlank)?.let { TaskDetailLine("保存位置", it) }
                task.quality?.let { TaskDetailLine("画质", it) }
                task.format?.let { TaskDetailLine("格式", it) }
                task.codec?.let { TaskDetailLine("编码", it) }
                TaskDetailLine("已接收", detailBytes(task.downloadedBytes))
                task.totalBytes?.let { TaskDetailLine("总大小", detailBytes(it)) }
                TaskDetailLine("进度", task.progress.toInt().toString() + "%")
                TaskDetailLine("创建时间", detailTime(task.createdAt))
                TaskDetailLine("最近更新", detailTime(task.updatedAt))
                task.errorMessage?.takeIf(String::isNotBlank)?.let {
                    Text("错误信息", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    SelectionContainer { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.PAUSED)) {
                        if (task.status == DownloadStatus.QUEUED && task.scheduledAt != null) {
                            OutlinedButton(onClick = { onStartNow(task.id); selectedTaskId = null }) { Text("立即开始") }
                        }
                        Button(onClick = { openScheduleDialog(task) }) {
                            Text(if (task.scheduledAt == null) "定时开始" else "修改定时")
                        }
                    }
                    if (task.status == DownloadStatus.COMPLETED && !task.outputPath.isNullOrBlank()) {
                        OutlinedButton(onClick = { onOpenExternal(task) }) { Text("外部播放") }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenLog(task); selectedTaskId = null },
                        modifier = Modifier.weight(1f)
                    ) { Text("查看下载日志") }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(task.sourceUrl))
                            android.widget.Toast.makeText(context, "链接已复制", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("复制链接") }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun DockAction(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LibraryTabPill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "library-tab-bg"
    )
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        modifier = Modifier.height(42.dp),
        shape = RoundedCornerShape(999.dp),
        color = container,
        contentColor = content
    ) {
        Row(
            Modifier.padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = content.copy(alpha = 0.78f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompletedBannerCard(
    task: DownloadTask,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
    onShare: () -> Unit,
    onExternal: () -> Unit,
    onManage: () -> Unit,
    onLog: () -> Unit
) {
    var menu by remember(task.id) { mutableStateOf(false) }
    val canOpen = !task.outputPath.isNullOrBlank()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Box(
            Modifier.fillMaxWidth().height(136.dp)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        ) {
            if (!task.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = task.coverUrl, contentDescription = task.title,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.78f))
                    )
                )
            )
            Text(
                task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 12.dp, end = 46.dp),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "更多操作", tint = Color.White)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("任务详情") }, onClick = { menu = false; onDetails() })
                    DropdownMenuItem(text = { Text("下载日志") }, onClick = { menu = false; onLog() })
                    if (canOpen) {
                        DropdownMenuItem(text = { Text("外部播放") }, onClick = { menu = false; onExternal() })
                        DropdownMenuItem(text = { Text("分享文件") }, onClick = { menu = false; onShare() })
                    }
                    DropdownMenuItem(text = { Text("文件管理") }, onClick = { menu = false; onManage() })
                }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(
                    listOfNotNull(task.uploader?.takeIf(String::isNotBlank), task.quality).joinToString("  ·  ")
                        .ifBlank { task.format.orEmpty() },
                    style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    detailTime(task.completedAt ?: task.updatedAt),
                    style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f)
                )
            }
            if (canOpen) {
                Surface(
                    onClick = onPlay,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "播放",
                            tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            if (selectionMode) {
                Checkbox(
                    checked = selected, onCheckedChange = null,
                    modifier = Modifier.align(Alignment.Center).size(30.dp)
                )
            }
        }
    }
}

@Composable
private fun TaskDetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(value, style = MaterialTheme.typography.bodyMedium) }
    }
}

private fun detailTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

private fun detailStatusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.PENDING -> "等待处理"
    DownloadStatus.FETCHING_INFO -> "正在解析"
    DownloadStatus.READY -> "已就绪"
    DownloadStatus.QUEUED -> "队列中"
    DownloadStatus.DOWNLOADING -> "下载中"
    DownloadStatus.PAUSED -> "已暂停"
    DownloadStatus.MERGING -> "正在封装"
    DownloadStatus.COMPLETED -> "已完成"
    DownloadStatus.FAILED -> "下载失败"
    DownloadStatus.CANCELLED -> "已取消"
}

private fun detailBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
