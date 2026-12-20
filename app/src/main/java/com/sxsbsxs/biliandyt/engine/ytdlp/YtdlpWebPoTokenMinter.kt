package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Web PO Token minting ported from YTDLnis' WebPoTokenMinter / PoTokenWebView.
 * BotGuard runs inside a local WebView; yt-dlp requests tokens through a
 * key-protected loopback server, so token values are not added to command logs.
 */
internal object YtdlpWebPoTokenMinter {
    private const val INIT_TIMEOUT_MS = 30_000L
    internal const val MINT_TIMEOUT_MS = 60_000L
    private val mutex = Mutex()
    private var generator: BotGuardWebView? = null

    data class MintedToken(val value: String, val expiresAtEpochSeconds: Long)

    suspend fun mint(context: Context, identifier: String): MintedToken = mutex.withLock {
        require(identifier.isNotBlank() && identifier.length <= 32_768) {
            "YouTube PO Token content binding is empty or too large."
        }
        var current = generator
        if (current == null || current.isExpired()) {
            current?.close()
            current = createGenerator(context.applicationContext)
            generator = current
        }
        try {
            current.mint(identifier)
        } catch (failure: Exception) {
            if (failure is CancellationException && failure !is TimeoutCancellationException) throw failure
            Log.w("YtdlpWebPoToken", "BotGuard WebView failed; recreating it once.", failure)
            current.close()
            generator = null
            val replacement = createGenerator(context.applicationContext)
            generator = replacement
            replacement.mint(identifier)
        }
    }

    suspend fun close() = mutex.withLock {
        generator?.close()
        generator = null
    }

    private suspend fun createGenerator(context: Context): BotGuardWebView =
        withTimeout(INIT_TIMEOUT_MS) { BotGuardWebView.create(context) }
}

