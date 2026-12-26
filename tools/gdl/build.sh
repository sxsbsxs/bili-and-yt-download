#!/usr/bin/env bash
# 把 tools/gdl 交叉编译成随 APK 分发的 libgdl.so。
#
# 需要 Android NDK（cgo 链接 bionic，才能用系统 DNS）：
#   ANDROID_NDK_HOME 或 --ndk 指定，默认取 $ANDROID_HOME/ndk/<最新版本>
#
# 产物：app/src/main/jniLibs/<abi>/libgdl.so（Go 静态逻辑 + bionic 动态链接）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OUT="$ROOT/app/src/main/jniLibs"
API=24

if [[ -z "${ANDROID_NDK_HOME:-}" ]]; then
  if [[ -n "${ANDROID_HOME:-}" && -d "$ANDROID_HOME/ndk" ]]; then
    ANDROID_NDK_HOME="$(find "$ANDROID_HOME/ndk" -maxdepth 1 -mindepth 1 -type d | sort -V | tail -1)"
  else
    echo "未找到 Android NDK，请设置 ANDROID_NDK_HOME" >&2
    exit 1
  fi
fi
TOOLCHAIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
[[ -d "$TOOLCHAIN" ]] || { echo "NDK 工具链不存在：$TOOLCHAIN" >&2; exit 1; }

build() {
  local arch="$1" abi="$2" cc="$3"
  mkdir -p "$OUT/$abi"
  echo "==> $abi ($arch)"
  ( cd "$ROOT/tools/gdl" && \
    CGO_ENABLED=1 GOOS=android GOARCH="$arch" CC="$TOOLCHAIN/${cc}${API}-clang" \
    go build -trimpath -buildmode=pie -ldflags "-s -w -extldflags=-Wl,-z,max-page-size=16384" \
      -o "$OUT/$abi/libgdl.so" . )
}

export PATH="$(go env GOROOT 2>/dev/null || echo /usr/local/go)/bin:$PATH"
build arm64 arm64-v8a aarch64-linux-android
build amd64 x86_64 x86_64-linux-android

ls -l "$OUT"/*/libgdl.so
