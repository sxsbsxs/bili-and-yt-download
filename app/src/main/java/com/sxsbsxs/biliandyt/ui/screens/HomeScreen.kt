package com.sxsbsxs.biliandyt.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Videocam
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.engine.bilibili.BiliLinkParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    onAdd: () -> Unit,
    recentTasks: List<DownloadTask>,
    onShowDownloads: () -> Unit,
    quickDownload: Boolean = false,
    onQuickDownloadChange: (Boolean) -> Unit = {},
    recentQueries: List<String> = emptyList(),
    onQuickVideo: (String) -> Unit = {},
    onQuickAudio: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }

    val pasteFromClipboard = {
        val latest = runCatching { clipboard.getText()?.text }.getOrNull().orEmpty()
        if (latest.isBlank()) Toast.makeText(context, "剪贴板没有可粘贴的文本", Toast.LENGTH_SHORT).show()
        else onUrlChange(latest)
    }
    val clipboardText = remember { runCatching { clipboard.getText()?.text }.getOrNull().orEmpty() }
    val checkClipboardPref = remember { context.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE).getBoolean("check_clipboard", true) }
    val clipboardUrl = remember(clipboardText, url, checkClipboardPref) {
        if (!checkClipboardPref) null else clipboardText.takeIf { it.isNotBlank() && it.trim() != url.trim() }?.let { text ->
            runCatching { LinkInputParser.extractUrls(text).firstOrNull() }.getOrNull()
        }
    }
    val importTextLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { r ->
                            r.readText().take(200_000)
                        }
                    }.getOrNull()
                }
                if (!text.isNullOrBlank()) onUrlChange(text)
            }
        }
    }
    val links = remember(url) { runCatching { LinkInputParser.extractUrls(url) }.getOrDefault(emptyList()) }
    val singleLink = links.singleOrNull()
    val recent = remember(recentTasks) { recentTasks.sortedByDescending { it.updatedAt }.take(6) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                // YTDLnis SearchBar: leading magnifier, URL text, trailing vertical ⋮ menu.
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onAdd, enabled = url.isNotBlank()) {
                            Icon(Icons.Outlined.Search, contentDescription = "搜索/解析", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedTextField(
                            value = url,
                            onValueChange = onUrlChange,
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("搜索或输入链接…", fontSize = 15.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent
                            )
                        )
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "更多输入选项", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(text = { Text("粘贴剪贴板") }, onClick = { menuExpanded = false; pasteFromClipboard() })
                                DropdownMenuItem(text = { Text("从 .txt 导入链接") }, onClick = {
                                    menuExpanded = false; importTextLauncher.launch(arrayOf("text/plain", "*/*"))
                                })
                                DropdownMenuItem(
                                    text = { Text(if (quickDownload) "关闭快速下载" else "开启快速下载（跳过确认）") },
                                    onClick = { menuExpanded = false; onQuickDownloadChange(!quickDownload) }
                                )
                                if (url.isNotBlank()) DropdownMenuItem(text = { Text("清空输入") }, onClick = { menuExpanded = false; onUrlChange("") })
                            }
                        }
                    }
                }
            }

            if (recentQueries.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentQueries.take(8)) { query ->
                            SuggestionChip(
                                onClick = { onUrlChange(query) },
                                label = { Text(query, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp) },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }
            }

            if (singleLink != null) {
                val matched = recentTasks.firstOrNull { it.sourceUrl == singleLink || it.normalizedUrl == singleLink }
                val bili = runCatching { BiliLinkParser.isBilibiliUrl(singleLink) }.getOrDefault(false)
                item {
                    YtdlnisHomeCard(
                        url = singleLink,
                        title = matched?.title?.takeIf(String::isNotBlank) ?: singleLink,
                        uploader = matched?.uploader,
                        coverUrl = matched?.coverUrl,
                        isBili = bili,
                        onClick = onAdd,
                        onAudio = { onQuickAudio(singleLink) },
                        onVideo = { onQuickVideo(singleLink) }
                    )
                }
            } else if (links.size > 1) {
                item {
                    Text("已识别 ${links.size} 条链接，点左侧搜索图标批量解析", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                }
            }

            if (recent.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("最近下载", fontSize = 20.sp, fontWeight = FontWeight.Normal, modifier = Modifier.weight(1f))
                        TextButton(onClick = onShowDownloads) { Text("全部", fontSize = 13.sp) }
                    }
                }
                items(recent.take(4), key = { it.id }) { task ->
                    val bili = runCatching { BiliLinkParser.isBilibiliUrl(task.sourceUrl) }.getOrDefault(false)
                    YtdlnisHomeCard(
                        url = task.sourceUrl,
                        title = task.title?.takeIf(String::isNotBlank) ?: task.sourceUrl,
                        uploader = task.uploader,
                        coverUrl = task.coverUrl,
                        isBili = bili,
                        onClick = onShowDownloads,
                        onAudio = { onQuickAudio(task.sourceUrl) },
                        onVideo = { onQuickVideo(task.sourceUrl) }
                    )
                }
            }
        }

        // YTDLnis copied_url_fab: ExtendedFAB bottom-right when clipboard holds a link.
        if (clipboardUrl != null) {
            ExtendedFloatingActionButton(
                onClick = { onQuickVideo(clipboardUrl) },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
                icon = { Icon(Icons.Outlined.ContentPaste, contentDescription = null) },
                text = { Text("复制的链接", maxLines = 1) }
            )
        }
    }
}

/** 16:9 result_card.xml look: cover image, top-left title/author, bottom-right music & video square buttons. */
@Composable
private fun YtdlnisHomeCard(
    url: String,
    title: String,
    uploader: String?,
    coverUrl: String?,
    isBili: Boolean,
    onClick: () -> Unit,
    onAudio: () -> Unit,
    onVideo: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF141518)
    ) {
        Box(Modifier.fillMaxSize()) {
            if (!coverUrl.isNullOrBlank()) {
                AsyncImage(model = coverUrl, contentDescription = title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Download, contentDescription = null, tint = Color.White.copy(alpha = 0.25f), modifier = Modifier.size(48.dp))
                }
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.62f), Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.72f))
                    )
                )
            )
            Column(Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 10.dp, end = 12.dp)) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!uploader.isNullOrBlank()) {
                    Text(uploader, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Text(
                runCatching { java.net.URI(url).host ?: url }.getOrDefault(url),
                color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 12.dp)
            )
            Row(
                Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isBili) {
                    Surface(
                        onClick = onAudio,
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = Color(0xFF55575F)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.MusicNote, contentDescription = "音频下载", tint = Color.White, modifier = Modifier.size(25.dp))
                        }
                    }
                }
                Surface(
                    onClick = onVideo,
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = Color(0xFF55575F)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Videocam, contentDescription = "视频下载", tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                }
            }
        }
    }
}
