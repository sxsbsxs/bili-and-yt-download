package com.sxsbsxs.biliandyt.security

import android.util.Log

/**
 * Redacts credentials before they reach Android's log buffer.
 * Callers must still avoid logging request/response bodies and raw headers.
 */
object SafeLog {
    private val rules = listOf(
        Regex("(?im)(cookie\\s*[:=]\\s*)[^\\r\\n]+"),
        Regex("(?im)(set-cookie\\s*[:=]\\s*)[^\\r\\n]+"),
        Regex("(?i)(authorization\\s*[:=]\\s*)(?:bearer\\s+)?[^\\s,]+"),
        Regex(
            "(?i)((?:access[_-]?token|refresh[_-]?token|token|sessdata|bili_jct|dedeuserid|" +
                "sid|hsid|ssid|apisid|sapisid|login_info|__secure-[a-z0-9_-]+)" +
                "\\s*[:=]\\s*)[^&;\\s,]+"
        ),
        Regex("(?i)((?:password|passwd|pwd)\\s*[:=]\\s*)[^&;\\s,]+")
    )

    fun redact(message: String): String = rules.fold(message) { text, regex ->
        regex.replace(text) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }
    }

    fun d(tag: String, message: String) = Log.d(tag, redact(message))
    fun i(tag: String, message: String) = Log.i(tag, redact(message))
    fun w(tag: String, message: String) = Log.w(tag, redact(message))
    fun e(tag: String, message: String, error: Throwable? = null) =
        Log.e(tag, redact(message), error?.let { RuntimeException(redact(it.message.orEmpty())) })
}
