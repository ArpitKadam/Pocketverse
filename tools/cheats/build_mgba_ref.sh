#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Builds mGBA (library only, host) and the cheat reference harness mgba_cheat_ref.c into research/build/mgba-host/.
# Needs: cmake, ninja, gcc (CC), the mGBA clone in research/sources/mgba. Run from the repository root.
# Usage: tools/cheats/build_mgba_ref.sh && research/build/mgba-host/ref.exe < scenarios.txt
set -euo pipefail
B=research/build/mgba-host
S=research/sources/mgba
CC=${CC:-gcc}
if [ ! -f "$B/build.ninja" ]; then
  cmake -G Ninja -S "$S" -B "$B" -DCMAKE_BUILD_TYPE=Release -DLIBMGBA_ONLY=ON -DBUILD_SHARED=OFF -DBUILD_STATIC=ON \
    -DM_CORE_GB=OFF -DM_CORE_GBA=ON -DUSE_PNG=OFF -DUSE_ZLIB=OFF -DUSE_LIBZIP=OFF -DUSE_MINIZIP=OFF -DUSE_SQLITE3=OFF \
    -DUSE_ELF=OFF -DUSE_LZMA=OFF -DUSE_EDITLINE=OFF -DUSE_JSON_C=OFF -DUSE_LUA=OFF -DENABLE_SCRIPTING=OFF \
    -DENABLE_GDB_STUB=OFF
fi
ninja -C "$B"
# Same defines the library was built with (struct layouts depend on them).
"$CC" -O1 -DBUILD_STATIC -DENABLE_DIRECTORIES -DENABLE_VFS -DENABLE_VFS_FD -DHAVE_SETLOCALE -DHAVE_STRDUP \
  -DHAVE_VASPRINTF -DM_CORE_GBA -D_FILE_OFFSET_BITS=64 -D_GNU_SOURCE -std=c11 -o "$B/ref.exe" \
  tools/cheats/mgba_cheat_ref.c -I"$S/include" -I"$S/src" -I"$B/include" "$B/libmgba.a" \
  -lws2_32 -lshlwapi -lole32 -luuid -lm
echo "built $B/ref.exe"
