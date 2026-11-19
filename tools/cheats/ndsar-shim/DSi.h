// SPDX-License-Identifier: GPL-3.0-only
// Stand-in for melonDS's DSi.h; AREngine.cpp only touches these on a DSi console, which the harness never selects.
#pragma once
#include "NDS.h"

namespace DSi
{
inline u8 ARM7Read8(u32 a) { return NDS::ARM7Read8(a); }
inline u16 ARM7Read16(u32 a) { return NDS::ARM7Read16(a); }
inline u32 ARM7Read32(u32 a) { return NDS::ARM7Read32(a); }
inline void ARM7Write8(u32 a, u8 v) { NDS::ARM7Write8(a, v); }
inline void ARM7Write16(u32 a, u16 v) { NDS::ARM7Write16(a, v); }
inline void ARM7Write32(u32 a, u32 v) { NDS::ARM7Write32(a, v); }
}
