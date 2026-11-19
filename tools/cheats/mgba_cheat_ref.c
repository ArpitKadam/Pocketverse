// SPDX-License-Identifier: GPL-3.0-only
// Reference harness: runs cheat scenarios through mGBA's real cheat engine and prints the resulting memory.
// Built by build_mgba_ref.sh against a host build of mGBA. Input and output formats: docs/cheats/CONFORMANCE.md.
//
//   scenario NAME            start a scenario (fresh core)
//   format F                 gs1 | gs1raw | par3 | par3raw | cb | vba | auto
//   button 0|1               cheat button state
//   init ADDR HEXBYTES       write bytes to memory before the cheat runs
//   line CODE                add a code line (result recorded)
//   dump ADDR LEN            memory to print after one refresh
//   end                      run it
#include <mgba/core/cheats.h>
#include <mgba/core/core.h>
#include <mgba/gba/core.h>
#include <mgba/internal/gba/cheats.h>
#include "gba/cheats/gameshark.h"
#include "gba/cheats/parv3.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define MAX_LINES 512
#define MAX_DUMPS 16

static void run(const char* name, const char* format, int button, char inits[][2048], int nInits, char lines[][64], int nLines,
                unsigned dumpAddr[], unsigned dumpLen[], int nDumps) {
	struct mCore* core = GBACoreCreate();
	core->init(core);
	mCoreInitConfig(core, NULL);
	struct mCheatDevice* device = core->cheatDevice(core);
	struct mCheatSet* set = device->createSet(device, NULL);
	enum GBACheatType type = GBA_CHEAT_AUTODETECT;
	if (!strcmp(format, "gs1")) { GBACheatSetGameSharkVersion((struct GBACheatSet*) set, GBA_GS_GSAV1); type = GBA_CHEAT_GAMESHARK; }
	else if (!strcmp(format, "gs1raw")) { GBACheatSetGameSharkVersion((struct GBACheatSet*) set, GBA_GS_GSAV1_RAW); type = GBA_CHEAT_GAMESHARK; }
	else if (!strcmp(format, "par3")) { GBACheatSetGameSharkVersion((struct GBACheatSet*) set, GBA_GS_PARV3); type = GBA_CHEAT_PRO_ACTION_REPLAY; }
	else if (!strcmp(format, "par3raw")) { GBACheatSetGameSharkVersion((struct GBACheatSet*) set, GBA_GS_PARV3_RAW); type = GBA_CHEAT_PRO_ACTION_REPLAY; }
	else if (!strcmp(format, "cb")) type = GBA_CHEAT_CODEBREAKER;
	else if (!strcmp(format, "vba")) type = GBA_CHEAT_VBA;
	core->reset(core);
	for (int i = 0; i < nInits; ++i) {
		unsigned addr; char hex[2048];
		sscanf(inits[i], "%x %2047s", &addr, hex);
		for (size_t k = 0; k + 1 < strlen(hex); k += 2) {
			unsigned b; sscanf(hex + k, "%2x", &b);
			core->busWrite8(core, addr + k / 2, (uint8_t) b);
		}
	}
	// mGBA logs rejected codes to stdout; collect the results first so they stay on one line.
	char results[MAX_LINES + 1];
	for (int i = 0; i < nLines; ++i) results[i] = set->addLine(set, lines[i], type) ? '1' : '0';
	results[nLines] = 0;
	printf("%s add %s\n", name, results);
	mCheatPressButton(device, button);
	mCheatRefresh(device, set);
	for (int i = 0; i < nDumps; ++i) {
		printf("%s dump %08X ", name, dumpAddr[i]);
		for (unsigned k = 0; k < dumpLen[i]; ++k) printf("%02X", core->rawRead8(core, dumpAddr[i] + k, -1));
		putchar('\n');
	}
	mCheatSetDeinit(set);
	mCoreConfigDeinit(&core->config);
	core->deinit(core);
}

int main(void) {
	static char inits[MAX_LINES][2048];
	static char lines[MAX_LINES][64];
	unsigned dumpAddr[MAX_DUMPS], dumpLen[MAX_DUMPS];
	char buf[4096], name[128] = "", format[16] = "auto";
	int nInits = 0, nLines = 0, nDumps = 0, button = 0;
	while (fgets(buf, sizeof buf, stdin)) {
		buf[strcspn(buf, "\r\n")] = 0;
		if (!strncmp(buf, "scenario ", 9)) { strncpy(name, buf + 9, 127); strcpy(format, "auto"); nInits = nLines = nDumps = button = 0; }
		else if (!strncmp(buf, "format ", 7)) strncpy(format, buf + 7, 15);
		else if (!strncmp(buf, "button ", 7)) button = atoi(buf + 7);
		else if (!strncmp(buf, "init ", 5) && nInits < MAX_LINES) strncpy(inits[nInits++], buf + 5, 2047);
		else if (!strncmp(buf, "line ", 5) && nLines < MAX_LINES) strncpy(lines[nLines++], buf + 5, 63);
		else if (!strncmp(buf, "dump ", 5) && nDumps < MAX_DUMPS) { sscanf(buf + 5, "%x %u", &dumpAddr[nDumps], &dumpLen[nDumps]); ++nDumps; }
		else if (!strcmp(buf, "end")) run(name, format, button, inits, nInits, lines, nLines, dumpAddr, dumpLen, nDumps);
	}
	return 0;
}
