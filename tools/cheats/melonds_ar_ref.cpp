// SPDX-License-Identifier: GPL-3.0-only
// Reference harness: runs Action Replay DS scenarios through the libretro melonDS core's real AREngine::RunCheat on a
// trivial bus (4 MiB of main RAM at 0x02000000, mirrored; everything else reads 0 and ignores writes).
// Input is the scenario format of mgba_cheat_ref.c (scenario / init / line / dump / end; "line AAAAAAAA BBBBBBBB").
#include <cstdio>
#include <cstring>
#include <cstdlib>
#include <string>
#include <vector>
#include "NDS.h"
#include "AREngine.h"
#include "ARCodeFile.h"

// The libretro tree declares this in libretro/utils.h; the function itself is in AREngine.cpp.
namespace AREngine { void RunCheat(ARCode& arcode); }

static u8 ram[0x400000];

namespace NDS
{
int ConsoleType = 0;
static u8* cell(u32 a) { return (a >> 24) == 2 ? &ram[a & 0x3FFFFF] : nullptr; }
u8 ARM7Read8(u32 a) { u8* c = cell(a); return c ? *c : 0; }
u16 ARM7Read16(u32 a) { return ARM7Read8(a) | (ARM7Read8(a + 1) << 8); }
u32 ARM7Read32(u32 a) { return ARM7Read16(a) | (ARM7Read16(a + 2) << 16); }
void ARM7Write8(u32 a, u8 v) { if (u8* c = cell(a)) *c = v; }
void ARM7Write16(u32 a, u16 v) { ARM7Write8(a, v); ARM7Write8(a + 1, v >> 8); }
void ARM7Write32(u32 a, u32 v) { ARM7Write16(a, v); ARM7Write16(a + 2, v >> 16); }
}

int main()
{
    char buf[8192];
    std::string name;
    std::vector<std::string> inits, lines, dumps;
    while (fgets(buf, sizeof buf, stdin))
    {
        buf[strcspn(buf, "\r\n")] = 0;
        if (!strncmp(buf, "scenario ", 9)) { name = buf + 9; inits.clear(); lines.clear(); dumps.clear(); }
        else if (!strncmp(buf, "init ", 5)) inits.push_back(buf + 5);
        else if (!strncmp(buf, "line ", 5)) lines.push_back(buf + 5);
        else if (!strncmp(buf, "dump ", 5)) dumps.push_back(buf + 5);
        else if (!strcmp(buf, "end"))
        {
            memset(ram, 0, sizeof ram);
            for (auto& s : inits)
            {
                unsigned addr; char hex[4096];
                sscanf(s.c_str(), "%x %4095s", &addr, hex);
                for (size_t k = 0; k + 1 < strlen(hex); k += 2) { unsigned b; sscanf(hex + k, "%2x", &b); NDS::ARM7Write8(addr + k / 2, b); }
            }
            ARCode code;
            memset(&code, 0, sizeof code);
            code.Enabled = true;
            for (auto& s : lines)
            {
                unsigned a, b;
                sscanf(s.c_str(), "%8x %8x", &a, &b);
                if (code.CodeLen + 2 <= 2 * 64) { code.Code[code.CodeLen++] = a; code.Code[code.CodeLen++] = b; }
            }
            AREngine::Reset();
            AREngine::RunCheat(code);
            for (auto& d : dumps)
            {
                unsigned addr, len;
                sscanf(d.c_str(), "%x %u", &addr, &len);
                printf("%s dump %08X ", name.c_str(), addr);
                for (unsigned k = 0; k < len; ++k) printf("%02X", NDS::ARM7Read8(addr + k));
                printf("\n");
            }
        }
    }
    return 0;
}
