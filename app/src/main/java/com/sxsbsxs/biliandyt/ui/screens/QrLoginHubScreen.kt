package com.sxsbsxs.biliandyt.ui.screens

import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sxsbsxs.biliandyt.security.BiliQrLoginService
import com.sxsbsxs.biliandyt.security.NetscapeCookie
import com.sxsbsxs.biliandyt.security.NetscapeCookieCodec
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileStore
import com.sxsbsxs.biliandyt.security.YoutubeCookieProfileSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A video platform that offers QR-code login on its official site or native API. */
data class QrLoginPlatform(
    val id: String,
    val name: String,
    val loginUrl: String,
    val cookieUrl: String,
    val cookieDomain: String,
    val note: String,
    val nativeBiliApi: Boolean = false,
    val clientPackages: List<String> = emptyList()
)

object QrLoginCatalog {
    val platforms = listOf(
        QrLoginPlatform(
            id = "bilibili",
            name = "哔哩哔哩",
            loginUrl = "https://passport.bilibili.com/login",
            cookieUrl = "https://www.bilibili.com/",
            cookieDomain = ".bilibili.com",
            note = "原生接口生成二维码，可用另一台设备扫码，也可点“跳转二维码登录”直接拉起本机哔哩哔哩客户端确认。",
            nativeBiliApi = true
        ),
        QrLoginPlatform(
            id = "tencent",
            name = "腾讯视频",
            loginUrl = "https://ui.ptlogin2.qq.com/cgi-bin/login?style=9&appid=716027609&daid=383&s_url=https%3A%2F%2Fv.qq.com%2F",
            cookieUrl = "https://v.qq.com/",
            cookieDomain = ".qq.com",
            note = "官方登录面板支持 QQ 手机版或微信扫码，扫码确认后点击“保存登录 Cookie”。",
            clientPackages = listOf("com.tencent.qqlive", "com.tencent.mobileqq")
        ),
        QrLoginPlatform(
            id = "douyin",
            name = "抖音",
            loginUrl = "https://www.douyin.com/passport/general/login_guiding_strategy/",
            cookieUrl = "https://www.douyin.com/",
            cookieDomain = ".douyin.com",
            note = "官方网页右上角/登录弹窗提供抖音 App 扫码二维码，登录后保存 Cookie 可提升解析成功率。",
            clientPackages = listOf("com.ss.android.ugc.aweme", "com.ss.android.ugc.aweme.lite")
        ),
        QrLoginPlatform(
            id = "kuaishou",
            name = "快手",
            loginUrl = "https://www.kuaishou.com/",
            cookieUrl = "https://www.kuaishou.com/",
            cookieDomain = ".kuaishou.com",
            note = "官方网页提供快手 App 扫码登录入口，确认授权后保存 Cookie。",
            clientPackages = listOf("com.smile.gifmaker", "com.kuaishou.nebula")
        ),
        QrLoginPlatform(
            id = "iqiyi",
            name = "爱奇艺",
            loginUrl = "https://www.iqiyi.com/",
            cookieUrl = "https://www.iqiyi.com/",
            cookieDomain = ".iqiyi.com",
            note = "爱奇艺官方通行证支持手机客户端扫码登录，登录后回到本页保存 Cookie。",
            clientPackages = listOf("com.qiyi.video")
        ),
        QrLoginPlatform(
            id = "youku",
            name = "优酷",
            loginUrl = "https://account.youku.com/login.htm",
            cookieUrl = "https://youku.com/",
            cookieDomain = ".youku.com",
            note = "优酷官方登录框支持优酷/淘宝 App 扫码，扫码完成后保存 Cookie。",
            clientPackages = listOf("com.youku.phone")
        ),
        QrLoginPlatform(
            id = "mgtv",
            name = "芒果TV",
            loginUrl = "https://www.mgtv.com/",
            cookieUrl = "https://www.mgtv.com/",
            cookieDomain = ".mgtv.com",
            note = "芒果TV 官方网页登录弹窗提供手机芒果TV App 扫码入口。",
            clientPackages = listOf("com.hunantv.imgo.activity")
        ),
        QrLoginPlatform(
            id = "weibo",
            name = "微博",
            loginUrl = "https://passport.weibo.com/sso/signin?entry=weibo&r=https%3A%2F%2Fweibo.com%2F",
            cookieUrl = "https://weibo.com/",
            cookieDomain = ".weibo.com",
            note = "微博官方登录页支持微博客户端扫码，适用于微博视频解析下载。",
            clientPackages = listOf("com.sina.weibo")
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrLoginHubScreen(
    onBack: () -> Unit,
    onLogin: (String) -> Unit,
    service: BiliQrLoginService,
    onOpenWebLogin: () -> Unit,
    onCookieProfilesChange: (List<YoutubeCookieProfileSummary>) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profileStore = remember(context) { YoutubeCookieProfileStore(context) }

    var selectedPlatformId by remember { mutableStateOf(QrLoginCatalog.platforms.first().id) }
    val selectedPlatform = QrLoginCatalog.platforms.first { it.id == selectedPlatformId }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var desktopMode by remember(selectedPlatformId) { mutableStateOf(true) }
    var webReload by remember { mutableStateOf(0) }
    var webView by remember(selectedPlatformId) { mutableStateOf<WebView?>(null) }
    var pageStatus by remember(selectedPlatformId) { mutableStateOf("正在加载官方登录页…") }
    var saveMessage by remember(selectedPlatformId) { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    BackHandler(enabled = webView?.canGoBack() == true && !selectedPlatform.nativeBiliApi) {
        webView?.goBack()
    }
    DisposableEffect(selectedPlatformId) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("扫码登录", style = MaterialTheme.typography.titleLarge)
                Text("凡支持扫码登录的视频平台统一在这里选择",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        ExposedDropdownMenuBox(
            expanded = dropdownExpanded,
            onExpandedChange = { dropdownExpanded = it },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        ) {
            OutlinedTextField(
                value = selectedPlatform.name,
                onValueChange = {},
                readOnly = true,
                label = { Text("选择扫码平台") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = dropdownExpanded, onDismissRequest = { dropdownExpanded = false }) {
                QrLoginCatalog.platforms.forEach { platform ->
                    DropdownMenuItem(
                        text = { Text(platform.name + if (platform.nativeBiliApi) "（原生扫码）" else "") },
                        onClick = {
                            selectedPlatformId = platform.id
                            dropdownExpanded = false
                        }
                    )
                }
            }
        }

        // Every platform entry has its own clickable jump link to its official login page.
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!selectedPlatform.nativeBiliApi) {
                Text(
                    "跳转二维码登录",
                    modifier = Modifier.clickable {
                        val opened = openOfficialQrClient(
                            context = context,
                            url = selectedPlatform.loginUrl,
                            packages = selectedPlatform.clientPackages
                        )
                        if (!opened) {
                            android.widget.Toast.makeText(
                                context,
                                "未检测到${selectedPlatform.name}客户端，或当前版本不支持此登录入口；请安装/升级后重试，也可以直接在下方页面扫码",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = androidx.compose.ui.graphics.Color(0xFF1E88E5)
                )
                Icon(
                    Icons.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = androidx.compose.ui.graphics.Color(0xFF1E88E5)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "网页 Cookie 登录",
                modifier = Modifier.clickable(onClick = onOpenWebLogin),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            selectedPlatform.note,
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (selectedPlatform.nativeBiliApi) {
            BiliQrLoginScreen(
                onBack = onBack,
                onLogin = onLogin,
                service = service,
                embedded = true
            )
        } else {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = desktopMode, onCheckedChange = { desktopMode = it })
                    Text("电脑版页面", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(
                    onClick = {
                        webReload++
                        webView?.let { view ->
                            pageStatus = "正在刷新官方登录页…"
                            view.reload()
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("刷新二维码", style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(pageStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            saveMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 2.dp))
            }
            Spacer(Modifier.height(4.dp))

            key(selectedPlatformId, desktopMode, webReload) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.apply {
                            javaScriptEnabled = true
                            javaScriptCanOpenWindowsAutomatically = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            if (desktopMode) {
                                userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                pageStatus = view?.title?.takeIf { it.isNotBlank() }
                                    ?.let { "已加载：$it" } ?: "官方页面已加载，请扫码并在手机端确认"
                                CookieManager.getInstance().flush()
                            }
                        }
                        loadUrl(selectedPlatform.loginUrl)
                    }.also { webView = it }
                },
                update = { view -> webView = view },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            }

            Button(
                onClick = {
                    scope.launch {
                        isSaving = true
                        saveMessage = null
                        runCatching {
                            CookieManager.getInstance().flush()
                            val netscape = withContext(Dispatchers.IO) {
                                buildCookieHeaderNetscape(selectedPlatform)
                            }
                            withContext(Dispatchers.IO) {
                                profileStore.saveProfile(
                                    name = "${selectedPlatform.name} 扫码登录",
                                    sourceUrl = selectedPlatform.cookieUrl,
                                    cookieText = netscape,
                                    enabled = true
                                )
                            }
                        }.onSuccess {
                            onCookieProfilesChange(profileStore.listProfiles())
                            saveMessage = "已保存 ${selectedPlatform.name} Cookie，下载该平台视频时会自动按域名附带。"
                        }.onFailure { failure ->
                            saveMessage = failure.message ?: "尚未读取到登录 Cookie，请确认已在页面中完成登录。"
                        }
                        isSaving = false
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Text(if (isSaving) "正在保存…" else "保存登录 Cookie")
            }
        }
    }
}

private fun buildCookieHeaderNetscape(platform: QrLoginPlatform): String {
    val manager = CookieManager.getInstance()
    val hosts = linkedSetOf(platform.cookieUrl)
    val baseDomain = platform.cookieDomain.trimStart('.')
    hosts += "https://www.$baseDomain/"
    hosts += "https://passport.$baseDomain/"
    val cookies = LinkedHashMap<Triple<String, String, String>, NetscapeCookie>()
    hosts.forEach { url ->
        val header = manager.getCookie(url).orEmpty()
        header.split(';').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isNotBlank() && value.isNotBlank()) {
                    val cookie = NetscapeCookie(
                        domain = platform.cookieDomain,
                        includeSubdomains = true,
                        path = "/",
                        secure = true,
                        expiresEpochSeconds = 0L,
                        name = name,
                        value = value
                    )
                    cookies[Triple(cookie.domain, cookie.path, cookie.name)] = cookie
                }
            }
        }
    }
    require(cookies.isNotEmpty()) { "暂未读取到 ${platform.name} 的 Cookie，请先在页面内完成扫码登录。" }
    return NetscapeCookieCodec.serialize(cookies.values.toList())
}
