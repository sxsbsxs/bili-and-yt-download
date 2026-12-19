package com.sxsbsxs.biliandyt.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppSettingsStoreTest {
    @Test
    fun youtubePreferencesPersistAndClampValues() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)

        store.setTheme(ThemePreference.OLED)
        store.setMaxConcurrentDownloads(99)
        store.setWifiOnly(true)
        store.setYoutubeSettings(
            YoutubeDownloadSettings(
                maxConcurrentDownloads = 5,
                wifiOnly = true,
                downloadMode = YoutubeDownloadSettings.AUDIO_ONLY,
                container = "mkv",
                audioFormat = "opus",
                audioQuality = "256",
                writeSubtitles = true,
                subtitleLanguages = "zh-Hans,en",
                proxy = "socks5://127.0.0.1:1080",
                restrictFilenames = true
            )
        )

        val reopened = AppSettingsStore(context)
        assertEquals(ThemePreference.OLED, reopened.theme.first())
        assertEquals(5, reopened.maxConcurrentDownloads.first())
        assertTrue(reopened.wifiOnly.first())
        assertEquals(YoutubeDownloadSettings.AUDIO_ONLY, reopened.youtubeSettings.first().downloadMode)
        assertEquals("mkv", reopened.youtubeSettings.first().container)
        assertEquals("opus", reopened.youtubeSettings.first().audioFormat)
        assertEquals("zh-Hans,en", reopened.youtubeSettings.first().subtitleLanguages)
        assertTrue(reopened.youtubeSettings.first().writeSubtitles)
        assertTrue(reopened.youtubeSettings.first().restrictFilenames)

        reopened.setWifiOnly(false)
        assertFalse(reopened.wifiOnly.first())
    }

    @Test
    fun invalidProxySchemesAreRejected() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.normalizeProxy("file:///tmp/cookies")
        }
    }
}
