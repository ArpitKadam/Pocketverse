// SPDX-License-Identifier: GPL-3.0-only
// Stand-in for melonDS's NDS.h: just the bus calls AREngine.cpp uses. The bus itself lives in melonds_ar_ref.cpp.
#pragma once
#include "types.h"

namespace NDS
{
extern int ConsoleType;
u8 ARM7Read8(u32 addr);
u16 ARM7Read16(u32 addr);
u32 ARM7Read32(u32 addr);
void ARM7Write8(u32 addr, u8 val);
void ARM7Write16(u32 addr, u16 val);
void ARM7Write32(u32 addr, u32 val);
}
