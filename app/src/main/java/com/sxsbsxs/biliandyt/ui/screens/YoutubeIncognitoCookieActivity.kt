package com.sxsbsxs.biliandyt.ui.screens

import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sxsbsxs.biliandyt.security.YoutubeWebViewCookieExporter
import com.sxsbsxs.biliandyt.ui.theme.AppThemeMode
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme

/**
 * YouTube's private login browser. The manifest runs this Activity in
 * :incognito_process; on Android P+ it also receives its own Chromium data dir.
 * Never call removeAllCookies from the main app process.
 */
class YoutubeIncognitoCookieActivity : ComponentActivity() {
    private var browser: WebView? = null
    private var pendingSave = false
    private var targetUrl: String = "https://www.youtube.com/"
    private var desktop = false
    private var statusText by mutableStateOf("正在启动独立登录环境…")
    private var saveEnabled by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WebView.setDataDirectorySuffix(COOKIE_WEBVIEW_SUFFIX)
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        targetUrl = intent.getStringExtra(EXTRA_URL) ?: "https://www.youtube.com/"
        desktop = intent.getBooleanExtra(EXTRA_DESKTOP, false)

        setContent {
            BiliAndYtTheme(mode = AppThemeMode.SYSTEM) {
                IncognitoLoginScreen(
                    status = statusText,
                    saveEnabled = saveEnabled,
                    onClose = { setResult(RESULT_CANCELED); finish() },
                    onSave = ::refreshAndExport,
                    onBrowserCreated = { view ->
                        browser = view
                        configureBrowser(view)
                    },
                    onBrowserReleased = { view ->
                        if (browser === view) {
                            browser = null
                            destroyBrowser(view)
                        }
                    }
                )
            }
        }
    }

    private fun configureBrowser(view: WebView) {
        val manager = CookieManager.getInstance()
        manager.setAcceptCookie(true)
        view.apply {
            settings.javaScriptEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.domStorageEnabled = false
            settings.databaseEnabled = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            settings.setGeolocationEnabled(false)
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            if (Build.VERSION.SDK_INT >= 26) settings.safeBrowsingEnabled = true
            if (desktop) {
                settings.userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
            }
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    statusText = "正在加载网页登录页面…"
                    super.onPageStarted(view, url, favicon)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    manager.flush()
                    statusText = if (url?.contains("robots.txt", true) == true) {
                        "会话刷新完成，正在读取 Cookie…"
                    } else {
                        view?.title?.takeIf(String::isNotBlank)?.let { "已加载：$it。请完成登录。" }
                            ?: "网页已加载。请完成登录后保存。"
                    }
                    saveEnabled = true
                    if (pendingSave && url?.contains("youtube.com/robots.txt", true) == true) {
                        pendingSave = false
                        exportCookies()
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return request?.url?.scheme?.let { it != "http" && it != "https" } ?: false
                }
            }
        }
        manager.setAcceptThirdPartyCookies(view, true)
        // This process has a separate WebView data directory. Clear only that
        // directory's session, never the ordinary app's login state.
        manager.removeAllCookies {
            WebStorage.getInstance().deleteAllData()
            view.clearHistory()
            view.clearCache(true)
            view.clearFormData()
            view.post { view.loadUrl(targetUrl) }
        }
    }

    private fun refreshAndExport() {
        val targetHost = runCatching { java.net.URI(targetUrl).host.orEmpty() }.getOrDefault("")
        if (!YoutubeWebViewCookieExporter.isYoutubeLoginTarget(targetHost)) {
            pendingSave = false
            exportCookies()
            return
        }
        pendingSave = true
        saveEnabled = false
        statusText = "正在刷新网页登录会话…"
        browser?.loadUrl("https://www.youtube.com/robots.txt")
    }

    private fun exportCookies() {
        saveEnabled = false
        runCatching {
            CookieManager.getInstance().flush()
            YoutubeWebViewCookieExporter.export(
                context = this,
                url = targetUrl,
                manager = CookieManager.getInstance(),
                dataDirectorySuffix = COOKIE_WEBVIEW_SUFFIX
            )
        }.onSuccess { cookieText ->
            setResult(RESULT_OK, intent.putExtra(EXTRA_COOKIE_TEXT, cookieText))
            finish()
        }.onFailure { error ->
            statusText = error.message ?: "没有读取到有效登录 Cookie，请确认已登录后重试。"
            saveEnabled = true
        }
    }

    private fun destroyBrowser(view: WebView) {
        view.stopLoading()
        view.webChromeClient = null
        view.webViewClient = WebViewClient()
        view.destroy()
    }

    override fun onDestroy() {
        browser?.let {
            browser = null
            destroyBrowser(it)
        }
        super.onDestroy()
    }

    companion object {
        const val COOKIE_WEBVIEW_SUFFIX = "youtube_cookie_incognito"
        const val EXTRA_URL = "youtube_incognito_url"
        const val EXTRA_DESKTOP = "youtube_incognito_desktop"
        const val EXTRA_COOKIE_TEXT = "youtube_incognito_cookie_text"
        const val EXTRA_ERROR = "youtube_incognito_error"
    }
}

@Composable
private fun IncognitoLoginScreen(
    status: String,
    saveEnabled: Boolean,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onBrowserCreated: (WebView) -> Unit,
    onBrowserReleased: (WebView) -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭无痕登录")
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text("无痕网页登录", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "独立进程与 Cookie 存储，不影响主应用登录状态",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                status,
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AndroidView(
                factory = { context ->
                    WebView(context).also(onBrowserCreated)
                },
                modifier = Modifier.fillMaxWidth().weight(1f),
                onRelease = onBrowserReleased
            )
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Button(
                        onClick = onSave,
                        enabled = saveEnabled,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (saveEnabled) "完成登录并保存 Cookie" else "等待页面加载…")
                    }
                }
            }
        }
    }
}
