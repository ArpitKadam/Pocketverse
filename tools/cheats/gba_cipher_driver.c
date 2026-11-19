// SPDX-License-Identifier: GPL-3.0-only
// Driver appended to mGBA's cipher code by verify_gba_cipher.sh. Prints the same lines as gameshark-vectors.txt.
int main(void) {
	char kind[32], fam[8]; char line[256];
	const uint32_t par3[4] = { 0x7AA9648F, 0x7FAE6994, 0xC0EFAAD5, 0x42712C57 };
	while (fgets(line, sizeof line, stdin)) {
		unsigned a, b, c, d, p; uint32_t s[4], o1, o2;
		if (sscanf(line, "%31s %7s", kind, fam) < 2) continue;
		int v3 = !strcmp(fam, "v3");
		memcpy(s, v3 ? par3 : GBACheatGameSharkSeeds, sizeof s);
		const uint8_t *t1 = v3 ? _par3T1 : _gsa1T1, *t2 = v3 ? _par3T2 : _gsa1T2;
		if (!strcmp(kind, "cipher") && sscanf(line, "%*s %*s %x %x", &a, &b) == 2) {
			o1 = a; o2 = b; GBACheatEncryptGameShark(&o1, &o2, s);
			printf("cipher %s %08X %08X %08X %08X\n", fam, a, b, o1, o2);
		} else if (!strcmp(kind, "reseed") && sscanf(line, "%*s %*s %x", &p) == 1) {
			GBACheatReseedGameShark(s, p, t1, t2);
			printf("reseed %s %04X %08X %08X %08X %08X\n", fam, p, s[0], s[1], s[2], s[3]);
		} else if (!strcmp(kind, "cipher-reseeded") && sscanf(line, "%*s %*s %x %x %x", &p, &a, &b) == 3) {
			GBACheatReseedGameShark(s, p, t1, t2);
			o1 = a; o2 = b; GBACheatEncryptGameShark(&o1, &o2, s);
			printf("cipher-reseeded %s %04X %08X %08X %08X %08X\n", fam, p, a, b, o1, o2);
		}
	}
	return 0;
}
