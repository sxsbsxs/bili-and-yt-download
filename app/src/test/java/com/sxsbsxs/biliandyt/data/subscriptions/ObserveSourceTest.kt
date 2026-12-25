package com.sxsbsxs.biliandyt.data.subscriptions

import androidx.test.core.app.ApplicationProvider
import com.sxsbsxs.biliandyt.data.settings.YoutubeSettingsValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ObserveSourceTest {

    @Test
    fun findNewIdsFiltersKnownAndDeduplicatesPreservingOrder() {
        val result = ObserveSourceLogic.findNewIds(listOf("a", "b"), listOf("b", "c", "c", "d", ""))
        assertEquals(listOf("c", "d"), result)
    }

    @Test
    fun mergeKnownIdsKeepsLatestFirstAndBoundsHistory() {
        val merged = ObserveSourceLogic.mergeKnownIds(listOf("old1", "old2"), listOf("new1", "new2", "old1"), limit = 3)
        assertEquals(listOf("new1", "new2", "old1"), merged)
    }

    @Test
    fun storeRoundTripsAndHandlesCorruptedJson() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val store = ObserveSourceStore(context)
        val original = listOf(
            ObserveSource(
                id = "source-1",
                url = "https://www.youtube.com/@test/videos",
                title = "测试频道",
                enabled = false,
                autoDownload = true,
                audioOnly = true,
                knownIds = listOf("v1", "v2"),
                lastCheckedAt = 123456L,
                lastNewCount = 3
            )
        )
        store.save(original)
        assertEquals(original, store.load())

        java.io.File(context.filesDir, "observe_sources.json").writeText("{ not-json", Charsets.UTF_8)
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun builtInTemplatePresetsPassValidation() {
        val presets = listOf(
            "--retries 30 --fragment-retries 30 --socket-timeout 60",
            "--format-sort res,fps",
            "--format-sort size,br",
            "--embed-metadata --embed-thumbnail --embed-subs --embed-chapters"
        )
        presets.forEach { arguments ->
            val normalized = YoutubeSettingsValidation.parseCommandTemplateArguments(arguments)
            assertEquals(arguments, normalized.joinToString(" "))
        }
    }
}
