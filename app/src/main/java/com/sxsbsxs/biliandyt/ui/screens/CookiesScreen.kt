package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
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
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileSummary
import kotlinx.coroutines.launch

private val COOKIE_SITE_PRESETS = listOf(
    "YouTube" to "https://www.youtube.com/",
    "哔哩哔哩" to "https://www.bilibili.com/",
    "腾讯视频" to "https://v.qq.com/",
    "抖音" to "https://www.douyin.com/",
    "快手" to "https://www.kuaishou.com/",
    "爱奇艺" to "https://www.iqiyi.com/",
    "优酷" to "https://youku.com/"
)

/**
 * Mirrors YTDLnis fragment_cookies.xml + cookie_item.xml + cookie_bottom_sheet.xml:
 * master "use cookies" switch, "+ New Cookie" assist chip, profile cards with switch,
 * tap-to-open detail bottom sheet with cookie preview and copy button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookiesScreen(
    useCookies: Boolean,
    onUseCookiesChange: (Boolean) -> Unit,
    profiles: List<YoutubeCookieProfileSummary>,
    onBack: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onImportFile: () -> Unit,
    onImportClipboard: () -> Unit,
    onWebLogin: () -> Unit,
    onQrLogin: () -> Unit,
    onOpenAccounts: () -> Unit,
    onSaveCustom: suspend (name: String, sourceUrl: String, cookieText: String) -> Unit,
    onLoadCookieText: suspend (String) -> String
) {
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }
    var showNewSheet by remember { mutableStateOf(false) }
    var detailId by remember { mutableStateOf<String?>(null) }
    val detailProfile = detailId?.let { id -> profiles.firstOrNull { it.id == id } }
    LaunchedEffect(profiles, detailId) {
        if (detailId != null && detailProfile == null) detailId = null
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") }
            Text("Cookies", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Cookie 菜单")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("从 cookies.txt 文件导入") }, onClick = { menuExpanded = false; onImportFile() })
                    DropdownMenuItem(text = { Text("从剪贴板导入 YouTube Cookie") }, onClick = { menuExpanded = false; onImportClipboard() })
                    DropdownMenuItem(text = { Text("多平台扫码登录获取 Cookie") }, onClick = { menuExpanded = false; onQrLogin() })
                    DropdownMenuItem(text = { Text("内置浏览器网页登录") }, onClick = { menuExpanded = false; onWebLogin() })
                    DropdownMenuItem(text = { Text("账号与授权管理页") }, onClick = { menuExpanded = false; onOpenAccounts() })
                }
            }
        }

        // use_cookies master switch bar (70dp full-width switch row in fragment_cookies.xml).
        Row(
            Modifier.fillMaxWidth().height(70.dp).clickable { onUseCookiesChange(!useCookies) }
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("使用 Cookies", fontSize = 16.sp)
                Text("下载与解析时附带下方已启用的配置（按域名自动匹配）", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = useCookies, onCheckedChange = onUseCookiesChange)
        }

        AssistChip(
            onClick = { showNewSheet = true },
            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
            label = { Text("新建 Cookie") },
            modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 8.dp),
            shape = RoundedCornerShape(10.dp)
        )

        if (profiles.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("暂无 Cookie 配置", style = MaterialTheme.typography.titleMedium)
                Text("点上方「新建 Cookie」粘贴 cookies.txt，或从右上角菜单通过扫码/网页登录获取。",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(profiles, key = { it.id }) { profile ->
                    // cookie_item.xml: bold 15sp title + 12sp preview + MaterialSwitch on the right.
                    Surface(
                        onClick = { detailId = profile.id },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(profile.name, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${profile.sourceUrl}\n${profile.cookieCount} 条 Cookie 记录",
                                    fontSize = 12.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = profile.enabled, onCheckedChange = { onToggle(profile.id, it) })
                        }
                    }
                }
            }
        }
    }

    if (showNewSheet) {
        ModalBottomSheet(onDismissRequest = { showNewSheet = false }) {
            NewCookieSheetContent(
                onDismiss = { showNewSheet = false },
                onSave = { name, url, text ->
                    onSaveCustom(name, url, text)
                    showNewSheet = false
                }
            )
        }
    }

    detailProfile?.let { profile ->
        var preview by remember(profile.id) { mutableStateOf("正在读取…") }
        LaunchedEffect(profile.id) {
            preview = runCatching { onLoadCookieText(profile.id) }.getOrElse { "读取失败：${it.message}" }
        }
        ModalBottomSheet(onDismissRequest = { detailId = null }) {
            CookieDetailSheetContent(
                name = profile.name,
                sourceUrl = profile.sourceUrl,
                enabled = profile.enabled,
                previewText = preview,
                onToggle = { onToggle(profile.id, !profile.enabled) },
                onDelete = { onDelete(profile.id); detailId = null }
            )
        }
    }
}

@Composable
private fun NewCookieSheetContent(
    onDismiss: () -> Unit,
    onSave: suspend (String, String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var name by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("https://www.youtube.com/") }
    var content by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("新建 Cookie 配置", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("名称（如：抖音主号）") }, singleLine = true)
        OutlinedTextField(value = sourceUrl, onValueChange = { sourceUrl = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("来源网址（决定下载时匹配哪个站点）") }, singleLine = true)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            COOKIE_SITE_PRESETS.forEach { (label, url) ->
                FilterChip(selected = sourceUrl == url, onClick = {
                    sourceUrl = url
                    if (name.isBlank()) name = label
                }, label = { Text(label, fontSize = 12.sp) })
            }
        }
        OutlinedTextField(
            value = content, onValueChange = { content = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp),
            label = { Text("Netscape cookies.txt 内容") },
            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        )
        error?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                content = clipboard.getText()?.text.orEmpty()
            }) { Text("粘贴剪贴板") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(
                enabled = !saving,
                onClick = {
                    scope.launch {
                        saving = true
                        error = null
                        if (content.isBlank()) {
                            error = "请先粘贴 Netscape cookies.txt 内容，或使用右上角菜单通过网页登录获取 Cookie。"
                            saving = false
                            return@launch
                        }
                        try {
                            onSave(
                                name.ifBlank { runCatching { java.net.URI(sourceUrl).host }.getOrNull() ?: "自定义" }.trim(),
                                sourceUrl.trim(),
                                content
                            )
                        } catch (failure: Exception) {
                            error = failure.message ?: "Cookie 保存失败，请检查名称、来源网址和 Netscape 内容。"
                        }
                        saving = false
                    }
                }
            ) { Text(if (saving) "保存中…" else "保存") }
        }
    }
}

@Composable
private fun CookieDetailSheetContent(
    name: String,
    sourceUrl: String,
    enabled: Boolean,
    previewText: String,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var confirmDelete by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(name, fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(sourceUrl, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ) {
            Box {
                Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Text(
                        previewText,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(previewText)) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "复制完整 Cookie", modifier = Modifier.size(18.dp))
                }
            }
        }
        Text("Cookie 已使用 Android Keystore 加密存储，点右上角图标复制完整明文（注意隐私）。",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onToggle) { Text(if (enabled) "停用" else "启用") }
            Spacer(Modifier.weight(1f))
            if (!confirmDelete) {
                TextButton(onClick = { confirmDelete = true }, colors = ButtonDefaults.textButtonColors(MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("删除")
                }
            } else {
                Button(onClick = onDelete, colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error)) { Text("确认删除") }
            }
        }
    }
}
