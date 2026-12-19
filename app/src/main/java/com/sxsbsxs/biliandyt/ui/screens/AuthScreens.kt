package com.sxsbsxs.biliandyt.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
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
    var error by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(reload) {
        challenge = null
        qrBitmap = null
        expired = false
        error = null
        status = "正在申请二维码…"
        try {
            val next = withContext(Dispatchers.IO) { service.generate() }
            challenge = next
            status = "请使用哔哩哔哩手机客户端扫描二维码。"
            repeat(90) {
                delay(2_000)
                val result = withContext(Dispatchers.IO) { service.poll(next) }
                status = result.message
                when (result.state) {
                    BiliQrState.WAITING -> Unit
                    BiliQrState.SCANNED -> status = "已扫码，请在手机上确认登录。"
                    BiliQrState.EXPIRED -> {
                        expired = true
                        return@LaunchedEffect
                    }
                    BiliQrState.SUCCESS -> {
                        onLogin(requireNotNull(result.cookie))
                        return@LaunchedEffect
                    }
                }
            }
            expired = true
            status = "二维码等待超时，请重新生成。"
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
            TextButton(onClick = onBack) { Text("返回") }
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
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "登录凭证加密保存在本机。二维码有效期约 3 分钟。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        if (expired) PrimaryButton("重新生成二维码", { reload++ }, Modifier.fillMaxWidth())
        SecondaryButton("取消", onBack, Modifier.fillMaxWidth())
    }
}

@Composable
fun YoutubeCookieLoginScreen(onBack: () -> Unit, onSave: (String) -> Unit) {
    var pageStatus by remember { mutableStateOf("请在页面内完成 YouTube 登录，然后保存登录状态。") }
    var saveError by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("返回") }
            Text("YouTube 登录", style = MaterialTheme.typography.titleLarge)
        }
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                "登录状态只保存在本机加密存储中，不会写入日志或剪贴板。",
                Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            pageStatus = "页面已加载。登录后保存登录状态。"
                        }
                    }
                    loadUrl("https://www.youtube.com/")
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(pageStatus, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            saveError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("取消", onBack, Modifier.weight(1f))
                PrimaryButton(
                    "保存登录状态",
                    onClick = {
                        CookieManager.getInstance().flush()
                        val cookie = runCatching {
                            YoutubeWebViewCookieExporter.export(CookieManager.getInstance())
                        }.getOrElse {
                            saveError = it.message ?: "没有读取到有效的 YouTube 登录 Cookie。"
                            ""
                        }
                        if (cookie.isNotBlank()) {
                            saveError = null
                            onSave(cookie)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
