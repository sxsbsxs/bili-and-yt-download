package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import com.sxsbsxs.biliandyt.data.settings.YoutubePlayerClientProfile
import com.sxsbsxs.biliandyt.data.settings.YoutubePoTokenEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class YtDlpProbeOptionsTest {
    @Test
    fun playlistOptionsUseFlatLazyExtractionAndBoundTheFirstPage() {
        val options = YtDlpProbeOptions.build(
            settings = YoutubeDownloadSettings(),
            pluginDirectories = listOf("/private/plugin-root"),
            url = "https://soundcloud.com/artist/sets/test",
            playlist = true
        )
        assertEquals(false, options["noplaylist"])
        assertEquals("in_playlist", options["extract_flat"])
        assertEquals(true, options["lazy_playlist"])
        assertEquals("1:500", options["playlist_items"])
        assertEquals(listOf("/private/plugin-root"), options["plugin_dirs"])
        val compatibility = options["compat_opts"] as List<*>
        assertTrue("manifest-filesize-approx" in compatibility)
        assertFalse("no-youtube-unavailable-videos" in compatibility)
    }

    @Test
    fun disableFlatPlaylistResolvesEntriesWithoutLazyExtraction() {
        val options = YtDlpProbeOptions.build(
            settings = YoutubeDownloadSettings(disableFlatPlaylist = true),
            pluginDirectories = emptyList(),
            url = "https://soundcloud.com/artist/sets/test",
            playlist = true
        )
        assertEquals(false, options["noplaylist"])
        assertEquals(false, options["extract_flat"])
        assertEquals(false, options["lazy_playlist"])
        assertEquals("1:500", options["playlist_items"])
    }

    @Test
    fun defaultYoutubePlayerClientIncludesWebSafariFallback() {
        val options = YtDlpProbeOptions.build(
            settings = YoutubeDownloadSettings(),
            pluginDirectories = emptyList(),
            url = "https://www.youtube.com/watch?v=abcdefghijk",
            playlist = false
        )

        val extractorArgs = options["extractor_args"] as Map<*, *>
        val youtube = extractorArgs["youtube"] as Map<*, *>
        assertEquals(listOf("web_safari", "web", "android", "mweb", "ios"), youtube["player_client"])
    }

    @Test
    fun automaticPlayerClientsAvoidTheMissingPlayerUrlTvPath() {
        val youtube = YtDlpProbeOptions.buildExtractorArgs(
            YoutubeDownloadSettings(),
            "https://www.youtube.com/watch?v=abcdefghijk"
        )["youtube"] as Map<*, *>
        val clients = youtube["player_client"] as List<*>
        assertEquals(listOf("web_safari", "web", "android", "mweb", "ios"), clients)
        assertFalse("default" in clients)
        assertFalse("tv" in clients)
    }

    @Test
    fun customExtractorArgsCannotReintroduceBrokenTvClients() {
        val youtube = YtDlpProbeOptions.buildExtractorArgs(
            YoutubeDownloadSettings(extractorArgs = "youtube:player_client=tv,web"),
            "https://www.youtube.com/watch?v=abcdefghijk"
        )["youtube"] as Map<*, *>
        assertEquals(listOf("web"), youtube["player_client"])
    }

    @Test
    fun urlMatchedPlayerClientProfilesAddClientsAndPoTokensOnlyToMatchingVideos() {
        val settings = YoutubeDownloadSettings(
            playerClientProfiles = listOf(
                YoutubePlayerClientProfile(
                    id = "profile-web-001",
                    playerClient = "web",
                    poTokens = listOf(YoutubePoTokenEntry("gvs", "gvs-token-value-123")),
                    urlRegex = listOf("youtube\\.com/watch")
                ),
                YoutubePlayerClientProfile(
                    id = "profile-only-02",
                    playerClient = "ios",
                    poTokens = listOf(YoutubePoTokenEntry("player", "player-token-value-456")),
                    useOnlyPoToken = true,
                    urlRegex = listOf(".*youtube\\.com/shorts/.*")
                )
            )
        )
        val watch = YtDlpProbeOptions.buildExtractorArgs(settings, "https://www.youtube.com/watch?v=abcdefghijk")
        val watchArgs = watch["youtube"] as Map<*, *>
        assertEquals(listOf("web_safari", "web", "android", "mweb", "ios"), watchArgs["player_client"])
        assertEquals(listOf("web.gvs+gvs-token-value-123"), watchArgs["po_token"])

        val shorts = YtDlpProbeOptions.buildExtractorArgs(settings, "https://www.youtube.com/shorts/abcdefghijk")
        val shortsArgs = shorts["youtube"] as Map<*, *>
        assertEquals(listOf("web_safari", "web", "android", "mweb", "ios"), shortsArgs["player_client"])
        assertEquals(
            listOf("ios.player+player-token-value-456"),
            shortsArgs["po_token"]
        )
    }

    @Test
    fun disabledCookieSettingDoesNotSuppressSeparatePoTokens() {
        val settings = YoutubeDownloadSettings(
            useCookies = false,
            playerClientProfiles = listOf(
                YoutubePlayerClientProfile(
                    id = "profile-web-001",
                    playerClient = "web",
                    poTokens = listOf(YoutubePoTokenEntry("gvs", "gvs-token-value-123"))
                )
            )
        )
        val youtube = YtDlpProbeOptions.buildExtractorArgs(
            settings,
            "https://www.youtube.com/watch?v=abcdefghijk"
        )["youtube"] as Map<*, *>
        assertEquals(listOf("web.gvs+gvs-token-value-123"), youtube["po_token"])
        assertEquals(listOf("web_safari", "web", "android", "mweb", "ios"), youtube["player_client"])
    }

    @Test
    fun youtubeProbeUsesTheBundledQuickJsRuntimeWhenProvided() {
        val options = YtDlpProbeOptions.build(
            settings = YoutubeDownloadSettings(),
            pluginDirectories = emptyList(),
            url = "https://www.youtube.com/watch?v=abcdefghijk",
            playlist = false,
            quickJsPath = "/data/app/lib/libqjs.so"
        )

        assertEquals(
            mapOf("quickjs" to mapOf("path" to "/data/app/lib/libqjs.so")),
            options["js_runtimes"]
        )
    }

    @Test
    fun genericExtractorArgsArePreservedWithoutYoutubePlayerSettings() {
        val options = YtDlpProbeOptions.build(
            settings = YoutubeDownloadSettings(
                playerClient = "android",
                fetchPotPolicy = "always",
                extractorArgs = "soundcloud:formats=progressive;youtube:player_skip=webpage,configs"
            ),
            pluginDirectories = emptyList(),
            url = "https://soundcloud.com/artist/track",
            playlist = false
        )
        val extractorArgs = options["extractor_args"] as Map<*, *>
        val soundcloud = extractorArgs["soundcloud"] as Map<*, *>
        assertEquals(listOf("progressive"), soundcloud["formats"])
        assertFalse(extractorArgs.containsKey("youtube"))
    }

    @Test
    fun youtubeExtractorArgsPreserveCommaSeparatedValues() {
        val options = YtDlpProbeOptions.build(
            settings = YoutubeDownloadSettings(
                playerClient = "android",
                fetchPotPolicy = "always",
                extractorArgs = "youtube:player_skip=webpage,configs;youtube:lang=en"
            ),
            pluginDirectories = emptyList(),
            url = "https://www.youtube.com/watch?v=abcdefghijk",
            playlist = false
        )
        val extractorArgs = options["extractor_args"] as Map<*, *>
        val youtube = extractorArgs["youtube"] as Map<*, *>
        assertEquals(listOf("webpage", "configs"), youtube["player_skip"])
        assertEquals(listOf("en"), youtube["lang"])
        assertEquals(listOf("android", "web_safari", "web", "mweb", "ios"), youtube["player_client"])
        assertEquals(listOf("always"), youtube["fetch_pot"])
    }
}
