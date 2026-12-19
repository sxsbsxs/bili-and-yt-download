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
    fun preferencesPersistAndClampConcurrentDownloadLimit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)

        store.setTheme(ThemePreference.OLED)
        store.setMaxConcurrentDownloads(99)
        store.setWifiOnly(true)

        val reopened = AppSettingsStore(context)
        assertEquals(ThemePreference.OLED, reopened.theme.first())
        assertEquals(8, reopened.maxConcurrentDownloads.first())
        assertTrue(reopened.wifiOnly.first())

        reopened.setWifiOnly(false)
        assertFalse(reopened.wifiOnly.first())
    }
}
