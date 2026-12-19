package com.sxsbsxs.biliandyt.engine.ytdlp.potoken

import android.util.Log
import com.chaquo.python.Python
import kotlinx.coroutines.runBlocking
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
import kotlin.concurrent.thread

/** Loopback bridge used by the bundled yt-dlp PO Token provider plugin. */
object WebPoTokenServer {
    private const val TAG = "WebPoTokenServer"
    private const val MAX_LINE = 8 * 1024
    private const val MAX_BODY = 64 * 1024
    private val key = UUID.randomUUID().toString().replace("-", "")
    private val executor = Executors.newCachedThreadPool()

    @Volatile private var serverSocket: ServerSocket? = null

    fun environment(): Map<String, String> {
        val socket = serverSocket?.takeIf { !it.isClosed } ?: return emptyMap()
        return mapOf("YTDLNIS_POT_PORT" to socket.localPort.toString(), "YTDLNIS_POT_KEY" to key)
    }

    fun exposeToPython(python: Python) {
        val variables = environment()
        if (variables.isEmpty()) return
        val environ = python.getModule("os").get("environ") ?: return
        variables.forEach { (name, value) -> environ.callAttr("__setitem__", name, value) }
    }

    @Synchronized
    fun start() {
        if (serverSocket?.isClosed == false) return
        val socket = try {
            ServerSocket(0, 50, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
        } catch (error: IOException) {
            Log.e(TAG, "Unable to open loopback PO Token server", error)
            return
        }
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

    @Synchronized
    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun handle(client: Socket) = client.use { socket ->
        val (status, body) = try {
            socket.soTimeout = 120_000
            respond(socket.getInputStream())
        } catch (error: Exception) {
            400 to JSONObject().put("error", error.message ?: "Invalid request")
        }
        runCatching {
            val bytes = body.toString().toByteArray(Charsets.UTF_8)
            val reason = if (status == 200) "OK" else "Error"
            val header = "HTTP/1.1 $status $reason\r\n" +
                "Content-Type: application/json; charset=utf-8\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n\r\n"
            socket.getOutputStream().apply {
                write(header.toByteArray(Charsets.US_ASCII))
                write(bytes)
                flush()
            }
        }
    }

    private fun respond(input: InputStream): Pair<Int, JSONObject> {
        val requestLine = readLine(input)
        val headers = linkedMapOf<String, String>()
        var headerCount = 0
        while (headerCount++ < 100) {
            val line = readLine(input)
            if (line.isEmpty()) break
            val name = line.substringBefore(':').trim().lowercase()
            val value = line.substringAfter(':', "").trim()
            if (name.isNotBlank()) headers[name] = value
        }
        if (!requestLine.startsWith("POST /get_pot ")) {
            return 404 to JSONObject().put("error", "Not found")
        }
        val length = headers["content-length"]?.toIntOrNull()
        if (length == null || length !in 1..MAX_BODY) {
            return 400 to JSONObject().put("error", "Invalid Content-Length")
        }
        val raw = ByteArray(length).also { DataInputStream(input).readFully(it) }
        val request = JSONObject(String(raw, Charsets.UTF_8))
        val providedKey = request.optString("key")
        if (!MessageDigest.isEqual(providedKey.toByteArray(), key.toByteArray())) {
            return 403 to JSONObject().put("error", "Invalid key")
        }
        val binding = request.optString("content_binding")
        if (binding.isBlank()) return 400 to JSONObject().put("error", "Missing content binding")

        return try {
            val minted = runBlocking { WebPoTokenMinter.mint(binding) }
            200 to JSONObject()
                .put("po_token", minted.poToken)
                .put("expires_at", minted.expiresAtEpochSeconds)
        } catch (error: Exception) {
            Log.e(TAG, "PO Token generation failed: ${error.javaClass.simpleName}")
            500 to JSONObject().put("error", "PO Token generation failed: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun readLine(input: InputStream): String {
        val output = ByteArrayOutputStream()
        while (true) {
            val byte = input.read()
            if (byte == -1 || byte == '\n'.code) break
            if (byte != '\r'.code) output.write(byte)
            if (output.size() > MAX_LINE) throw IOException("HTTP header line is too long")
        }
        return output.toString(Charsets.UTF_8.name())
    }
}
