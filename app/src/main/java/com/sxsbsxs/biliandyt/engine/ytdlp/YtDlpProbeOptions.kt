package com.sxsbsxs.biliandyt.engine.ytdlp

import com.sxsbsxs.biliandyt.data.settings.YoutubeDownloadSettings
import java.net.URI

/** Shared options keep playlist and single-media extraction on the same yt-dlp policy. */
object YtDlpProbeOptions {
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
            "extract_flat" to if (playlist) "in_playlist" else false,
            "ignoreerrors" to playlist,
            "lazy_playlist" to playlist,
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

        val extractorArgs = linkedMapOf<String, Any>()
        if (isYoutubeUrl(url)) {
            val youtube = linkedMapOf<String, Any>()
            // Keep yt-dlp's normal client set and add web_safari as a secondary
            // source. Some YouTube videos expose a different format set per client.
            // Explicit user selections remain authoritative.
            youtube["player_client"] = if (settings.playerClient == "default") {
                listOf("default", "web_safari")
            } else {
                listOf(settings.playerClient)
            }
            if (settings.fetchPotPolicy != "auto") {
                youtube["fetch_pot"] = listOf(settings.fetchPotPolicy)
            }
            parseExtractorArgs(settings.extractorArgs, extractorArgs, youtube)
            if (youtube.isNotEmpty()) extractorArgs["youtube"] = youtube
        } else {
            parseExtractorArgs(settings.extractorArgs, extractorArgs, null)
        }
        if (extractorArgs.isNotEmpty()) options["extractor_args"] = extractorArgs
        return options
    }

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