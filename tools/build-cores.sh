#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Builds the libretro cores for arm64-v8a with the NDK. Output goes to research/build/ (gitignored).
#   research/build/mgba/mgba_libretro.so
#   research/build/melonds-libs/arm64-v8a/libretro.so
# Needs: Android SDK with NDK $NDK_VERSION and CMake 3.31 (with Ninja); sources cloned under research/sources/
#   git clone --depth 1 https://github.com/mgba-emu/mgba.git research/sources/mgba
#   git clone --depth 1 https://github.com/libretro/melonDS.git research/sources/melonds-libretro
set -euo pipefail
SDK="${ANDROID_HOME:-/c/Users/arpit/AppData/Local/Android/Sdk}"
NDK_VERSION=27.1.12297006
NDK="$SDK/ndk/$NDK_VERSION"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export PATH="$SDK/cmake/3.31.0/bin:$PATH"

# mGBA (MPL-2.0): CMake, minimal feature set (no zlib/png/ffmpeg; the host unpacks archives itself)
mkdir -p "$ROOT/research/build/mgba"
cmake -G Ninja -S "$ROOT/research/sources/mgba" -B "$ROOT/research/build/mgba" \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 \
  -DCMAKE_BUILD_TYPE=Release -DBUILD_LIBRETRO=ON -DBUILD_QT=OFF -DBUILD_SDL=OFF -DBUILD_GL=OFF -DBUILD_GLES2=OFF -DBUILD_GLES3=OFF \
  -DBUILD_SHARED=OFF -DBUILD_STATIC=ON -DUSE_FFMPEG=OFF -DUSE_PNG=OFF -DUSE_ZLIB=OFF -DUSE_LIBZIP=OFF -DUSE_MINIZIP=OFF \
  -DUSE_EDITLINE=OFF -DUSE_LZMA=OFF -DUSE_ELF=OFF -DUSE_SQLITE3=OFF -DUSE_DISCORD_RPC=OFF -DBUILD_TEST=OFF -DBUILD_EXAMPLE=OFF
cmake --build "$ROOT/research/build/mgba" --target mgba_libretro

# melonDS libretro (GPL-3.0): ndk-build. Upstream needs one fix for bionic's GNU strerror_r.
MEL="$ROOT/research/sources/melonds-libretro"
git -C "$MEL" apply --check "$ROOT/tools/patches/melonds-libretro-android-strerror.patch" 2>/dev/null \
  && git -C "$MEL" apply "$ROOT/tools/patches/melonds-libretro-android-strerror.patch"
WIN_ROOT="$(cd "$ROOT" && pwd -W 2>/dev/null || echo "$ROOT")/research"
MSYS_NO_PATHCONV=1 "$NDK/ndk-build.cmd" -j8 NDK_PROJECT_PATH="$WIN_ROOT/sources/melonds-libretro" \
  APP_BUILD_SCRIPT="$WIN_ROOT/sources/melonds-libretro/jni/Android.mk" NDK_APPLICATION_MK="$WIN_ROOT/sources/melonds-libretro/jni/Application.mk" \
  APP_ABI=arm64-v8a APP_PLATFORM=android-26 NDK_OUT="$WIN_ROOT/build/melonds-obj" NDK_LIBS_OUT="$WIN_ROOT/build/melonds-libs"

# Package the cores as native libraries of engine-libretro (gitignored; Android extracts lib*.so into the app's native dir).
JNI="$ROOT/engine/engine-libretro/src/main/jniLibs/arm64-v8a"
mkdir -p "$JNI"
cp "$ROOT/research/build/mgba/mgba_libretro.so" "$JNI/libmgba_libretro.so"
cp "$ROOT/research/build/melonds-libs/arm64-v8a/libretro.so" "$JNI/libmelonds_libretro.so"
