package com.sxsbsxs.biliandyt.ui.screens

import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.sxsbsxs.biliandyt.security.YoutubeWebViewCookieExporter

/**
 * YouTube's private login browser. The manifest runs this Activity in
 * :incognito_process; on Android P+ it also receives its own Chromium data dir.
 * Never call removeAllCookies from the main app process.
 */
class YoutubeIncognitoCookieActivity : Activity() {
    private lateinit var browser: WebView
    private lateinit var status: TextView
    private lateinit var saveButton: Button
    private var pendingSave = false
    private var targetUrl: String = "https://www.youtube.com/"

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WebView.setDataDirectorySuffix(COOKIE_WEBVIEW_SUFFIX)
        }
        super.onCreate(savedInstanceState)

        targetUrl = intent.getStringExtra(EXTRA_URL) ?: "https://www.youtube.com/"
        val desktop = intent.getBooleanExtra(EXTRA_DESKTOP, false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        val title = TextView(this).apply {
            text = "无痕网页登录"
            textSize = 19f
            setTextColor(Color.BLACK)
        }
        val close = Button(this).apply {
            text = "关闭"
            setOnClickListener { setResult(RESULT_CANCELED); finish() }
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(48), 1f))
        header.addView(close)
        status = TextView(this).apply {
            text = "正在启动独立登录环境…"
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        browser = WebView(this)
        saveButton = Button(this).apply {
            text = "完成登录并保存 Cookie"
            isEnabled = false
            setOnClickListener { refreshAndExport() }
        }
        root.addView(header)
        root.addView(status)
        root.addView(browser, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(saveButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(56)
        ).apply { setMargins(dp(16), dp(8), dp(16), dp(12)) })
        setContentView(root)

        val manager = CookieManager.getInstance()
        manager.setAcceptCookie(true)
        browser.apply {
            settings.javaScriptEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.domStorageEnabled = true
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
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    status.text = "正在加载网页登录页面…"
                    super.onPageStarted(view, url, favicon)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    manager.flush()
                    status.text = if (url?.contains("robots.txt", true) == true) {
                        "会话刷新完成，正在读取 Cookie…"
                    } else {
                        view?.title?.takeIf(String::isNotBlank)?.let { "已加载：$it。请完成登录。" }
                            ?: "网页已加载。请完成登录后保存。"
                    }
                    saveButton.isEnabled = true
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
        manager.setAcceptThirdPartyCookies(browser, true)
        // This process has a separate WebView data directory. Clear only that
        // directory's session, never the ordinary app's login state.
        manager.removeAllCookies {
            WebStorage.getInstance().deleteAllData()
            browser.clearHistory()
            browser.clearCache(true)
            browser.clearFormData()
            browser.post { browser.loadUrl(targetUrl) }
        }
    }

    private fun refreshAndExport() {
        pendingSave = true
        saveButton.isEnabled = false
        status.text = "正在刷新 YouTube 会话…"
        browser.loadUrl("https://www.youtube.com/robots.txt")
    }

    private fun exportCookies() {
        saveButton.isEnabled = false
        runCatching {
            CookieManager.getInstance().flush()
            YoutubeWebViewCookieExporter.export(\n                context = this,\n                url = targetUrl,\n                manager = CookieManager.getInstance(),\n                dataDirectorySuffix = COOKIE_WEBVIEW_SUFFIX\n            )
        }.onSuccess { cookieText ->
            setResult(RESULT_OK, intent.putExtra(EXTRA_COOKIE_TEXT, cookieText))
            finish()
        }.onFailure { error ->
            status.text = error.message ?: "没有读取到有效登录 Cookie，请确认已登录后重试。"
            saveButton.isEnabled = true
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        if (::browser.isInitialized) {
            browser.stopLoading()
            browser.webChromeClient = null
            browser.webViewClient = WebViewClient()
            browser.destroy()
        }
        super.onDestroy()
    }

    companion object {
        const val COOKIE_WEBVIEW_SUFFIX = "youtube_cookie_incognito"\n        const val EXTRA_URL = "youtube_incognito_url"
        const val EXTRA_DESKTOP = "youtube_incognito_desktop"
        const val EXTRA_COOKIE_TEXT = "youtube_incognito_cookie_text"
        const val EXTRA_ERROR = "youtube_incognito_error"
    }
}
