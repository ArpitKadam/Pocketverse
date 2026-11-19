# cheats-nds

Action Replay DS decoder and applier. See `docs/research/CHEAT_FORMATS.md`.

- **Type:** pure Kotlin/JVM library.
- **Package:** `com.pocketverse.cheats.nds`. The module's public API lives in `com.pocketverse.cheats.nds.api`; everything else is `internal`.
- **May depend on:** cheats-core, core-*. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P4-5: `ArDecoder` (canonical lines to `ArOp`), `ArExecutor` (a port of the libretro melonDS core's `AREngine::RunCheat`, run against an `NdsMemory`). `MelonDsConformanceTest` runs 414 scenarios (hand-written and seeded random) and compares main RAM with what the core's own code produced (`nds-expected.txt`). Regenerate with `tools/cheats/gen_nds_scenarios.py` and `tools/cheats/build_melonds_ar_ref.sh`.
- **Which melonDS:** the core we ship is older than upstream melonDS. D4 is a plain add (no sub-operations), an `if` reads its address without the offset, and the code buffer holds 64 lines. `docs/research/CHEAT_FORMATS.md` section 3.3 describes upstream; this module follows the shipped core.
- **Files (P4-6):** `MchFile` (melonDS `.mch`, import and export), `CodeListXml` (melonDS-Android XML databases; DOCTYPE and entities refused), `R4Database` (`usrcheat.dat`, import only, reads one game at a time with every offset checked). Verified against hand-built files from the documented layouts; no real database was available, so treat the first real `usrcheat.dat` as a test.
- **Not supported:** GameShark DS and Code Breaker DS (no source documents them), `C4`, `DF` bus switching.
