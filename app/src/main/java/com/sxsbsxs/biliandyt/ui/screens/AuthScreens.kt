package com.sxsbsxs.biliandyt.ui.screens

import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.sxsbsxs.biliandyt.security.BiliQrLoginService
import com.sxsbsxs.biliandyt.security.BiliQrState
import com.sxsbsxs.biliandyt.security.BiliQrChallenge
import com.sxsbsxs.biliandyt.security.YoutubeWebViewCookieExporter
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sxsbsxs.biliandyt.ui.components.*

@Composable
fun BiliQrLoginScreen(onBack: () -> Unit, onLogin: (String) -> Unit, service: BiliQrLoginService) {
    var reload by remember { mutableIntStateOf(0) }
    var challenge by remember { mutableStateOf<BiliQrChallenge?>(null) }
    var status by remember { mutableStateOf("正在申请二维码…") }
    var expired by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reload) {
        challenge = null
        expired = false
        error = null
        status = "正在申请二维码…"
        try {
            val next = withContext(kotlinx.coroutines.Dispatchers.IO) { service.generate() }
            challenge = next
            status = "请使用哔哩哔哩手机客户端扫描二维码。"
            repeat(90) {
                delay(2_000)
                val result = withContext(kotlinx.coroutines.Dispatchers.IO) { service.poll(next) }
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
        } catch (failure: Exception) {
            error = failure.message ?: "B站二维码登录失败"
            expired = true
        }
    }

    val qrBitmap = remember(challenge) {
        challenge?.let { item ->
            runCatching {
                val matrix = QRCodeWriter().encode(item.url, BarcodeFormat.QR_CODE, 720, 720)
                Bitmap.createBitmap(720, 720, Bitmap.Config.ARGB_8888).apply {
                    for (x in 0 until 720) for (y in 0 until 720) {
                        setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                    }
                }
            }.getOrNull()
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ 返回") }
            Text("Bilibili 扫码登录", style = MaterialTheme.typography.titleLarge)
        }
        Surface(Modifier.size(272.dp), shape = MaterialTheme.shapes.large, color = Color.White,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            if (qrBitmap != null) {
                Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "Bilibili 登录二维码",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(12.dp))
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
        Text(status, style = MaterialTheme.typography.bodyMedium)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Text("登录凭证使用 Android Keystore 加密后保存在本机。二维码有效期约 3 分钟。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        if (expired) PrimaryButton("重新生成二维码", { reload++ }, Modifier.fillMaxWidth())
        SecondaryButton("取消", onBack, Modifier.fillMaxWidth())
    }
}
@Composable
fun YoutubeCookieLoginScreen(
    onBack: () -> Unit,
    onSave: (String) -> Unit
) {
    var pageStatus by remember { mutableStateOf("请在页面内完成 YouTube 登录，然后保存 Cookie。") }
    var saveError by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("‹ 返回") }
            Text("YouTube 登录", style = MaterialTheme.typography.titleLarge)
        }
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                "Cookie 仅保存在本机加密存储中。不要分享登录凭证；应用不会将 Cookie 写入日志或剪贴板。",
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
                            pageStatus = "页面已加载。登录后点击下方“保存登录状态”。"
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
            Text(pageStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (saveError != null) {
                Text(saveError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
