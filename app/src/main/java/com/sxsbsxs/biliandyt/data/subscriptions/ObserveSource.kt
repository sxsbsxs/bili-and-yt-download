package com.sxsbsxs.biliandyt.data.subscriptions

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ObserveSource(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String = "",
    val enabled: Boolean = true,
    val autoDownload: Boolean = false,
    val audioOnly: Boolean = false,
    val knownIds: List<String> = emptyList(),
    val lastCheckedAt: Long? = null,
    val lastNewCount: Int = 0
)

object ObserveSourceLogic {
    fun findNewIds(knownIds: Collection<String>, currentIds: List<String>): List<String> {
        val known = knownIds.toHashSet()
        val seen = mutableSetOf<String>()
        return currentIds.filter { it.isNotBlank() && it !in known && seen.add(it) }
    }

    fun mergeKnownIds(knownIds: Collection<String>, currentIds: List<String>, limit: Int = 500): List<String> {
        val merged = LinkedHashSet<String>()
        currentIds.filter(String::isNotBlank).forEach { merged.add(it) }
        knownIds.filter(String::isNotBlank).forEach { merged.add(it) }
        return merged.take(limit).toList()
    }
}

class ObserveSourceStore(context: Context) {
    private val appContext = context.applicationContext
    private val file: File get() = File(appContext.filesDir, FILE_NAME)
    private val lock = Any()

    fun load(): List<ObserveSource> = synchronized(lock) {
        if (!file.exists()) return@synchronized emptyList()
        runCatching {
            val array = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    if (url.isBlank()) continue
                    val idsArray = obj.optJSONArray("knownIds")
                    val ids = buildList<String> {
                        if (idsArray != null) {
                            for (j in 0 until idsArray.length()) {
                                idsArray.optString(j).takeIf(String::isNotBlank)?.let(::add)
                            }
                        }
                    }
                    add(
                        ObserveSource(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            url = url,
                            title = obj.optString("title"),
                            enabled = obj.optBoolean("enabled", true),
                            autoDownload = obj.optBoolean("autoDownload", false),
                            audioOnly = obj.optBoolean("audioOnly", false),
                            knownIds = ids,
                            lastCheckedAt = if (obj.has("lastCheckedAt") && !obj.isNull("lastCheckedAt"))
                                obj.optLong("lastCheckedAt") else null,
                            lastNewCount = obj.optInt("lastNewCount", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(items: List<ObserveSource>) = synchronized(lock) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("url", item.url)
                put("title", item.title)
                put("enabled", item.enabled)
                put("autoDownload", item.autoDownload)
                put("audioOnly", item.audioOnly)
                put("knownIds", JSONArray(item.knownIds))
                if (item.lastCheckedAt != null) put("lastCheckedAt", item.lastCheckedAt) else put("lastCheckedAt", JSONObject.NULL)
                put("lastNewCount", item.lastNewCount)
            })
        }
        val tmp = File(file.parentFile, "$FILE_NAME.tmp")
        tmp.writeText(array.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(array.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun update(transform: (List<ObserveSource>) -> List<ObserveSource>): List<ObserveSource> =
        synchronized(lock) {
            val next = transform(load())
            save(next)
            next
        }

    private companion object {
        const val FILE_NAME = "observe_sources.json"
    }
}
