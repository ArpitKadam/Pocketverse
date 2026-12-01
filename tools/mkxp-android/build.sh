#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Builds mkxp-z (RPG Maker XP/VX/VX Ace runtime) for arm64 Android and copies the results into engine-mkxp.
#
#   libmain.so        mkxp-z with SDL, Ruby 3.1.3, OpenAL (OpenSL ES backend) and the other dependencies linked in.
#                     It exports SDL_main and SDL's JNI entry points, so SDL's Java activity can start it.
#   SDL Java glue     SDL 2.28.1's Android Java classes (zlib licence) as package com.pocketverse.mkxp.sdl, with HIDAPI off.
#
# Needs Linux (WSL Ubuntu works), python3 with venv, cmake, ninja, autoconf, bison, ruby, curl, unzip, git, pkg-config.
# Run it from a Linux filesystem path for WORK; mkxp-z's Ruby step breaks on Windows line endings.
#
# Environment: WORK (default ~/mkxp-android-build), OUT (default <repo>/engine/engine-mkxp), NDK (default: r27b is
# downloaded into WORK), MKXPZ_URL / MKXPZ_COMMIT.
#
# History: docs/research/PHASE5_SPIKE_MKXP.md and docs/architecture/MKXP_HOST.md say why each edit below is needed.
set -euo pipefail

REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
WORK="${WORK:-$HOME/mkxp-android-build}"
OUT="${OUT:-$REPO/engine/engine-mkxp}"
MKXPZ_URL="${MKXPZ_URL:-https://github.com/mkxp-z/mkxp-z}"
MKXPZ_COMMIT="${MKXPZ_COMMIT:-f02d586624dc53de373889cc16d9b1516da0a3a5}"
NDK_URL="https://dl.google.com/android/repository/android-ndk-r27b-linux.zip"
API=26

mkdir -p "$WORK"
cd "$WORK"

# --- tools: meson in a venv, the NDK
[ -x venv/bin/meson ] || { python3 -m venv venv; ./venv/bin/pip install -q meson; }
if [ -z "${NDK:-}" ]; then
  NDK="$WORK/android-ndk-r27b"
  [ -d "$NDK" ] || { curl -sL -o ndk.zip "$NDK_URL"; unzip -q ndk.zip; rm ndk.zip; }
fi
export ANDROID_NDK="$NDK" ANDROID_NDK_HOME="$NDK"
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"

# --- source: a fresh checkout with LF line endings
if [ ! -d src/.git ]; then
  git -c core.autocrlf=false clone -q "$MKXPZ_URL" src
fi
git -C src -c core.autocrlf=false checkout -q "$MKXPZ_COMMIT"

# --- subprojects that need an edit are downloaded first
(cd src && "$WORK/venv/bin/meson" subprojects download sdl2 sdl2_ttf common >/dev/null)

# Edit 1: SDL_ttf's CMake file has an Android-only branch that builds a shared library with a bundled FreeType.
# mkxp-z links everything statically and supplies its own FreeType, so take the generic branch.
sed -i '0,/^if (ANDROID)/s//if (FALSE AND ANDROID)/' src/subprojects/SDL_ttf-release-2.0.18/CMakeLists.txt
# Edit 2: the soname tool does not know Android; it is a Linux for this purpose.
sed -i 's/^host_machine_is_linux = host_machine_system == .linux./host_machine_is_linux = host_machine_system in ("linux", "android")/' src/subprojects/common/sonametool.py
# Edit 3: Ruby's configure needs aarch64-linux-android to pick its arm64 coroutine code, not the pthread one that
# calls pthread_cancel (missing on Android).
sed -i "s/^    host_triplet_os = host_machine.system()/    host_triplet_os = host_machine.system() == 'android' ? 'linux-android' : host_machine.system()/" src/subprojects/common/meson.build
# Edit 4: PhysFS on Android takes a PHYSFS_AndroidInit (JNI environment and activity) in place of argv0; mkxp-z passes
# a path, and PHYSFS_init crashes on it.
python3 - src/src/filesystem/filesystem.cpp <<'PY'
import sys
p = sys.argv[1]
s = open(p, encoding='utf-8').read()
old = 'FileSystem::FileSystem(const char *argv0, bool allowSymlinks) {\n  if (PHYSFS_init(argv0) == 0)'
new = ('FileSystem::FileSystem(const char *argv0, bool allowSymlinks) {\n'
       '#ifdef __ANDROID__\n'
       '  PHYSFS_AndroidInit androidInit;\n'
       '  androidInit.jnienv = SDL_AndroidGetJNIEnv();\n'
       '  androidInit.context = SDL_AndroidGetActivity();\n'
       '  argv0 = (const char *) &androidInit;\n'
       '#endif\n'
       '  if (PHYSFS_init(argv0) == 0)')
