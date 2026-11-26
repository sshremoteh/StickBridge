#!/usr/bin/env bash
set -euo pipefail

NDK_DIR="/opt/android-sdk/ndk/android-ndk-r29"
HOST_TAG="linux-aarch64"
if [ ! -d "$NDK_DIR/toolchains/llvm/prebuilt/$HOST_TAG" ]; then
    HOST_TAG=$(ls "$NDK_DIR/toolchains/llvm/prebuilt" | head -n 1)
fi
TOOLCHAIN="$NDK_DIR/toolchains/llvm/prebuilt/$HOST_TAG"
LIBVPX_SRC="/root/projects/tgwppack/native/third_party/libvpx"
PREBUILT_DIR="/root/projects/tgwppack/native/prebuilt"

build_abi() {
    local ABI="$1"
    local TARGET="$2"
    local TRIPLE="$3"
    local API="26"

    echo "=== Building libvpx for $ABI ($TARGET) ==="
    local BUILD_DIR="/tmp/libvpx_build_$ABI"
    local INSTALL_DIR="$PREBUILT_DIR/$ABI"
    if [ -f "$INSTALL_DIR/libvpx.a" ]; then
        echo "=== Skipping $ABI (already built) ==="
        return 0
    fi
    rm -rf "$BUILD_DIR" "$INSTALL_DIR"
    mkdir -p "$BUILD_DIR" "$INSTALL_DIR/include/vpx"

    pushd "$BUILD_DIR" >/dev/null
    export CC="$TOOLCHAIN/bin/${TRIPLE}${API}-clang"
    export CXX="$TOOLCHAIN/bin/${TRIPLE}${API}-clang++"
    export AR="$TOOLCHAIN/bin/llvm-ar"
    export RANLIB="$TOOLCHAIN/bin/llvm-ranlib"
    export STRIP="$TOOLCHAIN/bin/llvm-strip"
    export AS="$CC"
    export LD="$CC"

    local EXTRA_FLAGS=""
    if [ "$ABI" = "armeabi-v7a" ]; then
        EXTRA_FLAGS="--disable-neon-asm"
    fi

    "$LIBVPX_SRC/configure" \
        --target="$TARGET" \
        $EXTRA_FLAGS \
        --disable-examples \
        --disable-tools \
        --disable-docs \
        --disable-unit-tests \
        --disable-vp8 \
        --enable-vp9 \
        --disable-vp9-encoder \
        --enable-vp9-decoder \
        --enable-pic \
        --disable-shared \
        --enable-static \
        --prefix="$INSTALL_DIR"

    make -j"$(nproc)"
    cp -f libvpx.a "$INSTALL_DIR/libvpx.a"
    cp -f "$LIBVPX_SRC/vpx/"*.h "$INSTALL_DIR/include/vpx/"
    cp -f vpx_config.h "$INSTALL_DIR/include/vpx/" 2>/dev/null || true
    popd >/dev/null
    rm -rf "$BUILD_DIR"
}

build_abi "arm64-v8a" "arm64-android-gcc" "aarch64-linux-android"
build_abi "armeabi-v7a" "armv7-android-gcc" "armv7a-linux-androideabi"
echo "=== libvpx prebuilt complete ==="
