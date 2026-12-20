package com.sxsbsxs.biliandyt.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.sxsbsxs.biliandyt.security.BiliQrChallenge
import com.sxsbsxs.biliandyt.security.BiliQrLoginService
import com.sxsbsxs.biliandyt.security.BiliQrState
import com.sxsbsxs.biliandyt.security.YoutubeWebViewCookieExporter
import com.sxsbsxs.biliandyt.ui.components.PrimaryButton
import com.sxsbsxs.biliandyt.ui.components.SecondaryButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun BiliQrLoginScreen(
    onBack: () -> Unit,
    onLogin: (String) -> Unit,
    service: BiliQrLoginService
) {
    var reload by remember { mutableIntStateOf(0) }
    var challenge by remember { mutableStateOf<BiliQrChallenge?>(null) }
    var status by remember { mutableStateOf("正在申请二维码…") }
    var expired by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableIntStateOf(180) }
    var automaticRefreshCount by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(reload) {
        challenge = null
        qrBitmap = null
        expired = false
        remainingSeconds = 180
        error = null
        status = "正在申请二维码…"
        try {
            val next = withContext(Dispatchers.IO) { service.generate() }
            challenge = next
            status = "请使用哔哩哔哩手机客户端扫描二维码。"
            repeat(90) { attempt ->
                delay(2_000)
                remainingSeconds = (180 - (attempt + 1) * 2).coerceAtLeast(0)
                val result = try {
                    withContext(Dispatchers.IO) { service.poll(next) }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    // A transient network failure is not proof that the QR token
                    // expired. Keep the same challenge alive and retry on the next
                    // polling interval instead of forcing the user to start over.
                    status = "网络暂时异常，正在继续检查登录状态…"
                    return@repeat
                }
                status = result.message
                when (result.state) {
                    BiliQrState.WAITING -> Unit
                    BiliQrState.SCANNED -> status = "已扫码，请在手机上确认登录。"
                    BiliQrState.EXPIRED -> {
                        if (automaticRefreshCount < 1) {
                            automaticRefreshCount++
                            reload++
                        } else {
                            expired = true
                            status = "二维码已过期，请重新生成。"
                        }
                        return@LaunchedEffect
                    }
                    BiliQrState.SUCCESS -> {
                        onLogin(requireNotNull(result.cookie))
                        return@LaunchedEffect
                    }
                }
            }
            // The polling endpoint can return WAITING until its local retry
            // budget is exhausted without ever emitting EXPIRED. Treat that
            // terminal timeout exactly like an expired QR code and refresh once.
            if (automaticRefreshCount < 1) {
                automaticRefreshCount++
                status = "二维码等待超时，正在自动刷新…"
                reload++
            } else {
                expired = true
                status = "二维码等待超时，请手动重新生成。"
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = failure.message ?: "B站二维码登录失败"
            expired = true
        }
    }

    LaunchedEffect(challenge) {
        qrBitmap = null
        val value = challenge?.url ?: return@LaunchedEffect
        qrBitmap = withContext(Dispatchers.Default) {
            runCatching {
                val size = 420
                val matrix = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, size, size)
                val pixels = IntArray(size * size)
                for (y in 0 until size) {
                    val row = y * size
                    for (x in 0 until size) {
                        pixels[row + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
                    }
                }
                Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
            }.getOrNull()
        }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") }
            Text("Bilibili 扫码登录", style = MaterialTheme.typography.titleLarge)
        }
        Surface(
            Modifier.size(272.dp),
            shape = MaterialTheme.shapes.large,
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            if (qrBitmap != null) {
                Image(
                    bitmap = qrBitmap!!.asImageBitmap(),
                    contentDescription = "Bilibili 登录二维码",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
        Text(status, style = MaterialTheme.typography.bodyMedium)
        if (!expired && challenge != null) {
            Text(
                "二维码剩余有效时间：${remainingSeconds / 60}:${(remainingSeconds % 60).toString().padStart(2, '0')}",
                style = MaterialTheme.typography.labelMedium,
                color = if (remainingSeconds <= 30) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "登录凭证加密保存在本机。二维码有效期约 3 分钟。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        if (expired) PrimaryButton("重新生成二维码", { automaticRefreshCount = 0; reload++ }, Modifier.fillMaxWidth())
        SecondaryButton("取消", onBack, Modifier.fillMaxWidth())
    }
}

@Composable
fun YoutubeCookieLoginScreen(
    onBack: () -> Unit,
    onSave: (profileName: String, sourceUrl: String, cookieText: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profileName by remember { mutableStateOf("YouTube 主账号") }
    var sourceUrl by remember { mutableStateOf("https://www.youtube.com/") }
    var pageStatus by remember { mutableStateOf("请在下方网页完成 Google / YouTube 登录。") }
    var saveError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loadedUrl by remember { mutableStateOf("https://www.youtube.com/") }

    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }
    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") }
            Text("YouTube 登录", style = MaterialTheme.typography.titleLarge)
        }
        OutlinedTextField(
            value = profileName,
            onValueChange = { profileName = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            label = { Text("配置名称") },
            singleLine = true
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = sourceUrl,
                onValueChange = { sourceUrl = it },
                modifier = Modifier.weight(1f),
                label = { Text("登录 / Cookie 来源网址") },
                singleLine = true
            )
            IconButton(onClick = {
                runCatching {
                    YoutubeWebViewCookieExporter.normalizeTargetUrl(sourceUrl)
                }.onSuccess { uri ->
                    val normalized = uri.toString()
                    sourceUrl = normalized
                    loadedUrl = normalized
                    webView?.loadUrl(normalized)
                    pageStatus = "正在打开 $normalized"
                    saveError = null
                }.onFailure {
                    saveError = it.message ?: "网址无效。"
                }
            }) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = "打开网址")
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = {
                desktopMode = !desktopMode
                webView?.let { browser ->
                    browser.settings.apply {
                        userAgentString = if (desktopMode) {
                            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                        } else {
                            WebSettings.getDefaultUserAgent(context)
                        }
                        useWideViewPort = desktopMode
                        loadWithOverviewMode = desktopMode
                    }
                    browser.reload()
                }
            }) {
                Text(if (desktopMode) "切回移动版" else "桌面版")
            }
            OutlinedButton(onClick = { webView?.reload() }) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("刷新")
            }
            Spacer(Modifier.weight(1f))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    if (desktopMode) "当前：桌面版" else "当前：移动版",
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        AndroidView(
            factory = { viewContext ->
                WebView(viewContext).apply {
                    webView = this
                    settings.apply {
                        javaScriptEnabled = true
                        javaScriptCanOpenWindowsAutomatically = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        setGeolocationEnabled(true)
                        allowFileAccess = false
                        allowContentAccess = false
                        if (android.os.Build.VERSION.SDK_INT >= 26) safeBrowsingEnabled = true
                    }
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            pageStatus = "正在加载网页…"
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            loadedUrl = url ?: loadedUrl
                            pageStatus = view?.title?.takeIf { it.isNotBlank() }
                                ?.let { "已加载：$it" } ?: "网页已加载。完成登录后保存 Cookie。"
                            CookieManager.getInstance().flush()
                        }
                    }
                    loadUrl(loadedUrl)
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                pageStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            saveError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(
                    enabled = !isSaving && profileName.isNotBlank(),
                    onClick = {
                        scope.launch {
                            isSaving = true
                            saveError = null
                            runCatching {
                                CookieManager.getInstance().flush()
                                withContext(Dispatchers.IO) {
                                    YoutubeWebViewCookieExporter.export(
                                        context = context,
                                        url = sourceUrl,
                                        manager = CookieManager.getInstance()
                                    )
                                }
                            }.onSuccess { cookieText ->
                                onSave(profileName.trim(), sourceUrl.trim(), cookieText)
                            }.onFailure { failure ->
                                saveError = failure.message ?: "读取 YouTube Cookie 失败。"
                            }
                            isSaving = false
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isSaving) "正在读取…" else "保存 Cookie 配置")
                }
            }
        }
    }
}

