package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chaquo.python.Python
import com.sxsbsxs.biliandyt.BiliAndYtApplication
import com.sxsbsxs.biliandyt.engine.ytdlp.TerminalCommandParser
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpJavaScriptRuntime
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpPluginInstaller
import com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpDirect
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import dev.ffmpegkit_maintained.ytdlp.YtDlpResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Future

private val TerminalPresets = listOf(
    "查看格式 -F" to "-F",
    "仅解析不下载 --skip-download" to "--skip-download",
    "列出字幕 --list-subs" to "--list-subs",
    "测试格式可用性 -f best" to "-f best"
)

@Composable
fun TerminalScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("就绪") }
    val lines = remember { mutableStateListOf<String>() }
    val history = remember { mutableStateListOf<String>() }
    var runningFuture by remember { mutableStateOf<Future<YtDlpResponse>?>(null) }
    val listState = rememberLazyListState()

    fun appendLine(text: String) {
        val cleaned = text.trimEnd()
        if (cleaned.isEmpty()) return
        scope.launch(Dispatchers.Main.immediate) {
            cleaned.lineSequence().forEach { single ->
                if (lines.size >= 600) lines.removeAt(0)
                lines.add(single.take(500))
            }
        }
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }

    DisposableEffect(Unit) {
        onDispose { runningFuture?.cancel(true) }
    }

    fun runCommand() {
        if (isRunning) return
        val raw = input.trim()
        isRunning = true
        statusText = "正在执行…"
        lines.clear()
        scope.launch(Dispatchers.IO) {
            try {
                val parsed = TerminalCommandParser.parse(raw)
                if (history.isEmpty() || history.first() != raw) {
                    history.add(0, raw)
                    while (history.size > 10) history.removeAt(history.lastIndex)
                }
                appendLine("$ yt-dlp ${if (raw.contains(" ")) raw.substringAfter(" ") else ""} ${parsed.url.orEmpty()}".trim())
                if (!Python.isStarted()) {
                    val detail = BiliAndYtApplication.ytDlpInitializationError
                    throw IllegalStateException(detail?.let { "yt-dlp 初始化失败：$it" } ?: "yt-dlp Python 运行时未启动")
                }
                if (parsed.versionOnly) {
                    val version = runCatching {
                        Python.getInstance().getModule("yt_dlp").get("__version__").toString()
                    }.getOrDefault("未知")
                    appendLine("yt-dlp version: $version")
                    statusText = "完成（退出码 0）"
                    return@launch
                }
                val directory = File(
                    context.getExternalFilesDir(null) ?: context.filesDir,
                    "downloads"
                ).apply { if (!isDirectory) mkdirs() }
                val ffmpegExecutable = com.sxsbsxs.biliandyt.engine.ytdlp.YtDlpFfmpegRuntime.install(context)
                val request = YtDlpRequest(parsed.url)
                    .addOption("--newline")
                    .addOption("--no-color")
                    .addOption("--no-playlist")
                    .addOption("--ffmpeg-location", ffmpegExecutable.absolutePath)
                    .setOutputTemplate(File(directory, "terminal-%(title).180B.%(ext)s").absolutePath)
                YtDlpPluginInstaller.install(context).forEach { request.addOption("--plugin-dirs", it.absolutePath) }
                runCatching {
                    request.addOption("--js-runtimes", YtDlpJavaScriptRuntime.commandArgument(YtDlpJavaScriptRuntime.quickJsPath(context)))
                }
                parsed.options.forEach { request.addOption(it) }

                val future = YtDlpDirect.executeAsync(request, DownloadProgressCallback { _, _, line ->
                    if (!line.isNullOrBlank()) appendLine(line)
                })
                runningFuture = future
                val response = future.get()
                val out = response.output.orEmpty().trim()
                val err = response.errorOutput.orEmpty().trim()
                if (out.isNotBlank()) appendLine(out)
                if (err.isNotBlank()) appendLine(err)
                statusText = if (response.isSuccess) "完成（退出码 ${response.exitCode}）" else "失败（退出码 ${response.exitCode}）"
            } catch (cancelled: java.util.concurrent.CancellationException) {
                appendLine("任务已取消。")
                statusText = "已停止"
            } catch (failure: Throwable) {
                appendLine("错误：" + (failure.message ?: failure.javaClass.simpleName))
                statusText = "执行失败"
            } finally {
                runningFuture = null
                withContext(Dispatchers.Main) { isRunning = false }
            }
        }
    }

    var showInputDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") }
            Text("终端", style = MaterialTheme.typography.headlineMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        Text(statusText + " · 输入链接与参数后在内置 yt-dlp 引擎执行", fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp))

        // Full-bleed console first (06.png Terminal layout).
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f)
                .background(Color(0xFF120C0F), MaterialTheme.shapes.large)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items(lines) { line ->
                    Text(line, color = Color(0xFFF7E9ED), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
            }
        }

        // Bottom action bar: small square icon buttons on left, prominent blue Run button on right.
        Row(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(onClick = { if (!isRunning) showInputDialog = true }, shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(50.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Code, contentDescription = "编辑命令", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(onClick = { clipboard.setText(AnnotatedString(lines.joinToString("\n"))) }, shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(50.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "复制输出", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(onClick = { if (!isRunning) lines.clear() }, shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(50.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Delete, contentDescription = "清空输出", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.weight(1f))
            if (isRunning) {
                Button(
                    onClick = { runningFuture?.cancel(true); statusText = "正在停止…" },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.height(56.dp)
                ) { Text("停止") }
            } else {
                Button(
                    onClick = { showInputDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.height(56.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp)
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("执行命令", fontSize = 16.sp)
                }
            }
        }
    }

    if (showInputDialog) {
        var draft by remember { mutableStateOf(input) }
        AlertDialog(
            onDismissRequest = { showInputDialog = false },
            title = { Text("运行 yt-dlp 命令") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        placeholder = { Text("https://… -F 或 --version", fontSize = 13.sp) },
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TerminalPresets.forEach { (label, flag) ->
                            AssistChip(onClick = { draft = if (draft.isBlank()) flag else "${draft.trim()} $flag" },
                                label = { Text(label, fontSize = 11.sp) })
                        }
                    }
                    if (history.isNotEmpty()) {
                        Text("最近执行：", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        history.take(3).forEach { h ->
                            Text(h, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { draft = h })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    input = draft
                    showInputDialog = false
                    runCommand()
                }) { Text("运行") }
            },
            dismissButton = { TextButton(onClick = { showInputDialog = false }) { Text("取消") } }
        )
    }
}
