package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sxsbsxs.biliandyt.data.settings.YoutubeCommandTemplate
import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
import java.util.UUID

private val TemplatePresets = listOf(
    Triple("稳定弱网", "--retries 30 --fragment-retries 30 --socket-timeout 60", "提高分片与整体重试次数，放宽超时"),
    Triple("画质优先排序", "--format-sort res,fps", "在相近码率下优先更高分辨率与帧率"),
    Triple("省流量小体积", "--format-sort size,br", "优先文件体积与码率较小的轨道"),
    Triple("完整元数据", "--embed-metadata --embed-thumbnail --embed-subs --embed-chapters", "内嵌标题信息、封面、字幕与章节")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandTemplatesScreen(
    settings: YoutubeDownloadSettings,
    onSettingsChange: (YoutubeDownloadSettings) -> Unit,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showEditor by remember { mutableStateOf<YoutubeCommandTemplate?>(null) }
    var creatingNew by remember { mutableStateOf(false) }
    var showPresets by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("命令模板") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") }
                },
                actions = {
                    if (settings.selectedCommandTemplateId.isNotEmpty()) {
                        TextButton(onClick = {
                            onSettingsChange(settings.copy(selectedCommandTemplateId = ""))
                        }) { Text("停用") }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { creatingNew = true; showEditor = null },
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("新建模板")
                    }
                    OutlinedButton(onClick = { showPresets = true }, shape = RoundedCornerShape(13.dp)) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("快捷预设")
                    }
                }
            }
            item {
                Text(
                    "模板参数会附加到 yt-dlp 下载请求。点按列表项即可启用或停用；当前最多保存 12 个模板。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            notice?.let { text ->
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                        Text(text, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (settings.commandTemplates.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("还没有命令模板", style = MaterialTheme.typography.titleMedium)
                        Text("可点击上方“快捷预设”一键添加常用参数组合。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(settings.commandTemplates, key = { it.id }) { template ->
                    val selected = settings.selectedCommandTemplateId == template.id
                    Column(
                        Modifier.fillMaxWidth().clickable {
                            onSettingsChange(settings.copy(
                                selectedCommandTemplateId = if (selected) "" else template.id
                            ))
                        }.padding(vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                template.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text("使用中", Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            IconButton(onClick = { showEditor = template; creatingNew = false }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Outlined.Edit, contentDescription = "编辑模板", modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = {
                                val remaining = settings.commandTemplates.filterNot { it.id == template.id }
                                runCatching { YoutubeSettingsValidation.normalizeCommandTemplates(remaining) }
                                    .onSuccess {
                                        onSettingsChange(settings.copy(
                                            commandTemplates = remaining,
                                            selectedCommandTemplateId = if (selected) "" else settings.selectedCommandTemplateId
                                        ))
                                    }
                                    .onFailure { notice = it.message }
                            }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Outlined.Delete, contentDescription = "删除模板",
                                    tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "- " + template.arguments,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace, fontSize = 13.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (creatingNew || showEditor != null) {
        val existing = showEditor
        var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
        var args by remember(existing) { mutableStateOf(existing?.arguments.orEmpty()) }
        var dialogError by remember(existing) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { creatingNew = false; showEditor = null },
            title = { Text(if (existing == null) "新建命令模板" else "编辑命令模板") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it; dialogError = null },
                        label = { Text("名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = args, onValueChange = { args = it; dialogError = null },
                        label = { Text("yt-dlp 参数") },
                        placeholder = { Text("--format-sort res,fps") },
                        minLines = 2, maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                    )
                    Text("支持 --retries、--format-sort、--embed-* 等白名单参数，不支持 -o/--exec 等危险参数。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    dialogError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val candidate = existing ?: YoutubeCommandTemplate(
                        id = "tpl_" + UUID.randomUUID().toString().replace("-", "").take(20),
                        name = name,
                        arguments = args
                    )
                    val updated = if (existing == null) settings.commandTemplates + candidate else
                        settings.commandTemplates.map { if (it.id == existing.id) candidate.copy(id = existing.id, name = name, arguments = args) else it }
                    runCatching { YoutubeSettingsValidation.normalizeCommandTemplates(updated) }
                        .onSuccess { normalized ->
                            val selectedId = if (existing == null) candidate.id else settings.selectedCommandTemplateId
                            val finalList = if (existing == null) {
                                // normalizeCommandTemplates keeps order; fetch normalized arguments for the new item.
                                settings.commandTemplates + candidate.copy(
                                    name = normalized.first { it.id == candidate.id }.name,
                                    arguments = normalized.first { it.id == candidate.id }.arguments
                                )
                            } else settings.commandTemplates.map {
                                if (it.id == existing.id) normalized.first { n -> n.id == existing.id } else it
                            }
                            onSettingsChange(settings.copy(commandTemplates = finalList, selectedCommandTemplateId = selectedId))
                            creatingNew = false
                            showEditor = null
                        }
                        .onFailure { dialogError = it.message ?: "模板参数无效" }
                }) { Text("保存") }
            },
            dismissButton = {
                Row {
                    if (existing != null) {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(existing.arguments))
                            dialogError = null
                        }) { Icon(Icons.Outlined.ContentCopy, contentDescription = "复制参数") }
                    }
                    TextButton(onClick = { creatingNew = false; showEditor = null }) { Text("取消") }
                }
            }
        )
    }

    if (showPresets) {
        AlertDialog(
            onDismissRequest = { showPresets = false },
            title = { Text("快捷预设") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TemplatePresets.forEach { (title, arguments, desc) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth().clickable {
                                val existingNames = settings.commandTemplates.map { it.name.lowercase() }.toSet()
                                val finalName = if (title.lowercase() in existingNames) title.take(26) + " · 自定义" else title
                                val template = YoutubeCommandTemplate(
                                    id = "tpl_" + UUID.randomUUID().toString().replace("-", "").take(20),
                                    name = finalName,
                                    arguments = arguments
                                )
                                runCatching {
                                    YoutubeSettingsValidation.normalizeCommandTemplates(settings.commandTemplates + template)
                                }.onSuccess { normalized ->
                                    val added = normalized.last()
                                    onSettingsChange(settings.copy(
                                        commandTemplates = settings.commandTemplates + added,
                                        selectedCommandTemplateId = added.id
                                    ))
                                    showPresets = false
                                    notice = null
                                }.onFailure { notice = it.message; showPresets = false }
                            }
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(title, style = MaterialTheme.typography.titleSmall)
                                Text(arguments, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPresets = false }) { Text("关闭") } }
        )
    }
}
