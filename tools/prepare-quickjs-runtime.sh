#!/usr/bin/env bash
set -euo pipefail

# Compile QuickJS-NG as a small Android executable for yt-dlp's EJS runtime.
# It is packaged under jniLibs so Android extracts it into nativeLibraryDir,
# a read-only location suitable for executing bundled native code on Android 10+.
readonly UPSTREAM_URL="https://github.com/quickjs-ng/quickjs.git"
readonly UPSTREAM_REV="fd0a0210b7be00957751871e7e01b8291268fc29"
readonly SOURCE_DIR="${QUICKJS_SOURCE_DIR:-${RUNNER_TEMP:-/tmp}/bili-quickjs-ng-source}"
readonly APP_DIR="${APP_DIR:-app}"
readonly MIN_ANDROID_API=24
readonly NDK_VERSION="${ANDROID_NDK_VERSION:-27.2.12479018}"
readonly ABIS=("arm64-v8a" "x86_64")

SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
# Prefer the pinned NDK even when the runner predefines ANDROID_NDK_HOME to a
# different side-by-side installation. Reproducible native builds depend on it.
if [[ -n "$SDK_ROOT" && -d "$SDK_ROOT/ndk/$NDK_VERSION" ]]; then
  ANDROID_NDK_HOME="$SDK_ROOT/ndk/$NDK_VERSION"
fi
export ANDROID_NDK_HOME

if [[ -z "${ANDROID_NDK_HOME:-}" || ! -f "$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" ]]; then
  echo "Android NDK is required. Set ANDROID_NDK_HOME or install NDK $NDK_VERSION." >&2
  exit 1
fi
if ! command -v cmake >/dev/null 2>&1; then
  echo "CMake is required to compile QuickJS-NG." >&2
  exit 1
fi
if [[ ! -d "$SOURCE_DIR/.git" ]]; then
  mkdir -p "$(dirname "$SOURCE_DIR")"
  git clone --no-checkout "$UPSTREAM_URL" "$SOURCE_DIR"
fi

git -C "$SOURCE_DIR" fetch --depth 1 origin "$UPSTREAM_REV"
git -C "$SOURCE_DIR" checkout --detach "$UPSTREAM_REV"
git -C "$SOURCE_DIR" reset --hard "$UPSTREAM_REV"

LICENSE_DIR="$APP_DIR/src/main/assets/licenses"
mkdir -p "$LICENSE_DIR"
install -m 0644 "$SOURCE_DIR/LICENSE" "$LICENSE_DIR/quickjs-ng-LICENSE.txt"

for ABI in "${ABIS[@]}"; do
  BUILD_DIR="${RUNNER_TEMP:-/tmp}/quickjs-ng-$ABI"
  OUTPUT_DIR="$APP_DIR/src/main/jniLibs/$ABI"
  mkdir -p "$OUTPUT_DIR"

  cmake -S "$SOURCE_DIR" -B "$BUILD_DIR" \
    -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$ABI" \
    -DANDROID_PLATFORM="android-$MIN_ANDROID_API" \
    -DCMAKE_BUILD_TYPE=Release \
    -DQJS_ENABLE_INSTALL=OFF \
    -DQJS_BUILD_EXAMPLES=OFF \
    -DQJS_BUILD_CLI_STATIC=OFF \
    -DQJS_BUILD_CLI_WITH_MIMALLOC=OFF \
    -DQJS_BUILD_CLI_WITH_STATIC_MIMALLOC=OFF \
    -DQJS_BUILD_WERROR=OFF

  cmake --build "$BUILD_DIR" --target qjs_exe --parallel 2
  test -s "$BUILD_DIR/qjs" || {
    echo "QuickJS-NG did not produce qjs for $ABI." >&2
    exit 1
  }

  install -m 0755 "$BUILD_DIR/qjs" "$OUTPUT_DIR/libqjs.so"
  echo "Prepared QuickJS-NG for $ABI: $OUTPUT_DIR/libqjs.so"
  file "$OUTPUT_DIR/libqjs.so"
done
