#!/usr/bin/env bash
set -euo pipefail

# ChatAven ARM64 PRoot bundling script (matches user's exact venom-ai CI bundling pattern)
JNI_DIR="app/src/main/jniLibs/arm64-v8a"
mkdir -p "$JNI_DIR"

echo "Downloading ARM64 PRoot binary..."
if curl -sL --retry 3 -o /tmp/proot-aarch64.zip \
  "https://github.com/ahmed-alnassif/proot/releases/latest/download/proot-aarch64.zip" \
  && unzip -tq /tmp/proot-aarch64.zip >/dev/null 2>&1; then
  rm -rf /tmp/proot-extract
  unzip -qo /tmp/proot-aarch64.zip -d /tmp/proot-extract
  PROOT_BIN=$(find /tmp/proot-extract -type f -name "proot" | head -n 1 || true)
  LOADER_BIN=$(find /tmp/proot-extract -type f -name "loader" | head -n 1 || true)
  if [ -n "$PROOT_BIN" ]; then
    cp "$PROOT_BIN" "$JNI_DIR/libproot.so"
    chmod 755 "$JNI_DIR/libproot.so"
  fi
  if [ -n "$LOADER_BIN" ]; then
    cp "$LOADER_BIN" "$JNI_DIR/libproot_loader.so"
    chmod 755 "$JNI_DIR/libproot_loader.so"
  fi
fi

if [ ! -s "$JNI_DIR/libproot.so" ]; then
  echo "Primary zip failed; downloading fallback proot-v5.3.0-aarch64-static..."
  curl -sL --retry 3 -o "$JNI_DIR/libproot.so" \
    "https://sourceforge.net/projects/proot.mirror/files/v5.3.0/proot-v5.3.0-aarch64-static/download"
  chmod 755 "$JNI_DIR/libproot.so"
fi

ls -lh "$JNI_DIR"
