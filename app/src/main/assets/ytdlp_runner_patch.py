"""Compatibility adapter for the reduced yt-dlp-android AAR runner.

The upstream runner silently ignores unsupported CLI options. This patch translates
supported app options into the Python YoutubeDL API before each execution.
"""
import re
import shlex

APP_YTDLP_RUNNER_PATCH_VERSION = 6
_original_cli_to_opts = _cli_to_opts


def _parse_extractor_args(value):
    result = {}
    for group in (value or "").split(";"):
        extractor, separator, values = group.partition(":")
        if not separator or not extractor:
            continue
        target = result.setdefault(extractor, {})
        for assignment in re.split(r",(?=[A-Za-z0-9_-]+=)", values):
            key, equals, raw = assignment.partition("=")
            if not equals or not key:
                continue
            target[key] = [part for part in raw.split(",") if part]
    return result


def _patched_cli_to_opts(cli_flags):
    flags = list(cli_flags or [])
    passthrough = []
    opts = {}
    plugin_paths = []
    external_downloaders = {}
    external_downloader_args = {}
    postprocessors = []
    extractor_args = {}
    compatibility_options = []

    boolean_flags = {
        "--force-ipv4": "force_ipv4",
        "--no-check-certificates": "nocheckcertificate",
        "--write-subs": "writesubtitles",
        "--write-auto-subs": "writeautomaticsub",
        "--embed-metadata": "addmetadata",
        "--embed-thumbnail": "embedthumbnail",
        "--write-thumbnail": "writethumbnail",
        "--embed-subs": "embedsubtitles",
        "--embed-chapters": "embedchapters",
        "--mtime": "updatetime",
        "--write-description": "writedescription",
        "--no-overwrites": "nooverwrites",
        "--audio-multistreams": "allow_multiple_audio_streams",
        "--split-chapters": "split_chapters",
        "--force-keyframes-at-cuts": "force_keyframes_at_cuts",
    }
    value_flags = {
        "--retries": "retries",
        "--fragment-retries": "fragment_retries",
        "--socket-timeout": "socket_timeout",
        "--concurrent-fragments": "concurrent_fragment_downloads",
        "--limit-rate": "ratelimit",
        "--buffer-size": "buffersize",
        "--format-sort": "format_sort",
        "--sub-langs": "subtitleslangs",
        "--download-archive": "download_archive",
        "--convert-subs": "convertsubtitles",
        # The Android runner's reduced CLI map omits --cookies. Translate it
        # explicitly or the saved login profile is silently ignored on download.
        "--cookies": "cookiefile",
    }

    index = 0
    while index < len(flags):
        flag = flags[index]

        if flag == "--no-write-info-json":
            opts["writeinfojson"] = False
            index += 1
            continue
        if flag == "--no-embed-chapters":
            opts["embedchapters"] = False
            index += 1
            continue

        if flag == "--compat-options":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --compat-options")
            compatibility_options.extend(
                value.strip()
                for value in flags[index + 1].split(",")
                if value.strip()
            )
            index += 2
            continue

        if flag == "--add-header":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --add-header")
            name, separator, value = flags[index + 1].partition(":")
            if not separator or not name.strip() or not value.strip():
                raise ValueError("Invalid --add-header value")
            headers = dict(opts.get("http_headers") or {})
            headers[name.strip()] = value.strip()
            opts["http_headers"] = headers
            index += 2
            continue

        if flag == "--js-runtimes":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --js-runtimes")
            runtime, separator, runtime_path = flags[index + 1].partition(":")
            if runtime != "quickjs" or not separator or not runtime_path:
                raise ValueError("Only an explicit quickjs runtime path is supported")
            opts["js_runtimes"] = {"quickjs": {"path": runtime_path}}
            index += 2
            continue

        if flag in boolean_flags:
            opts[boolean_flags[flag]] = True
            index += 1
            continue

        if flag in value_flags:
            if index + 1 >= len(flags):
                raise ValueError("Missing value for " + flag)
            opts[value_flags[flag]] = flags[index + 1]
            index += 2
            continue

        if flag == "--plugin-dirs":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --plugin-dirs")
            plugin_paths.append(flags[index + 1])
            index += 2
            continue

        if flag == "--downloader":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --downloader")
            specification = flags[index + 1]
            protocols, separator, downloader_name = specification.partition(":")
            if separator:
                for protocol in protocols.split(","):
                    if protocol:
                        external_downloaders[protocol] = downloader_name
            else:
                external_downloaders["default"] = specification
            index += 2
            continue

        if flag == "--downloader-args":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --downloader-args")
            downloader_name, separator, raw_args = flags[index + 1].partition(":")
            if not separator or not downloader_name:
                raise ValueError("Invalid --downloader-args value")
            external_downloader_args[downloader_name] = shlex.split(raw_args)
            index += 2
            continue

        if flag == "--use-postprocessor":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --use-postprocessor")
            name, separator, raw_args = flags[index + 1].partition(":")
            if not name:
                raise ValueError("Invalid postprocessor name")
            postprocessor = {"key": name}
            if separator and raw_args:
                for item in raw_args.split(";"):
                    key, equals, value = item.partition("=")
                    if equals and key:
                        postprocessor[key] = value
            postprocessors.append(postprocessor)
            index += 2
            continue

        if flag == "--extractor-args":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --extractor-args")
            incoming = _parse_extractor_args(flags[index + 1])
            for extractor, settings in incoming.items():
                extractor_args.setdefault(extractor, {}).update(settings)
            index += 2
            continue

        if flag == "--sponsorblock-mark":
            if index + 1 >= len(flags):
                raise ValueError("Missing value for --sponsorblock-mark")
            opts["sponsorblock_mark"] = set(flags[index + 1].split(","))
            index += 2
            continue

        passthrough.append(flag)
        mapping = _FLAG_MAP.get(flag)
        if mapping and mapping[1] and index + 1 < len(flags):
            passthrough.append(flags[index + 1])
            index += 2
        else:
            index += 1

    opts.update(_original_cli_to_opts(passthrough))

    if compatibility_options:
        existing = list(opts.get("compat_opts") or [])
        opts["compat_opts"] = list(dict.fromkeys(existing + compatibility_options))

    if plugin_paths:
        from yt_dlp.globals import all_plugins_loaded, plugin_dirs
        from yt_dlp.plugins import load_all_plugins
        plugin_dirs.value = list(dict.fromkeys(plugin_paths))
        all_plugins_loaded.value = False
        load_all_plugins()

    if external_downloaders:
        opts["external_downloader"] = external_downloaders
    if external_downloader_args:
        opts["external_downloader_args"] = external_downloader_args
    if postprocessors:
        opts.setdefault("postprocessors", []).extend(postprocessors)
    if extractor_args:
        opts["extractor_args"] = extractor_args

    return opts