@Composable
fun YoutubeCookieProfilesScreen(
    profiles: List<com.sxsbsxs.biliandyt.security.YoutubeCookieProfileSummary>,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
    onImportClipboard: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onCopy: (String) -> Unit,
    onExport: (String) -> Unit
) {
    var pendingDeleteProfile by remember { mutableStateOf<com.sxsbsxs.biliandyt.security.YoutubeCookieProfileSummary?>(null) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") }
            Column(Modifier.weight(1f)) {
                Text("YouTube Cookie 配置", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${profiles.size} 份配置 · ${profiles.count { it.enabled }} 份启用",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = onAdd, modifier = Modifier.weight(1f)) {
                Text("网页登录 / 新建")
            }
            OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) {
                Text("导入文件")
            }
        }
        OutlinedButton(onClick = onImportClipboard, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("从剪贴板导入 Netscape Cookie")
        }
        Text(
            "启用的配置会合并后同时用于 YouTube 单视频解析、播放列表解析和下载。Cookie 内容使用 Android Keystore 加密保存。",
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "读取网页登录数据时优先使用 Chromium Cookie 数据库，保留域名、路径、有效期、Secure 和 HttpOnly；不可读取时回退到 CookieManager。",
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (profiles.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "尚无 Cookie 配置。登录 YouTube 后保存，或导入 Netscape 格式 cookies.txt。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(profiles, key = { it.id }) { profile ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(profile.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        profile.sourceUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = profile.enabled,
                                    onCheckedChange = { onToggle(profile.id, it) }
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${profile.cookieCount} 条 Cookie",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { onCopy(profile.id) }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("复制")
                                }
                                TextButton(onClick = { onExport(profile.id) }) {
                                    Icon(Icons.Outlined.OpenInNew, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("导出文件")
                                }
                                TextButton(onClick = { pendingDeleteProfile = profile }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("删除")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    pendingDeleteProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProfile = null },
            title = { Text("删除 Cookie 配置？") },
            text = { Text("将永久删除“${profile.name}”中的登录凭证。此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteProfile = null
                    onDelete(profile.id)
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProfile = null }) { Text("取消") }
            }
        )
    }
}
