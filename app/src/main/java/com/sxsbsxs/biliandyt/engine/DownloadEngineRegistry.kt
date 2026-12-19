package com.sxsbsxs.biliandyt.engine

import com.sxsbsxs.biliandyt.data.model.EngineType
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-local engine registry. Application startup must register concrete engines before
 * WorkManager executes a task. The registry deliberately does not invent a fallback engine.
 */
object DownloadEngineRegistry {
    private val engines = ConcurrentHashMap<EngineType, DownloadEngine>()

    fun register(engine: DownloadEngine) {
        engines[engine.engineType] = engine
    }

    fun unregister(type: EngineType) {
        engines.remove(type)
    }

    fun get(type: EngineType): DownloadEngine? = engines[type]

    fun clearForTests() {
        engines.clear()
    }
}
