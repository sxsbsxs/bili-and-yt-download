#!/usr/bin/env python3
"""Regression test for the app's yt-dlp Android runner argument adapter."""

from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
PATCH_PATH = ROOT / "app/src/main/assets/ytdlp_runner_patch.py"
POT_PROVIDER_PATH = ROOT / (
    "app/src/main/assets/yt_dlp_plugins/ytdlnispot/"
    "yt_dlp_plugins/extractor/getpot_ytdlnis.py"
)


def main() -> None:
    namespace = {
        "_cli_to_opts": lambda flags: {},
        "_FLAG_MAP": {},
    }
    source = PATCH_PATH.read_text(encoding="utf-8")
    exec(compile(source, str(PATCH_PATH), "exec"), namespace)

    provider_source = POT_PROVIDER_PATH.read_text(encoding="utf-8")
    compile(provider_source, str(POT_PROVIDER_PATH), "exec")

    arguments = [
        "--extractor-args",
        "youtube:player_client=default,web_safari,fetch_pot=always;"
        "generic:formats=progressive,dash",
        "--compat-options",
        "no-keep-subs",
        "--cookies",
        "/tmp/youtube-profile.cookies.txt",
    ]
    options = namespace["_patched_cli_to_opts"](arguments)
    extractor_args = options["extractor_args"]

    assert extractor_args["youtube"]["player_client"] == ["default", "web_safari"], (
        extractor_args
    )
    assert extractor_args["youtube"]["fetch_pot"] == ["always"], extractor_args
    assert extractor_args["generic"]["formats"] == ["progressive", "dash"], extractor_args
    assert options["compat_opts"] == ["no-keep-subs"], options
    assert options["cookiefile"] == "/tmp/youtube-profile.cookies.txt", options

    print("PASS: yt-dlp runner arguments, saved Cookie forwarding, subtitle compatibility options and PO Token plugin syntax are valid.")


if __name__ == "__main__":
    main()
