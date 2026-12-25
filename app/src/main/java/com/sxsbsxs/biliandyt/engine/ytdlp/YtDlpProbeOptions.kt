package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import java.net.URI

/** Shared options keep playlist and single-media extraction on the same yt-dlp policy. */
object YtDlpProbeOptions {
    // yt-dlp 2026.12.12's TV forced-STS branch can call _extract_player_info(None)
    // before its per-client retry handler. Exclude these clients from auto mode.
    private val unsafePlayerClients = setOf("default", "tv", "tv_samsung", "tv_downgraded", "visionos")
    private val safePlayerClientFallbacks = listOf("web_safari", "web", "android", "mweb", "ios")

    fun build(
        settings: YoutubeDownloadSettings,
        pluginDirectories: List<String>,
        url: String,
        playlist: Boolean,
        quickJsPath: String? = null
    ): LinkedHashMap<String, Any> {
        val options = linkedMapOf<String, Any>(
            "quiet" to true,
            "no_warnings" to true,
            "skip_download" to true,
            "noplaylist" to !playlist,
            "extract_flat" to if (playlist && !settings.disableFlatPlaylist) "in_playlist" else false,
            "ignoreerrors" to playlist,
            "lazy_playlist" to (playlist && !settings.disableFlatPlaylist),
            "retries" to 1,
            "fragment_retries" to settings.fragmentRetries.coerceAtLeast(1),
            "socket_timeout" to settings.socketTimeoutSeconds,
            "compat_opts" to buildList {
                add("manifest-filesize-approx")
                if (isYoutubeUrl(url)) add("no-youtube-unavailable-videos")
            }
        )
        options["plugin_dirs"] = pluginDirectories
        if (settings.customUserAgent.isNotBlank()) {
            options["http_headers"] = mapOf("User-Agent" to settings.customUserAgent)
        }
        quickJsPath?.takeIf(String::isNotBlank)?.let { path ->
            options["js_runtimes"] = YtDlpJavaScriptRuntime.pythonOptions(path)
        }
        if (playlist) options["playlist_items"] = "1:${YtDlpPlaylistParser.MAX_ENTRIES}"
        if (settings.forceIpv4) options["force_ipv4"] = true
        if (settings.noCheckCertificates) options["nocheckcertificate"] = true
        if (settings.proxy.isNotBlank()) options["proxy"] = settings.proxy

        val extractorArgs = buildExtractorArgs(settings, url)
        if (extractorArgs.isNotEmpty()) options["extractor_args"] = extractorArgs
        return options
    }

    /**
     * Builds the exact extractor arguments shared by metadata extraction, playlist
     * extraction and downloads. URL-matched client profiles and PO Tokens follow
     * the same selection policy for every path.
     */
    fun buildExtractorArgs(
        settings: YoutubeDownloadSettings,
        url: String
    ): LinkedHashMap<String, Any> {
        val output = linkedMapOf<String, Any>()
        val youtube = linkedMapOf<String, Any>()
        val isYoutube = isYoutubeUrl(url)

        if (isYoutube) {
            val clients = linkedSetOf<String>()
            if (settings.playerClient == "default" || settings.playerClient in unsafePlayerClients) {
                clients += safePlayerClientFallbacks
            } else {
                // Keep a manually selected safe client first, then try the
                // other supported clients without entering the broken TV path.
                clients += settings.playerClient
                clients += safePlayerClientFallbacks
            }
            val poTokens = linkedSetOf<String>()
            settings.playerClientProfiles.filter { profile ->
                profile.enabled && (
                    profile.urlRegex.isEmpty() ||
                        profile.urlRegex.any { pattern ->
                            runCatching { Regex(pattern).containsMatchIn(url) }.getOrDefault(false)
                        }
                    )
            }.forEach { profile ->
                if (profile.playerClient !in unsafePlayerClients) {
                    if (!profile.useOnlyPoToken) clients += profile.playerClient
                    profile.poTokens.forEach { token ->
                        poTokens += profile.playerClient + "." + token.context + "+" + token.token
                    }
                }
            }
            if (clients.isNotEmpty()) youtube["player_client"] = clients.toList()
            if (poTokens.isNotEmpty()) youtube["po_token"] = poTokens.toList()
            if (settings.fetchPotPolicy != "auto") {
                youtube["fetch_pot"] = listOf(settings.fetchPotPolicy)
            }
        }

        parseExtractorArgs(settings.extractorArgs, output, if (isYoutube) youtube else null)
        if (isYoutube) {
            val requestedClients = youtube["player_client"] as? Iterable<*>
            if (requestedClients != null) {
                val safeClients = requestedClients.mapNotNull { it?.toString() }
                    .filterNot { it in unsafePlayerClients }
                    .distinct()
                youtube["player_client"] = safeClients.ifEmpty { safePlayerClientFallbacks }
            }
        }
        if (youtube.isNotEmpty()) output["youtube"] = youtube
        return output
    }

    /** Serializes the same typed extractor argument map to the runner's CLI adapter. */
    fun buildExtractorArgsOption(
        settings: YoutubeDownloadSettings,
        url: String
    ): String = buildExtractorArgs(settings, url).entries.joinToString(";") { (extractor, raw) ->
        val values = raw as? Map<*, *> ?: emptyMap<Any, Any>()
        val assignments = values.entries.joinToString(",") { (key, value) ->
            val serialized = when (value) {
                is Iterable<*> -> value.filterNotNull().joinToString(",")
                is Array<*> -> value.filterNotNull().joinToString(",")
                else -> value.toString()
            }
            key.toString() + "=" + serialized
        }
        extractor + ":" + assignments
    }.takeIf { it.isNotBlank() }.orEmpty()

    private fun parseExtractorArgs(
        value: String,
        output: MutableMap<String, Any>,
        youtube: MutableMap<String, Any>?
    ) {
        if (value.isBlank()) return
        value.split(';').forEach { segment ->
            val extractor = segment.substringBefore(':').trim()
            if (extractor.isBlank()) return@forEach
            val values = linkedMapOf<String, Any>()
            segment.substringAfter(':', "").split(Regex(",(?=[A-Za-z0-9_-]+=)")).forEach { assignment ->
                val key = assignment.substringBefore('=').trim()
                val raw = assignment.substringAfter('=', "").trim()
                if (key.matches(Regex("[A-Za-z0-9_-]+")) && raw.isNotBlank()) {
                    values[key] = raw.split(',').filter(String::isNotBlank)
                }
            }
            if (values.isNotEmpty()) {
                when {
                    extractor == "youtube" && youtube != null -> youtube.putAll(values)
                    extractor == "youtube" -> Unit
                    else -> output[extractor] = values
                }
            }
        }
    }

    fun isSafeHttpUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) &&
            !uri.host.isNullOrBlank() && uri.userInfo == null
    }

    fun isYoutubeUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val host = uri.host.orEmpty().lowercase()
        return (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) &&
            (host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be")
    }
}