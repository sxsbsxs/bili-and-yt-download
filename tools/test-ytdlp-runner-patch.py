#!/usr/bin/env python3
"""Regression test for the app's yt-dlp Android runner argument adapter."""

from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
PATCH_PATH = ROOT / "app/src/main/assets/ytdlp_runner_patch.py"


def main() -> None:
    namespace = {
        "_cli_to_opts": lambda flags: {},
        "_FLAG_MAP": {},
    }
    source = PATCH_PATH.read_text(encoding="utf-8")
    exec(compile(source, str(PATCH_PATH), "exec"), namespace)

    arguments = [
        "--extractor-args",
        "youtube:player_client=default,web_safari,fetch_pot=always;"
        "generic:formats=progressive,dash",
    ]
    options = namespace["_patched_cli_to_opts"](arguments)
    extractor_args = options["extractor_args"]

    assert extractor_args["youtube"]["player_client"] == ["default", "web_safari"], (
        extractor_args
    )
    assert extractor_args["youtube"]["fetch_pot"] == ["always"], extractor_args
    assert extractor_args["generic"]["formats"] == ["progressive", "dash"], extractor_args

    print("PASS: yt-dlp extractor argument lists preserve comma-separated values.")


if __name__ == "__main__":
    main()
