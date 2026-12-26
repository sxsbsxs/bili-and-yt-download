package com.sxsbsxs.biliandyt.engine.ytdlp

import android.os.Build
import java.util.concurrent.TimeUnit

/** Waits for a child process without requiring API 26. */
internal fun Process.awaitExitCompat(timeoutSeconds: Long): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        return waitFor(timeoutSeconds, TimeUnit.SECONDS)
    }
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
        try {
            exitValue()
            return true
        } catch (_: IllegalThreadStateException) {
            Thread.sleep(50L)
        }
    }
    return false
}

/** Terminates a child process on every supported API level. */
internal fun Process.destroyCompat(force: Boolean) {
    if (force && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        destroyForcibly()
    } else {
        destroy()
    }
}
