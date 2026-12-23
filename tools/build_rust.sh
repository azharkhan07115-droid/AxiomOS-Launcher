#!/usr/bin/env bash
set -euo pipefail

# Build AxiomOS native Rust core (`libaxiom_core.so`) with Android NDK 28.2+
# and enforce Google Play / Android 15–17 16 KB ELF page alignment.

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUST_DIR="$REPO_ROOT/rust/axiom_core"
JNI_OUT="$REPO_ROOT/app/src/main/jniLibs"

NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_HOME:-/opt/android-sdk}/ndk/28.2.13676358}"
if [ ! -d "$NDK_HOME" ]; then
  # Pick latest installed NDK automatically (e.g., on GitHub Actions)
  NDK_HOME="$(ls -d "${ANDROID_HOME:-/opt/android-sdk}"/ndk/* 2>/dev/null | sort -V | tail -n 1)"
fi
TOOLCHAIN="$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
API=31

echo "Using NDK: $NDK_HOME"
mkdir -p "$JNI_OUT/arm64-v8a" "$JNI_OUT/armeabi-v7a" "$JNI_OUT/x86_64"

build_abi() {
  local RUST_TARGET="$1"
  local CLANG_PREFIX="$2"
  local ABI="$3"
  local CC_BIN="$TOOLCHAIN/${CLANG_PREFIX}${API}-clang"
  local AR_BIN="$TOOLCHAIN/llvm-ar"
  local LINKER_ENV="CARGO_TARGET_$(echo "$RUST_TARGET" | tr 'a-z-' 'A-Z_')_LINKER"
  local RUSTFLAGS_ENV="CARGO_TARGET_$(echo "$RUST_TARGET" | tr 'a-z-' 'A-Z_')_RUSTFLAGS"

  echo "==> Building $ABI ($RUST_TARGET)..."
  env \
    "CC_${RUST_TARGET//-/_}=$CC_BIN" \
    "AR_${RUST_TARGET//-/_}=$AR_BIN" \
    "$LINKER_ENV=$CC_BIN" \
    "$RUSTFLAGS_ENV=-C link-arg=-Wl,-z,max-page-size=16384" \
    cargo build --release --manifest-path "$RUST_DIR/Cargo.toml" --target "$RUST_TARGET"

  cp "$RUST_DIR/target/$RUST_TARGET/release/libaxiom_core.so" "$JNI_OUT/$ABI/libaxiom_core.so"
  if command -v readelf >/dev/null 2>&1; then
    echo "   ELF LOAD alignment check ($ABI):"
    readelf -l "$JNI_OUT/$ABI/libaxiom_core.so" | awk '/LOAD/{getline nextline; print "   " $0 " | " nextline}'
  fi
}

build_abi "aarch64-linux-android" "aarch64-linux-android" "arm64-v8a"
build_abi "armv7-linux-androideabi" "armv7a-linux-androideabi" "armeabi-v7a"
build_abi "x86_64-linux-android" "x86_64-linux-android" "x86_64"

ls -lh "$JNI_OUT"/*/libaxiom_core.so
echo "Rust Android build complete!"
