package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import android.util.Log
import com.chaquo.python.Python
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * Key-protected IPv4 loopback bridge between yt-dlp's plugin provider and
 * the in-app BotGuard WebView. The listener exists only while YT work leases
 * are active and never binds to a LAN interface.
 */
internal object YtdlpPoTokenServer {
    private const val TAG = "YtdlpPoTokenServer"
    private const val MAX_LINE = 8 * 1024
    private const val MAX_BODY = 64 * 1024
    private const val PORT_ENV = "BILIANDYT_POT_PORT"
    private const val KEY_ENV = "BILIANDYT_POT_KEY"
    private val lock = Any()
    private val executor = Executors.newCachedThreadPool()
    private var serverSocket: ServerSocket? = null
    private var secret = ""
    private var leaseCount = 0
    private var applicationContext: Context? = null

    class Lease internal constructor(private val python: Python) : AutoCloseable {
        private val released = AtomicBoolean(false)
        override fun close() {
            if (released.compareAndSet(false, true)) YtdlpPoTokenServer.release(python)
        }
    }

    fun acquire(context: Context, python: Python): Lease {
        synchronized(lock) {
            ensureStarted(context.applicationContext)
            leaseCount += 1
            try {
                val activeSocket = requireNotNull(serverSocket) {
                    "PO Token local server is not running."
                }
                val osModule = requireNotNull(python.getModule("os")) {
                    "Chaquopy could not load the os module."
                }
                val environment = requireNotNull(osModule.get("environ")) {
                    "Chaquopy os.environ is unavailable."
                }
                environment.callAttr("__setitem__", PORT_ENV, activeSocket.getLocalPort().toString())
                environment.callAttr("__setitem__", KEY_ENV, secret)
            } catch (failure: Exception) {
                leaseCount = (leaseCount - 1).coerceAtLeast(0)
                if (leaseCount == 0) stopLocked()
                throw IllegalStateException("Could not configure yt-dlp automatic PO Token provider.", failure)
            }
        }
        return Lease(python)
    }

    private fun ensureStarted(context: Context) {
        if (serverSocket?.isClosed == false) return
        applicationContext = context
        secret = UUID.randomUUID().toString().replace("-", "")
        val socket = ServerSocket(0, 50, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
        serverSocket = socket
        thread(isDaemon = true, name = TAG) {
            while (!socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: IOException) {
                    break
                }
                executor.execute { handle(client) }
            }
        }
    }

    private fun release(python: Python) {
        var shouldStop = false
        synchronized(lock) {
            leaseCount = (leaseCount - 1).coerceAtLeast(0)
            if (leaseCount == 0) {
                runCatching {
                    val osModule = requireNotNull(python.getModule("os")) {
                        "Chaquopy could not load the os module."
                    }
                    val environment = requireNotNull(osModule.get("environ")) {
                        "Chaquopy os.environ is unavailable."
                    }
                    environment.callAttr("pop", PORT_ENV, "")
                    environment.callAttr("pop", KEY_ENV, "")
                }
                stopLocked()
                shouldStop = true
            }
        }
        if (shouldStop) {
            runCatching { runBlocking(Dispatchers.IO) { YtdlpWebPoTokenMinter.close() } }
        }
    }

    private fun stopLocked() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        secret = ""
        applicationContext = null
    }

    private fun handle(client: Socket) = client.use { socket ->
        val (status, body) = try {
            socket.soTimeout = 125_000
            respond(socket.getInputStream())
        } catch (failure: Exception) {
            Log.w(TAG, "Invalid PO Token request: ${failure.message}")
            400 to error("Bad request: ${failure.message?.take(200).orEmpty()}")
        }
        runCatching {
            val bytes = body.toString().toByteArray(Charsets.UTF_8)
            val reason = when (status) {
                200 -> "OK"
                403 -> "Forbidden"
                404 -> "Not Found"
                else -> "Error"
            }
            val header = "HTTP/1.1 $status $reason\r\n" +
                "Content-Type: application/json\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n\r\n"
            socket.getOutputStream().apply {
                write(header.toByteArray(Charsets.UTF_8))
                write(bytes)
                flush()
            }
        }
    }

    private fun respond(input: InputStream): Pair<Int, JSONObject> {
        val requestLine = readLine(input)
        val headers = generateSequence { readLine(input).takeIf(String::isNotEmpty) }
            .take(100)
            .associate { it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim() }

        if (!requestLine.startsWith("POST /get_pot ")) return 404 to error("Not found")
        val length = headers["content-length"]?.toIntOrNull()
        if (length == null || length !in 1..MAX_BODY) return 400 to error("Invalid Content-Length")

        val raw = ByteArray(length).also { DataInputStream(input).readFully(it) }
        val json = JSONObject(String(raw, Charsets.UTF_8))
        val suppliedKey = json.optString("key")
        val activeState = synchronized(lock) {
            val activeContext = applicationContext
                ?: return 503 to error("PO Token provider is not active")
            secret to activeContext
        }
        val expectedKey = activeState.first
        val context = activeState.second
        if (!MessageDigest.isEqual(
                suppliedKey.toByteArray(Charsets.UTF_8),
                expectedKey.toByteArray(Charsets.UTF_8)
            )
        ) {
            return 403 to error("Invalid key")
        }
        val contentBinding = json.optString("content_binding")
        if (contentBinding.isBlank() || contentBinding.length > 32_768) {
            return 400 to error("Missing or oversized content_binding")
        }

        return try {
            val token = runBlocking(Dispatchers.IO) {
                YtdlpWebPoTokenMinter.mint(context, contentBinding)
            }
            200 to JSONObject()
                .put("po_token", token.value)
                .put("expires_at", token.expiresAtEpochSeconds)
        } catch (failure: Exception) {
            Log.e(TAG, "BotGuard could not mint a PO Token.", failure)
            500 to error("BotGuard could not mint a PO Token: ${failure.message?.take(250).orEmpty()}")
        }
    }

    private fun readLine(input: InputStream): String {
        val output = ByteArrayOutputStream()
        while (true) {
            val value = input.read()
            if (value == -1 || value == '\n'.code) break
            if (value != '\r'.code) output.write(value)
            if (output.size() > MAX_LINE) throw IOException("HTTP line too long")
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun error(message: String) = JSONObject().put("error", message)
}