private class BotGuardWebView private constructor(
    private val context: Context,
    private val webView: WebView,
    private val readyContinuation: CancellableContinuation<BotGuardWebView>
) {
    private val handler = Handler(Looper.getMainLooper())
    private val closed = AtomicBoolean(false)
    private val initialized = AtomicBoolean(false)
    private val nextRequestId = AtomicLong()
    private val tokenContinuations = ConcurrentHashMap<Long, CancellableContinuation<String>>()
    @Volatile private var expirationEpochSeconds: Long = 0L
    private val ioJob = SupervisorJob()
    private val ioScope = CoroutineScope(Dispatchers.IO + ioJob)

    init {
        webView.settings.apply {
            javaScriptEnabled = true
            userAgentString = USER_AGENT
            if (android.os.Build.VERSION.SDK_INT >= 26) safeBrowsingEnabled = false
            javaScriptCanOpenWindowsAutomatically = true
            domStorageEnabled = true
            databaseEnabled = true
            blockNetworkLoads = true
            allowFileAccess = false
            allowContentAccess = false
        }
        webView.addJavascriptInterface(this, JS_INTERFACE)
        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                if (message.message().contains("Uncaught", ignoreCase = true)) {
                    failInitialization(
                        BadBotGuardWebViewException(
                            "BotGuard WebView JavaScript failed at ${message.sourceId()}:${message.lineNumber()}"
                        )
                    )
                }
                return super.onConsoleMessage(message)
            }
        }
        webView.webViewClient = WebViewClient()
    }

    private fun loadLocalBotGuardPage() {
        ioScope.launch {
            runCatching {
                val html = context.assets.open("po_token.html").bufferedReader().use { it.readText() }
                withContext(Dispatchers.Main) {
                    if (!closed.get()) {
                        val bootScript = "\n${JS_INTERFACE}.downloadAndRunBotguard()</script>"
                        webView.loadDataWithBaseURL(
                            "https://www.youtube.com",
                            html.replaceFirst("</script>", bootScript),
                            "text/html",
                            "utf-8",
                            null
                        )
                    }
                }
            }.onFailure(::failInitialization)
        }
    }

    @JavascriptInterface
    fun downloadAndRunBotguard() {
        ioScope.launch {
            runCatching {
                val challenge = makeBotGuardRequest(
                    "https://www.youtube.com/api/jnn/v1/Create",
                    listOf(REQUEST_KEY)
                )
                val challengeObject = parseChallengeData(challenge)
                withContext(Dispatchers.Main) {
                    if (closed.get()) return@withContext
                    webView.evaluateJavascript(
                        """
                        try {
                            data = $challengeObject;
                            runBotGuard(data).then(function (result) {
                                this.webPoSignalOutput = result.webPoSignalOutput;
                                ${JS_INTERFACE}.onRunBotguardResult(result.botguardResponse);
                            }, function (error) {
                                ${JS_INTERFACE}.onJsInitializationError(error + "\n" + error.stack);
                            });
                        } catch (error) {
                            ${JS_INTERFACE}.onJsInitializationError(error + "\n" + error.stack);
                        }
                        """.trimIndent(),
                        null
                    )
                }
            }.onFailure(::failInitialization)
        }
    }

    @JavascriptInterface
    fun onRunBotguardResult(botguardResponse: String) {
        ioScope.launch {
            runCatching {
                val response = makeBotGuardRequest(
                    "https://www.youtube.com/api/jnn/v1/GenerateIT",
                    listOf(REQUEST_KEY, botguardResponse)
                )
                val (integrityToken, lifetimeSeconds) = parseIntegrityTokenData(response)
                expirationEpochSeconds = System.currentTimeMillis() / 1000L +
            (lifetimeSeconds - 600L).coerceAtLeast(60L)
                withContext(Dispatchers.Main) {
                    if (closed.get()) return@withContext
                    webView.evaluateJavascript("this.integrityToken = $integrityToken") {
                        if (initialized.compareAndSet(false, true) && readyContinuation.isActive) {
                            readyContinuation.resume(this@BotGuardWebView)
                        }
                    }
                }
            }.onFailure(::failInitialization)
        }
    }

    @JavascriptInterface
    fun onJsInitializationError(error: String) {
        failInitialization(
            if (error.contains("SyntaxError", ignoreCase = true)) {
                BadBotGuardWebViewException("BotGuard WebView cannot execute this JavaScript challenge.")
            } else {
                IllegalStateException("BotGuard initialization failed: ${error.take(500)}")
            }
        )
    }

    suspend fun mint(identifier: String): YtdlpWebPoTokenMinter.MintedToken =
        withTimeout(YtdlpWebPoTokenMinter.MINT_TIMEOUT_MS) {
            val token = suspendCancellableCoroutine<String> { continuation ->
                val id = nextRequestId.incrementAndGet()
                tokenContinuations[id] = continuation
                continuation.invokeOnCancellation { tokenContinuations.remove(id) }
                val unsignedBytes = identifier.toByteArray(Charsets.UTF_8)
                    .joinToString(",") { (it.toInt() and 0xff).toString() }
                val posted = handler.post {
                    if (closed.get()) {
                        tokenContinuations.remove(id)?.resumeWithException(
                            IllegalStateException("BotGuard WebView is closed.")
                        )
                        return@post
                    }
                    webView.evaluateJavascript(
                        """
                        try {
                            requestId = $id;
                            u8Identifier = new Uint8Array([$unsignedBytes]);
                            poTokenU8 = obtainPoToken(webPoSignalOutput, integrityToken, u8Identifier);
                            poTokenU8String = "";
                            for (let i = 0; i < poTokenU8.length; i++) {
                                if (i !== 0) poTokenU8String += ",";
                                poTokenU8String += poTokenU8[i];
                            }
                            ${JS_INTERFACE}.onObtainPoTokenResult(requestId, poTokenU8String);
                        } catch (error) {
                            ${JS_INTERFACE}.onObtainPoTokenError($id, error + "\n" + error.stack);
                        }
                        """.trimIndent(),
                        null
                    )
                }
                if (!posted) {
                    tokenContinuations.remove(id)?.resumeWithException(
                        IllegalStateException("Could not post PO Token request to the WebView main thread.")
                    )
                }
            }
            YtdlpWebPoTokenMinter.MintedToken(token, expirationEpochSeconds)
        }

    @JavascriptInterface
    fun onObtainPoTokenResult(requestId: Long, rawBytes: String) {
        val token = runCatching {
            val bytes = rawBytes.split(',')
                .filter(String::isNotBlank)
                .map { it.toInt().also { byte -> require(byte in 0..255) }.toByte() }
                .toByteArray()
            require(bytes.isNotEmpty()) { "BotGuard returned an empty PO Token." }
            Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP)
        }
        tokenContinuations.remove(requestId)?.let { continuation ->
            token.fold(
                onSuccess = { continuation.resume(it) },
                onFailure = { continuation.resumeWithException(it) }
            )
        }
    }

    @JavascriptInterface
    fun onObtainPoTokenError(requestId: Long, error: String) {
        tokenContinuations.remove(requestId)?.resumeWithException(
            IllegalStateException("BotGuard could not mint a PO Token: ${error.take(500)}")
        )
    }

    fun isExpired(): Boolean = System.currentTimeMillis() / 1000L >= expirationEpochSeconds

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        failAllTokens(IllegalStateException("BotGuard WebView has been closed."))
        ioJob.cancel()
        handler.post {
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.onPause()
                webView.removeJavascriptInterface(JS_INTERFACE)
                webView.removeAllViews()
                webView.destroy()
            }
        }
    }

    private fun failInitialization(failure: Throwable) {
        if (!initialized.compareAndSet(false, true)) return
        close()
        if (readyContinuation.isActive) readyContinuation.resumeWithException(failure)
    }

    private fun failAllTokens(failure: Throwable) {
        tokenContinuations.keys.toList().forEach { id ->
            tokenContinuations.remove(id)?.resumeWithException(failure)
        }
    }

    private fun makeBotGuardRequest(endpoint: String, data: List<String>): String {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json+protobuf")
            setRequestProperty("x-goog-api-key", GOOGLE_API_KEY)
            setRequestProperty("x-user-agent", "grpc-web-javascript/0.1")
        }
        try {
            val body = JSONArray(data).toString().toByteArray(Charsets.UTF_8)
            connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val content = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code != 200) {
                throw IllegalStateException("BotGuard service returned HTTP $code: ${content.take(300)}")
            }
            return content
        } finally {
            connection.disconnect()
        }
    }

    private fun parseChallengeData(raw: String): String {
        val outer = JSONArray(raw)
        val challenge = if (outer.length() > 1 && outer.opt(1) is String) {
            JSONArray(descramble(outer.getString(1)))
        } else {
            outer.getJSONArray(0)
        }
        val interpreter = JSONObject()
            .put("privateDoNotAccessOrElseSafeScriptWrappedValue", firstString(challenge.optJSONArray(1)) ?: JSONObject.NULL)
            .put("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue", firstString(challenge.optJSONArray(2)) ?: JSONObject.NULL)
        return JSONObject()
            .put("messageId", challenge.getString(0))
            .put("interpreterJavascript", interpreter)
            .put("interpreterHash", challenge.getString(3))
            .put("program", challenge.getString(4))
            .put("globalName", challenge.getString(5))
            .put("clientExperimentsStateBlob", challenge.getString(7))
            .toString()
    }

    private fun firstString(array: JSONArray?): String? {
        if (array == null) return null
        for (index in 0 until array.length()) {
            val value = array.opt(index)
            if (value is String) return value
        }
        return null
    }

    private fun parseIntegrityTokenData(raw: String): Pair<String, Long> {
        val values = JSONArray(raw)
        val bytes = decodeBotGuardBase64(values.getString(0))
        val jsBytes = bytes.joinToString(",") { (it.toInt() and 0xff).toString() }
        return "new Uint8Array([$jsBytes])" to values.getLong(1)
    }

    private fun descramble(value: String): String =
        decodeBotGuardBase64(value).map { ((it.toInt() and 0xff) + 97).toByte() }
            .toByteArray().toString(Charsets.UTF_8)

    private fun decodeBotGuardBase64(value: String): ByteArray {
        val standard = value.replace('-', '+').replace('_', '/').replace('.', '=')
        val padded = standard + "=".repeat((4 - standard.length % 4) % 4)
        return Base64.decode(padded, Base64.DEFAULT)
    }

    companion object {
        private const val JS_INTERFACE = "PoTokenWebView"
        private const val GOOGLE_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
        private const val REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        suspend fun create(context: Context): BotGuardWebView =
            withTimeout(30_000L) {
                suspendCancellableCoroutine<BotGuardWebView> { continuation ->
                    Handler(Looper.getMainLooper()).post {
                        if (!continuation.isActive) return@post
                        val webView = WebView(context)
                        val generator = BotGuardWebView(context, webView, continuation)
                        continuation.invokeOnCancellation { generator.close() }
                        generator.loadLocalBotGuardPage()
                    }
                }
            }
    }
}

internal class BadBotGuardWebViewException(message: String) : Exception(message)
