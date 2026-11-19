// SPDX-License-Identifier: GPL-3.0-only
// Reference harness: runs cheat scenarios through mGBA's real cheat engine and prints the resulting memory.
// Built by build_mgba_ref.sh against a host build of mGBA. Input and output formats: docs/cheats/CONFORMANCE.md.
//
//   scenario NAME            start a scenario (fresh core)
//   format F                 gs1 | gs1raw | par3 | par3raw | cb | cbenc | vba | auto
//                            cbenc: lines are plain; the harness encrypts them with mGBA's own Code Breaker state (the
//                            first 9xxxxxxx line seeds it) and prints the ciphertext as "NAME cipher LINE" records.
//                            auto: lines are not added (a decoded master code would crash a core without a ROM); prints
//                            "NAME detect N", the GameShark version mGBA's autodetect picks for the first line (1 = GS v1,
//                            2 = GS v1 raw, 3 = PAR v3, 4 = PAR v3 raw). The selection below is a copy of the glue in
//                            GBACheatAddAutodetect (static in mGBA); the scoring functions it calls are mGBA's own.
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
// Included (not linked) to reach mGBA's static Code Breaker reseed and decrypt, which the encryptor below inverts.
#include "gba/cheats/codebreaker.c"
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define MAX_LINES 512
#define MAX_DUMPS 16

static void cbEncrypt(struct GBACheatSet* c, uint32_t* op1, uint16_t* op2) {
	uint8_t b[6], a[6];
	*op1 ^= c->cbSeeds[2];
	*op2 ^= (uint16_t) c->cbSeeds[3];
	_cbLoadByteswap(b, *op1, *op2);
	uint8_t m = (uint8_t) c->cbMaster, m8 = (uint8_t) (c->cbMaster >> 8);
	// Undo the rolling xor: it was a[i] = b[i] ^ m8 ^ b[i+1] (i<5), a[5] = b[5] ^ m8, then c[0] = a[0] ^ m, c[i] = a[i] ^ m ^ a[i-1].
	a[0] = b[0] ^ m;
	for (int i = 1; i < 6; ++i) a[i] = b[i] ^ m ^ a[i - 1];
	b[5] = a[5] ^ m8;
	for (int i = 4; i >= 0; --i) b[i] = a[i] ^ m8 ^ b[i + 1];
	_cbStoreByteswap(b, op1, op2);
	*op1 ^= c->cbSeeds[0];
	*op2 ^= (uint16_t) c->cbSeeds[1];
	_cbLoadByteswap(b, *op1, *op2);
	// Undo the bit swaps (they ran from the last index down to 0).
	for (int i = 0; i < 0x30; ++i) {
		int j = c->cbTable[i];
		uint8_t x = (b[i >> 3] >> (i & 7)) & 1, y = (b[j >> 3] >> (j & 7)) & 1;
		b[i >> 3] = (b[i >> 3] & ~(1 << (i & 7))) | (y << (i & 7));
		b[j >> 3] = (b[j >> 3] & ~(1 << (j & 7))) | (x << (j & 7));
	}
	_cbStoreByteswap(b, op1, op2);
}

static int detectVersion(uint32_t op1, uint32_t op2) {
	uint32_t o1 = op1, o2 = op2;
	int next, best = INT_MIN, version = 0;
	GBACheatDecryptGameShark(&o1, &o2, GBACheatGameSharkSeeds);
	next = GBACheatGameSharkProbability(o1, o2);
	o1 = op1;
	o2 = op2;
	if (next > best) { best = next; version = GBA_GS_GSAV1; }
	GBACheatDecryptGameShark(&o1, &o2, GBACheatProActionReplaySeeds);
	next = GBACheatProActionReplayProbability(o1, o2);
	if (next > best) { best = next; version = GBA_GS_PARV3; }
	next = GBACheatGameSharkProbability(op1, op2);
	if (next > best) { best = next; version = GBA_GS_GSAV1_RAW; }
	next = GBACheatProActionReplayProbability(op1, op2);
	if (next > best) { best = next; version = GBA_GS_PARV3_RAW; }
	return version;
}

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
	if (!strcmp(format, "cbenc")) {
		type = GBA_CHEAT_CODEBREAKER;
		struct GBACheatSet scratch;
		memset(&scratch, 0, sizeof scratch);
		for (int i = 0; i < nLines; ++i) {
			unsigned a, b;
			sscanf(lines[i], "%8x %4x", &a, &b);
			uint32_t o1 = a;
			uint16_t o2 = b;
			if (scratch.cbMaster) {
				cbEncrypt(&scratch, &o1, &o2);
				uint32_t d1 = o1;
				uint16_t d2 = o2;
				_cbDecrypt(&scratch, &d1, &d2);
				if (d1 != a || d2 != b) printf("%s ERROR encrypt does not round-trip at line %d\n", name, i);
			}
			printf("%s cipher %08X %04X\n", name, o1, o2);
			snprintf(lines[i], 64, "%08X %04X", o1, o2);
			if ((a >> 28) == 9) _cbReseed(&scratch, a, (uint16_t) b);
		}
	}
	for (int i = 0; i < nInits; ++i) {
		unsigned addr; char hex[2048];
		sscanf(inits[i], "%x %2047s", &addr, hex);
		for (size_t k = 0; k + 1 < strlen(hex); k += 2) {
			unsigned b; sscanf(hex + k, "%2x", &b);
			core->busWrite8(core, addr + k / 2, (uint8_t) b);
		}
	}
	if (!strcmp(format, "auto")) {
		unsigned a, b;
		sscanf(lines[0], "%8x %8x", &a, &b);
		printf("%s add\n%s detect %d\n", name, name, detectVersion(a, b));
		mCheatSetDeinit(set);
		mCoreConfigDeinit(&core->config);
		core->deinit(core);
		return;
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