_cli_to_opts = _patched_cli_to_opts

# yt-dlp 2026.12.12 can raise "No player URL available" outside its per-client
# retry handler when a client advertises FORCE_STS_SUFFIX but omits PLAYER_JS_URL.
# Retry the extraction with the remaining configured clients instead of failing
# the entire YouTube parse because one client returned incomplete configuration.
try:
    from yt_dlp.extractor.youtube._video import YoutubeIE as _YoutubeIE
    _original_extract_player_responses = _YoutubeIE._extract_player_responses

    def _patched_extract_player_responses(self, clients, *args, **kwargs):
        candidates = list(clients or [])
        last_failure = None
        for end in range(len(candidates), 0, -1):
            try:
                return _original_extract_player_responses(self, candidates[:end], *args, **kwargs)
            except Exception as failure:
                if "No player URL available" not in str(failure):
                    raise
                last_failure = failure
                self.report_warning(
                    "A YouTube player client did not provide a player URL; retrying with the remaining clients.",
                    only_once=True,
                )
        if last_failure is not None:
            raise last_failure
        return _original_extract_player_responses(self, candidates, *args, **kwargs)

    _YoutubeIE._extract_player_responses = _patched_extract_player_responses
except (ImportError, AttributeError):
    # Keep the downloader usable if a future yt-dlp release moves this private hook.
    pass
