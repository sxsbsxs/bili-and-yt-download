package com.sxsbsxs.biliandyt.engine.ytdlp.potoken

import android.util.Log
import android.webkit.CookieManager
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * One BotGuard WebView shared by everything that needs web poTokens (NewPipe extractor and the yt-dlp plugin server),
 * recreated when it expires or breaks.
 */
object WebPoTokenMinter {
    private const val TAG = "WebPoTokenMinter"
    @Volatile private var applicationContext: Context? = null

    fun initialize(context: Context) {
        applicationContext = context.applicationContext
    }
    private const val INIT_TIMEOUT_MS = 30_000L
    private const val MINT_TIMEOUT_MS = 15_000L

    val supportsWebView by lazy { runCatching { CookieManager.getInstance() }.isSuccess }

    private val mutex = Mutex()
    private var generator: PoTokenWebView? = null

    data class MintedToken(val poToken: String, val expiresAtEpochSeconds: Long)

    /**
     * Mints a poToken bound to [identifier] (visitor data, data sync id or video id).
     * Retries once on a fresh WebView if the current one fails, since WebView content can be lost in the background.
     */
    suspend fun mint(identifier: String): MintedToken {
        if (!supportsWebView) throw PoTokenException("WebView is not available on this device")

        val (current, isNew) = getGenerator(broken = null)
        return try {
            mintWith(current, identifier)
        } catch (e: Exception) {
            if (isNew || e is BadWebViewException || (e is CancellationException && e !is TimeoutCancellationException)) throw e
            Log.e(TAG, "Failed to obtain poToken, retrying with a new WebView", e)
            mintWith(getGenerator(broken = current).first, identifier)
        }
    }

    private suspend fun mintWith(gen: PoTokenWebView, identifier: String): MintedToken {
        val token = withTimeout(MINT_TIMEOUT_MS) { gen.generatePoToken(identifier) }
        return MintedToken(token, gen.expirationInstantMillis / 1000L)
    }

    /** @return the shared generator and whether it was just created */
    private suspend fun getGenerator(broken: PoTokenWebView?): Pair<PoTokenWebView, Boolean> = mutex.withLock {
        generator?.let { current ->
            if (current !== broken && !current.isExpired()) return@withLock current to false
            withContext(Dispatchers.Main) { current.close() }
        }
        generator = null
        val context = applicationContext
            ?: throw PoTokenException("PO Token generator was not initialized with an application context")
        val fresh = withTimeout(INIT_TIMEOUT_MS) { PoTokenWebView.getNewPoTokenGenerator(context) }
        generator = fresh
        fresh to true
    }
}