assert old in s, 'FileSystem::FileSystem anchor not found'
s = s.replace(old, new, 1)
assert '#include <physfs.h>\n' in s
s = s.replace('#include <physfs.h>\n', '#include <physfs.h>\n#include <SDL.h>\n', 1)
open(p, 'w', encoding='utf-8').write(s)
PY

# Edit 5: move SDL's JNI entry points from org.libsdl.app to com.pocketverse.mkxp.sdl. Ren'Py's official runtime
# (engine-renpy) brings its own, different SDL Java classes under org.libsdl.app, and one app cannot hold both.
SDL=src/subprojects/SDL2-2.28.1
sed -i 's/org_libsdl_app/com_pocketverse_mkxp_sdl/g' "$SDL/src/core/android/SDL_android.c" "$SDL/src/hidapi/android/hid.cpp"
sed -i 's#"org/libsdl/app/#"com/pocketverse/mkxp/sdl/#g' "$SDL/src/core/android/SDL_android.c"

# --- OpenAL Soft's Meson file looks for OpenSL ES through pkg-config; the NDK has the library but no .pc file.
mkdir -p pc
printf 'Name: opensl\nDescription: OpenSL ES (Android NDK)\nVersion: 1.0\nLibs: -lOpenSLES\n' > pc/opensl.pc

# --- cross file
cat > android-arm64.txt <<EOF
[binaries]
c = ['$BIN/aarch64-linux-android$API-clang']
cpp = ['$BIN/aarch64-linux-android$API-clang++']
ar = '$BIN/llvm-ar'
strip = '$BIN/llvm-strip'
pkg-config = 'pkg-config'
cmake = 'cmake'

[host_machine]
system = 'android'
cpu_family = 'aarch64'
cpu = 'aarch64'
endian = 'little'

[built-in options]
b_staticpic = true
default_library = 'static'

[cmake]
CMAKE_SYSTEM_NAME = 'Android'
CMAKE_SYSTEM_PROCESSOR = 'aarch64'
ANDROID_ABI = 'arm64-v8a'
ANDROID_PLATFORM = 'android-$API'
ANDROID_NDK = '$NDK'
EOF

# --- build
rm -rf build
(cd src && "$WORK/venv/bin/meson" setup ../build --cross-file ../android-arm64.txt \
  -Dgfx_backend=gles -Dangle=disabled -Dpkg_config_path="$WORK/pc")
ninja -C build

# --- results
rm -rf "$OUT/src/sdl/java"
mkdir -p "$OUT/src/main/jniLibs/arm64-v8a" "$OUT/src/sdl/java/com/pocketverse/mkxp/sdl"
cp build/mkxp-z.aarch64 "$OUT/src/main/jniLibs/arm64-v8a/libmain.so"
"$BIN/llvm-strip" --strip-unneeded "$OUT/src/main/jniLibs/arm64-v8a/libmain.so"
cp src/subprojects/SDL2-2.28.1/android-project/app/src/main/java/org/libsdl/app/*.java "$OUT/src/sdl/java/com/pocketverse/mkxp/sdl/"
sed -i 's/org\.libsdl\.app/com.pocketverse.mkxp.sdl/g' "$OUT"/src/sdl/java/com/pocketverse/mkxp/sdl/*.java
# mkxp-z's SDL is built without HIDAPI, so SDLActivity must not start its HID manager (its natives do not exist).
sed -i 's#^\(\s*\)mHIDDeviceManager = HIDDeviceManager.acquire(this);#\1mHIDDeviceManager = null; // mkxp-z SDL has no HIDAPI (tools/mkxp-android/build.sh)#' \
  "$OUT/src/sdl/java/com/pocketverse/mkxp/sdl/SDLActivity.java"
grep -q 'mHIDDeviceManager = null;' "$OUT/src/sdl/java/com/pocketverse/mkxp/sdl/SDLActivity.java"
ls -la "$OUT/src/main/jniLibs/arm64-v8a/libmain.so"
