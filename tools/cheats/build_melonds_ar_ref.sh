#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Builds the Action Replay DS reference harness (melonds_ar_ref.cpp) around the libretro melonDS core's own
# AREngine.cpp into research/build/ndsar/ar_ref.exe. Needs g++ (CXX) and the clone in research/sources/melonds-libretro.
# Run from the repository root.
set -euo pipefail
CXX=${CXX:-g++}
S=research/sources/melonds-libretro/src
B=research/build/ndsar
mkdir -p "$B"
# AREngine.cpp includes its own directory's NDS.h first, so build from copies next to the shims.
cp "$S/AREngine.cpp" "$S/AREngine.h" "$S/ARCodeFile.h" "$S/types.h" "$B/"
cp tools/cheats/ndsar-shim/*.h "$B/"
"$CXX" -O1 -std=c++17 -I"$B" -o "$B/ar_ref.exe" "$B/AREngine.cpp" tools/cheats/melonds_ar_ref.cpp
echo "built $B/ar_ref.exe"
