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
                maxConcurrentConnections = 256,
                wifiOnly = true,
                downloadMode = YoutubeDownloadSettings.AUDIO_ONLY,
                container = "mkv",
                biliMp4Extension = "mkv",
                audioFormat = "opus",
                audioQuality = "256",
                writeSubtitles = true,
                subtitleLanguages = "all",
                proxy = "socks5://127.0.0.1:1080",
                restrictFilenames = true,
                fetchPotPolicy = "never",
                youtubeOutputTemplate = "%(uploader).30B_%(title).120B",
                useAria2c = true,
                deArrowEnabled = true,
                lyricsEnabled = true,
                lyricsLevel = "word",
                lyricsEmbed = false,
                lyricsSaveLrc = true,
                burnSubtitles = true,
                burnSubtitlePreset = "veryfast",
                commandTemplates = listOf(
                    YoutubeCommandTemplate("template-0001", "稳定网络", "--retries 20 --force-ipv4")
                ),
                selectedCommandTemplateId = "template-0001",
                autoPoTokenProvider = false
            )
        )

        val reopened = AppSettingsStore(context)
        assertEquals(ThemePreference.OLED, reopened.theme.first())
        assertEquals(5, reopened.maxConcurrentDownloads.first())
        assertEquals(256, reopened.youtubeSettings.first().maxConcurrentConnections)
        assertTrue(reopened.wifiOnly.first())
        assertEquals(YoutubeDownloadSettings.AUDIO_ONLY, reopened.youtubeSettings.first().downloadMode)
        assertEquals("mkv", reopened.youtubeSettings.first().container)
        assertEquals("mkv", reopened.youtubeSettings.first().biliMp4Extension)
        assertEquals("opus", reopened.youtubeSettings.first().audioFormat)
        assertEquals("all", reopened.youtubeSettings.first().subtitleLanguages)
        assertTrue(reopened.youtubeSettings.first().writeSubtitles)
        assertTrue(reopened.youtubeSettings.first().restrictFilenames)
        assertEquals("never", reopened.youtubeSettings.first().fetchPotPolicy)
        assertEquals("%(uploader).80B_%(title).150B", reopened.youtubeSettings.first().youtubeOutputTemplate)
        assertTrue(reopened.youtubeSettings.first().useAria2c)
        assertTrue(reopened.youtubeSettings.first().deArrowEnabled)
        assertTrue(reopened.youtubeSettings.first().lyricsEnabled)
        assertEquals("word", reopened.youtubeSettings.first().lyricsLevel)
        assertFalse(reopened.youtubeSettings.first().lyricsEmbed)
        assertTrue(reopened.youtubeSettings.first().lyricsSaveLrc)
        assertTrue(reopened.youtubeSettings.first().burnSubtitles)
        assertEquals("veryfast", reopened.youtubeSettings.first().burnSubtitlePreset)
        assertEquals("template-0001", reopened.youtubeSettings.first().commandTemplates.single().id)
        assertEquals("稳定网络", reopened.youtubeSettings.first().commandTemplates.single().name)
        assertEquals("template-0001", reopened.youtubeSettings.first().selectedCommandTemplateId)
        assertFalse(reopened.youtubeSettings.first().autoPoTokenProvider)

        reopened.setWifiOnly(false)
        assertFalse(reopened.wifiOnly.first())
    }

    @Test
    fun videoClipRangeAcceptsSecondsAndClockFormatsAndRejectsInvalidOrder() {
        assertEquals("90.5" to "00:02:00", YoutubeSettingsValidation.normalizeClipRange("90.5", "00:02:00"))
        assertEquals("" to "00:01:00", YoutubeSettingsValidation.normalizeClipRange("", "00:01:00"))
        assertEquals("00:01:00" to "", YoutubeSettingsValidation.normalizeClipRange("00:01:00", ""))
        assertTrue(runCatching {
            YoutubeSettingsValidation.normalizeClipRange("00:02:00", "00:01:00")
        }.isFailure)
        assertTrue(runCatching {
            YoutubeSettingsValidation.normalizeClipTime("not-a-time")
        }.isFailure)
    }

    @Test
    fun portableSettingsImportMapsSealAndYtdlnisAliasesAndRoundTrips() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)
        val imported = store.importSettingsJson(
            """{
                "settings": {
                    "concurrentFragments": 192,
                    "maxConcurrentDownloads": 4,
                    "onlyOnWifi": false,
                    "audioFormat": "opus",
                    "audioBitrate": "256",
                    "writeSubtitles": true,
                    "subtitleLanguages": "zh-Hans,en",
                    "embedMetadata": false,
                    "sponsorBlockEnabled": true,
                    "playerClient": "android",
                    "retryCount": 17,
                    "socketTimeout": 75
                }
            }"""
        )
        assertEquals(12, imported)
        val saved = store.youtubeSettings.first()
        assertEquals(192, saved.maxConcurrentConnections)
        assertEquals(4, saved.maxConcurrentDownloads)
        assertFalse(saved.wifiOnly)
        assertEquals("opus", saved.audioFormat)
        assertEquals("256", saved.audioQuality)
        assertTrue(saved.writeSubtitles)
        assertEquals("zh-Hans,en", saved.subtitleLanguages)
        assertFalse(saved.embedMetadata)
        assertTrue(saved.sponsorBlock)
        assertEquals("android", saved.playerClient)
        assertEquals(17, saved.retries)
        assertEquals(75, saved.socketTimeoutSeconds)

        val backup = store.exportSettingsJson()
        assertTrue(backup.contains("\"schemaVersion\": 1"))
        assertTrue(backup.contains("\"maxConcurrentConnections\": 192"))
        assertFalse(backup.contains("SAPISID"))
    }

    @Test
    fun importsActualYtdlnisSettingsBackupArray() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)
        val backup = """{
            "settings": [
                {"key":"concurrent_downloads","value":"4","type":"Integer"},
                {"key":"concurrent_fragments","value":"25","type":"Integer"},
                {"key":"metered_networks","value":"true","type":"Boolean"},
                {"key":"use_cookies","value":"false","type":"Boolean"},
                {"key":"force_ipv4","value":"true","type":"Boolean"},
                {"key":"proxy","value":"socks5://127.0.0.1:1080","type":"String"},
                {"key":"aria2","value":"true","type":"Boolean"},
                {"key":"retries","value":"17","type":"String"},
                {"key":"fragment_retries","value":"9","type":"String"},
                {"key":"embed_metadata","value":"false","type":"Boolean"},
                {"key":"use_sponsorblock","value":"true","type":"Boolean"},
                {"key":"file_name_template","value":"%(title).120B","type":"String"},
                {"key":"write_subtitles","value":"true","type":"Boolean"},
                {"key":"subs_lang","value":"en,zh-Hans","type":"String"}
            ]
        }"""
        val count = store.importSettingsJson(backup)
        assertEquals(14, count)
        val saved = store.youtubeSettings.first()
        assertEquals(4, saved.maxConcurrentDownloads)
        assertEquals(25, saved.maxConcurrentConnections)
        assertFalse(saved.wifiOnly)
        assertFalse(saved.useCookies)
        assertTrue(saved.forceIpv4)
        assertEquals("socks5://127.0.0.1:1080", saved.proxy)
        assertTrue(saved.useAria2c)
        assertEquals(17, saved.retries)
        assertEquals(9, saved.fragmentRetries)
        assertFalse(saved.embedMetadata)
        assertTrue(saved.sponsorBlock)
        assertEquals("%(title).150B", saved.youtubeOutputTemplate)
        assertTrue(saved.writeSubtitles)
        assertEquals("en,zh-Hans", saved.subtitleLanguages)
    }

    @Test
    fun importsSealStylePreferenceMap() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)
        // Simulate a previously persisted legacy shared template. A newly
        // imported Seal output_template must take precedence over this value.
        store.setYoutubeSettings(
            YoutubeDownloadSettings(youtubeOutputTemplate = "%(uploader).80B_%(title).150B")
        )
        store.importSettingsJson(
            """{
                "settings": {
                    "concurrent_fragments": 16,
                    "extract_audio": true,
                    "create_thumbnail": true,
                    "aria2c": true,
                    "rate_limit": true,
                    "max_rate": "2M",
                    "proxy": true,
                    "proxy_url": "https://127.0.0.1:8443",
                    "cookies": false,
                    "force_ipv4": true,
                    "embed_metadata": false,
                    "embed_subtitle": true,
                    "keep_subtitle": true,
                    "subtitle": true,
                    "sub_lang": "en,zh-Hans",
                    "auto_subtitle": true,
                    "output_template": "%(title).140B",
                    "download_archive": true,
                    "restrict_filenames": true,
                    "sponsorblock": true,
                    "merge_to_mkv": true
                }
            }"""
        )
        val saved = store.youtubeSettings.first()
        assertEquals(16, saved.maxConcurrentConnections)
        assertEquals(YoutubeDownloadSettings.AUDIO_ONLY, saved.downloadMode)
        assertTrue(saved.writeThumbnail)
        assertTrue(saved.useAria2c)
        assertEquals("2M", saved.rateLimit)
        assertEquals("https://127.0.0.1:8443", saved.proxy)
        assertFalse(saved.useCookies)
        assertTrue(saved.forceIpv4)
        assertFalse(saved.embedMetadata)
        assertTrue(saved.embedSubtitles)
        assertTrue(saved.keepSubtitleFiles)
        assertTrue(saved.writeSubtitles)
        assertEquals("en,zh-Hans", saved.subtitleLanguages)
        assertTrue(saved.writeAutoSubtitles)
        assertEquals("%(title).150B", saved.youtubeOutputTemplate)
        assertTrue(saved.downloadArchive)
        assertTrue(saved.restrictFilenames)
        assertTrue(saved.sponsorBlock)
        assertEquals("mkv", saved.container)
    }

    @Test
    fun portableBackupDoesNotExportStoredPoTokens() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)
        store.setYoutubeSettings(
            YoutubeDownloadSettings(
                playerClientProfiles = listOf(
                    YoutubePlayerClientProfile(
                        id = "profile-web-001",
                        playerClient = "web",
                        poTokens = listOf(YoutubePoTokenEntry("gvs", "secret-gvs-token-123"))
                    )
                ),
                extractorArgs = "youtube:po_token=web.gvs+secret-inline-token"
            )
        )
        val backup = store.exportSettingsJson()
        assertFalse(backup.contains("secret-gvs-token-123"))
        assertFalse(backup.contains("secret-inline-token"))
        assertTrue(backup.contains("[REDACTED]"))
    }

    @Test
    fun connectionLimitIsClampedToTheSupportedRange() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)
        store.setYoutubeSettings(YoutubeDownloadSettings(maxConcurrentConnections = 999))
        assertEquals(256, store.youtubeSettings.first().maxConcurrentConnections)
    }

    @Test
    fun expandedDownloadPreferencesPersistAndNormalize() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)
        store.setYoutubeSettings(
            YoutubeDownloadSettings(
                retries = 140,
                fragmentRetries = 7,
                socketTimeoutSeconds = 999,
                rateLimit = "2M",
                bufferSize = "16M",
                forceIpv4 = true,
                embedMetadata = false,
                writeDescription = true,
                writeAutoSubtitles = true,
                subtitleAutoLanguages = "zh-Hans,en",
                playerClient = "android",
                biliRetryCount = 30,
                biliDownloadCover = true,
                biliDownloadDanmaku = true,
                biliDownloadSubtitles = true,
                biliMixedNameTemplate = "{视频标题}-{视频ID}",
                notifyOnCompletion = false,
                cleanupPartialFiles = true,
                embedSubtitles = false,
                writeThumbnail = true,
                embedChapters = false,
                mtime = true
            )
        )
        val saved = store.youtubeSettings.first()
        assertEquals(100, saved.retries)
        assertEquals(7, saved.fragmentRetries)
        assertEquals(300, saved.socketTimeoutSeconds)
        assertEquals("2M", saved.rateLimit)
        assertEquals("16M", saved.bufferSize)
        assertTrue(saved.forceIpv4)
        assertFalse(saved.embedMetadata)
        assertTrue(saved.writeDescription)
        assertTrue(saved.writeAutoSubtitles)
        assertEquals("zh-Hans,en", saved.subtitleAutoLanguages)
        assertEquals("android", saved.playerClient)
        assertEquals(20, saved.biliRetryCount)
        assertTrue(saved.biliDownloadCover)
        assertTrue(saved.biliDownloadDanmaku)
        assertTrue(saved.biliDownloadSubtitles)
        assertEquals("{视频标题}-{视频ID}", saved.biliMixedNameTemplate)
        assertFalse(saved.notifyOnCompletion)
        assertTrue(saved.cleanupPartialFiles)
        assertFalse(saved.embedSubtitles)
        assertTrue(saved.writeThumbnail)
        assertFalse(saved.embedChapters)
        assertTrue(saved.mtime)
    }

    @Test
    fun playerClientProfilesPersistAndNormalize() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AppSettingsStore(context)
        val profile = YoutubePlayerClientProfile(
            id = "profile-web-001",
            playerClient = "web",
            poTokens = listOf(YoutubePoTokenEntry("gvs", "gvs-token-value-123")),
            enabled = true,
            useOnlyPoToken = false,
            urlRegex = listOf("https://www\\.youtube\\.com/watch\\?v=.*")
        )
        store.setYoutubeSettings(YoutubeDownloadSettings(playerClientProfiles = listOf(profile)))
        val saved = store.youtubeSettings.first().playerClientProfiles.single()
        assertEquals(profile, saved)

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.normalizePlayerClientProfiles(
                listOf(profile.copy(poTokens = listOf(YoutubePoTokenEntry("unknown", "gvs-token-value-123"))))
            )
        }
        Unit
    }

    @Test
    fun invalidTransferValuesAreRejected() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.normalizeRate("2M;touch")
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.normalizeBuffer("-1M")
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.normalizeSubtitleLanguages("zh-Hans --exec")
        }
    }

    @Test
    fun youtubeOutputTemplatesRejectPathTraversalAndInvalidPoTokenPolicies() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.normalizeYoutubeOutputTemplate("../outside/%(title)s")
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.normalizeFetchPotPolicy("execute")
        }
    }

    @Test
    fun lyricsAndBurnSubtitleSettingsNormalizeUnknownValues() {
        assertEquals("line", YoutubeSettingsValidation.normalizeLyricsLevel("invalid"))
        assertEquals("fast", YoutubeSettingsValidation.normalizeBurnSubtitlePreset("invalid"))
        assertEquals("lrclib|netease", YoutubeSettingsValidation.normalizeLyricsOrder("lrclib|unsupported|netease"))
    }

    @Test
    fun commandTemplateArgumentsUseSafeAllowlist() {
        assertEquals(
            listOf("--retries", "20", "--force-ipv4"),
            YoutubeSettingsValidation.parseCommandTemplateArguments("--retries 20 --force-ipv4")
        )
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.parseCommandTemplateArguments("--exec echo")
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.parseCommandTemplateArguments("--plugin-dirs /tmp")
        }
    }

    @Test
    fun invalidProxySchemesAreRejected() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YoutubeSettingsValidation.normalizeProxy("file:///tmp/cookies")
        }
    }
}
