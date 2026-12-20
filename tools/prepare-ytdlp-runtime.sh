#!/usr/bin/env bash
set -euo pipefail

# Build a reproducible, app-local yt-dlp-android AAR from a pinned upstream
# revision, then publish it to Maven Local under the same GAV used by the app.
# This avoids consuming the stale Maven Central AAR while keeping the upstream
# library source and its licensing notices intact.
readonly UPSTREAM_URL="https://github.com/ffmpegkit-maintained/yt-dlp-android.git"
readonly UPSTREAM_REV="4af1947c8c6d2c227e59c325454e85f1e78f0759"
readonly SOURCE_DIR="${YTDLP_ANDROID_SOURCE_DIR:-${RUNNER_TEMP:-/tmp}/bili-yt-dlp-android-source}"
readonly MAVEN_ARTIFACT="$HOME/.m2/repository/dev/ffmpegkit-maintained/yt-dlp-android/2.0.2/yt-dlp-android-2.0.2.aar"

if ! command -v python3.13 >/dev/null 2>&1; then
  echo "Python 3.13 is required to build the pinned yt-dlp Android runtime." >&2
  exit 1
fi

if [[ ! -d "$SOURCE_DIR/.git" ]]; then
  mkdir -p "$(dirname "$SOURCE_DIR")"
  git clone --no-checkout "$UPSTREAM_URL" "$SOURCE_DIR"
fi

git -C "$SOURCE_DIR" fetch --depth 1 origin "$UPSTREAM_REV"
git -C "$SOURCE_DIR" checkout --detach "$UPSTREAM_REV"
git -C "$SOURCE_DIR" reset --hard "$UPSTREAM_REV"

# The matching EJS package contains Unlicense code plus bundled MIT/ISC
# dependencies. Keep that information in the notice asset shipped by the AAR.
cat >> "$SOURCE_DIR/THIRD-PARTY-NOTICES.txt" <<'NOTICE'

--------------------------------------------------------------------------------
YT-DLP-EJS 0.9.0
--------------------------------------------------------------------------------
External JavaScript challenge scripts for yt-dlp.
Licensed under Unlicense, with bundled MIT (astring) and ISC (meriyah) components.
Source: https://github.com/yt-dlp/ejs
The installed Python package is yt-dlp-ejs==0.9.0, matching yt-dlp 2026.12.12.
NOTICE

# The upstream module signs Maven Central publications. This build only creates
# a local dependency cache for this app, so do not require a maintainer's GPG key.
sed -i 's/^[[:space:]]*signAllPublications()[[:space:]]*$/    \/\/ signing disabled for local app dependency cache/' \
  "$SOURCE_DIR/library/build.gradle"
# Upstream pinned 2026.11.23 at its commit date; use the newest stable extractor
# available for this app build instead of shipping that already superseded pin.
sed -i 's/yt-dlp==2026.11.23/yt-dlp==2026.12.12/' \
  "$SOURCE_DIR/library/build.gradle"
# yt-dlp 2026.12.12 declares this exact EJS companion version in its
# default dependency group. The Android wrapper installs yt-dlp directly,
# so explicitly add the companion package to keep the EJS solver scripts local.
sed -i '/install "yt-dlp==2026.12.12"/a\                install "yt-dlp-ejs==0.9.0"' \
  "$SOURCE_DIR/library/build.gradle"
chmod +x "$SOURCE_DIR/gradlew"

(
  cd "$SOURCE_DIR"
  ./gradlew --no-daemon :library:publishToMavenLocal
)

test -s "$MAVEN_ARTIFACT" || {
  echo "The pinned yt-dlp AAR was not installed at: $MAVEN_ARTIFACT" >&2
  exit 1
}

echo "Installed pinned yt-dlp-android AAR into Maven Local:"
echo "$MAVEN_ARTIFACT"
