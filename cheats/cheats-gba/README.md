# cheats-gba

Decoders for raw, GameShark, GameShark Advance v3, Action Replay and Code Breaker codes. See `docs/research/CHEAT_FORMATS.md`.

- **Type:** pure Kotlin/JVM library.
- **Package:** `com.pocketverse.cheats.gba`. The module's public API lives in `com.pocketverse.cheats.gba.api`; everything else is `internal`.
- **May depend on:** cheats-core, core-*. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P4-2: `GameSharkCipher` (TEA cipher, both seed sets, reseed), `GameSharkDecoder` (plain and encrypted GameShark v1), `RawDecoder` (`AAAAAAAA:VV`), the `GbaOp` operation model. Pro Action Replay v3 (P4-3): `ParDecoder` and `GbaExecutor` (a port of mGBA's cheat loop). P4-4: `CodeBreakerDecoder` with `CodeBreakerCipher` (plain and encrypted), and `GbaFormatDetector` (raw / Code Breaker by shape, GameShark v1 vs PAR v3 and plain vs encrypted by mGBA's scoring; 88 % right on 160 synthetic cheats, so the UI shows the guess and lets the user override).
- **Conformance:** `MgbaConformanceTest` runs 670 scenarios (hand-written and seeded random: GameShark v1, PAR v3, Code Breaker, raw, plain and encrypted) through our decoders and executor and compares memory with what mGBA itself produced (`gba-expected.txt`). Regenerate with `tools/cheats/gen_gba_scenarios.py`, `tools/cheats/build_mgba_ref.sh` and `mgba_cheat_ref.c`; see `tools/README.md`.
- **Tables:** `src/main/resources/.../gameshark-tables.txt` is data extracted from mGBA (MPL-2.0, file keeps its notice). `tools/cheats/gba_cipher_reference.py` regenerates it and the test vectors.
- **Policy:** decoders follow mGBA, the core that runs the codes. Deliberate differences are listed in the `GameSharkDecoder` comment and in `docs/cheats/CONFORMANCE.md` (P4-9).
