package com.sxsbsxs.biliandyt.engine.ytdlp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Limits active yt-dlp tasks in this app process. The limit is read from persistent settings
 * when each worker starts; lowering the limit never interrupts already-running downloads.
 */
object YtDlpConcurrencyGate {
    private val mutex = Mutex()
    private val changed = MutableStateFlow(0L)
    private var activeTasks = 0

    suspend fun <T> withPermit(limit: Int, block: suspend () -> T): T {
        val safeLimit = limit.coerceIn(1, 8)
        while (true) {
            val observedGeneration = changed.value
            val acquired = mutex.withLock {
                if (activeTasks < safeLimit) {
                    activeTasks += 1
                    true
                } else {
                    false
                }
            }
            if (acquired) break
            changed.first { it != observedGeneration }
        }

        try {
            return block()
        } finally {
            mutex.withLock {
                activeTasks = (activeTasks - 1).coerceAtLeast(0)
                changed.value += 1
            }
        }
    }
}
