package com.sxsbsxs.biliandyt.ui.screens

import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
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
fun BiliQrLoginScreen(onBack: () -> Unit, onManualImport: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ 返回") }
            Text("Bilibili 登录", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            Modifier.size(272.dp),
            shape = MaterialTheme.shapes.large,
            color = Color.White,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("QR", style = MaterialTheme.typography.displayLarge, color = Color(0xFF222222))
                    Text("等待二维码服务接入", style = MaterialTheme.typography.labelMedium, color = Color.DarkGray)
                }
            }
        }
        Text("二维码登录", style = MaterialTheme.typography.titleLarge)
        Text(
            "当前页面为 UI 占位；不会伪造二维码或登录成功状态。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
            Text("状态：等待二维码服务", Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.weight(1f))
        SecondaryButton("手动导入 Cookie", onManualImport, Modifier.fillMaxWidth())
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
                        val cookie = CookieManager.getInstance()
                            .getCookie("https://www.youtube.com")
                            .orEmpty()
                            .trim()
                        if (cookie.isBlank()) {
                            saveError = "没有读取到 YouTube Cookie。请确认已完成登录，并等待页面加载后重试。"
                        } else {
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
