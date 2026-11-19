#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Compiles mGBA's real GameShark/PAR cipher code (extracted from the clone in research/sources/mgba) with our driver
# and checks that it reproduces cheats-gba's gameshark-vectors.txt. Needs a C compiler: CC=gcc (default).
# Run from the repository root.
set -euo pipefail
CC=${CC:-gcc}
M=research/sources/mgba/src/gba/cheats
V=cheats/cheats-gba/src/test/resources/com/pocketverse/cheats/gba/gameshark-vectors.txt
W=$(mktemp -d)
a=$(grep -n '^const uint32_t GBACheatGameSharkSeeds' $M/gameshark.c | cut -d: -f1)
b=$(grep -n '^void GBACheatSetGameSharkVersion' $M/gameshark.c | cut -d: -f1)
p1=$(grep -n '^static const uint8_t _par3T1' $M/parv3.c | cut -d: -f1)
p2=$(grep -n '^static const uint8_t _par3T2' $M/parv3.c | cut -d: -f1)
{
  printf '#include <stdint.h>\n#include <stdio.h>\n#include <string.h>\n'
  sed -n "${a},$((b-1))p" $M/gameshark.c
  sed -n "${p1},$((p2+17))p" $M/parv3.c
  cat tools/cheats/gba_cipher_driver.c
} > "$W/ref.c"
"$CC" -O1 -o "$W/ref" "$W/ref.c"
"$W/ref" < "$V" > "$W/out.txt"
grep -v '^#\|^tables' "$V" | diff --strip-trailing-cr - "$W/out.txt"
echo "OK: $(wc -l < "$W/out.txt") vectors match mGBA's own code"
