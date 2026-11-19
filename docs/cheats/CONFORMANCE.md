# Cheat conformance matrix

What the cheat decoders and executors have been checked against, and what they have not. Format details are in `docs/research/CHEAT_FORMATS.md`; design decisions in `docs/architecture/CHEAT_ENGINE.md`. Anything not listed as checked here is **not proven**.

## The oracles

The emulator that runs a code is the reference, because that is what the player sees.

| Platform | Oracle | How it is run |
| --- | --- | --- |
| GBA | mGBA (`research/sources/mgba`, the build the libretro core uses) | `tools/cheats/build_mgba_ref.sh` builds mGBA's library for the PC; `tools/cheats/mgba_cheat_ref.c` feeds scenarios to its real cheat engine and prints the resulting memory, the lines mGBA accepted, its format guess, and (for Code Breaker) mGBA's own ciphertext. |
| DS | The libretro melonDS core's own `AREngine.cpp` (commit `66b5d2634c`, the build we ship) | `tools/cheats/build_melonds_ar_ref.sh` wraps it on a trivial RAM bus (4 MiB at `0x02000000`, mirrored); harness `melonds_ar_ref.cpp`. |

A scenario is: initial memory, a format, code lines, a button state, and the memory ranges to dump. The expected output was produced once by the harness and is committed; the JVM tests compare our decoders and executors with it.

| Scenario file | Expected output | Test |
| --- | --- | --- |
| `cheats-gba/src/test/resources/com/pocketverse/cheats/gba/gba-scenarios.txt` (670) | `gba-expected.txt` | `MgbaConformanceTest` |
| `cheats-nds/src/test/resources/com/pocketverse/cheats/nds/nds-scenarios.txt` (414) | `nds-expected.txt` | `MelonDsConformanceTest` |

Regenerate with `tools/cheats/gen_gba_scenarios.py` / `gen_nds_scenarios.py` and the pipes in `tools/README.md`. Both generators are seeded, so the files are reproducible. The scenarios are hand-written edge cases plus seeded random ones.

## Results (last run, `./gradlew check`)

### GBA against mGBA: 670 scenarios

| Format | Scenarios (hand / random) | Notes |
| --- | --- | --- |
| Raw `addr:val` (`vba`) | 21 (1 / 20) | |
| GameShark v1, plain (`gs1raw`) | 67 (7 / 60) | |
| GameShark v1, encrypted (`gs1`) | 30 (0 / 30) | Lines encrypted with the cipher tables, checked against mGBA's own C. |
| Pro Action Replay v3, plain (`par3raw`) | 238 (16 / 222) | Largest set: blocks, else, slides, indirect, button, fills. |
| Pro Action Replay v3, encrypted (`par3`) | 30 (0 / 30) | |
| Code Breaker, plain (`cb`) | 43 (2 / 41) | |
| Code Breaker, encrypted (`cbenc`) | 61 (1 / 60) | Encrypted by mGBA's own state (the harness includes `codebreaker.c` and inverts its decrypt). Each must also decode to the same operations as its plain lines. |
| Format detection (`auto`) | 180 | Not run as cheats; see below. |

Outcome of the 490 non-detection scenarios: **383 compared** (decoded, executed, memory identical to mGBA's byte for byte), **100 rejected by both** (mGBA refused the line; we refuse the same first line), **7 refused by us only** on purpose (`strict`, below). Zero differences.

### DS against the melonDS core: 414 scenarios

400 seeded random and 14 hand-written. Every one decoded and executed with memory identical to the core's. 23 of them contain an opcode the core stops at (`C4` and the unused opcodes); these decode to `Unsupported` with a warning and everything before it still runs, as in the core.

## Operation coverage

Operation kinds that appeared in the 383 compared GBA scenarios, with the count of operations (a scenario holds several). A blank means no scenario produced it in that format.

| GBA format | Write | Fill (slide) | IndirectWrite | Add | And | Or | If | IfButton |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Raw | 45 | | | | | | | |
| GameShark v1 plain | 185 | | | | | | 59 | 19 |
| GameShark v1 encrypted | 74 | | | | | | 22 | 9 |
| PAR v3 plain | 134 | 90 | 56 | 61 | | | 171 | 32 |
| PAR v3 encrypted | 11 | 6 | 1 | 3 | | | 16 | 4 |
| Code Breaker plain | 96 | 14 | | 6 | 9 | 13 | 39 | |
| Code Breaker encrypted | 124 | 14 | | 22 | 19 | 15 | 60 | |

Reading it: GameShark v1 and PAR v3 have no And or Or operation in their format, so those cells are empty by design. GameShark group writes decode to several `Write` operations. Code Breaker has no button forms except the `D0000020` key test, which decodes to a condition and is counted under `If`.

| DS operation | Count | DS operation | Count |
| --- | --- | --- | --- |
| Write (8, 16, 32 bit) | 648 | StoreData / LoadData | 129 / 108 |
| If / IfMasked / IfCounter | 186 / 179 / 32 | SetData / AddData | 77 / 60 |
| EndIf | 160 | SetOffset / LoadOffset / StoreOffset / AddOffset | 51 / 60 / 37 / 134 |
| For / Next / NextFlush | 86 / 43 / 43 | CopyIn / CopyMem | 84 / 53 |
| Unsupported (core stops) | 23 | | |

## Format detection

`GbaFormatDetector` is checked two ways:

- `detectLikeMgba` (first line only, mGBA's own scoring) gives mGBA's answer on **all 180** auto scenarios.
- `detect` (sums three lines, treats a `DEADFACE` reseed as proof) picks the family the codes were written in for **88.1 %** of 160 synthetic cheats; the first line alone gets 86.3 %. The synthetic cheats are random lines of each family, so this is a floor for ambiguous codes, not a figure for real cheat lists. The player can always override the type.

## Deliberate refusals (`strict`)

Where mGBA or the melonDS core accepts a line and then runs it wrongly or swallows the next line, the decoder refuses it and says why. The 7 strict refusals in the run are from these; the tests require every refusal on a scenario mGBA accepted to carry `strict`.

| Format | Refused | mGBA behaviour |
| --- | --- | --- |
| GameShark v1 | group write with count 0; selector above 3 in a condition; group write missing its addresses | undefined or wrong write |
| GameShark v1 | `001DC0DE` ID line is recorded as the game code and does nothing | mGBA runs it as a write |
| PAR v3 | block never closed; special line with an unknown function; fill, button or ROM patch missing its value line; width field 3 on a write | condition ignored / undefined |
| Code Breaker | super code with count 0; data lines missing at the end of a super code or slide | undefined |
| DS | `Ex` code missing its data lines; more than 64 lines (the core's buffer) | the core overruns its buffer |

## Choices where emulators disagree

`CHEAT_FORMATS.md` section 8 lists nine behaviours on which mGBA, VBA-M and gpSP differ. Because mGBA runs GBA cheats in our app, the decoders and executor **follow mGBA** in every case. A code written for another emulator can therefore behave differently here.

| # | Behaviour | We do |
| --- | --- | --- |
| 1 | PAR/GSA v3 IO writes (`C6`/`C7`) | mGBA: 1 and 2 bytes (VBA-M: 16 and 32 bit). Hardware behaviour unverified. |
| 2 | Code Breaker `D` and GameShark button tests | mGBA: `D0000020` only, all masked keys down |
| 3 | GameShark group write | mGBA's behaviour; count 0 refused |
| 4 | GameShark `E` range-if | mGBA's behaviour |
| 5 | Code Breaker `E` add | mGBA's behaviour (16-bit add) |
| 6 | PAR v3 address mask | 20 bits (mGBA) |
| 7 | GameShark ID line `001DC0DE` | recorded, skipped (stricter than mGBA) |
| 8 | DS nested IF inside a false IF | the melonDS core's behaviour, verified by the 414 scenarios (including a hand-written nested case) |
| 9 | DS `C5` counter, `C4` | `C5` implemented as the core does; `C4` stops the code as in the core |

The libretro melonDS core is older than upstream melonDS: D4 is a plain add, and an `if` reads its address with no offset. We follow the core we ship, not upstream.

## Applier (P4-7) and screen (P4-8)

These are tested without an emulator:

- `GbaCorePlannerTest` (7): raw lines rewritten as Code Breaker writes leave the same memory as the raw decoder (checked with our own executor, so it relies on the Code Breaker decoder matching mGBA, which section above checks), one family at a time, wrong-family and wrong-detection skips, ROM-range raw lines skipped, single master code, disabled and other-platform cheats ignored.
- `NdsCorePlannerTest` (2), `SupportTest` (padding to 128, per-frame flag), `PlayerControllerTest` (codes reach the engine and a new engine), `CheatsControllerTest` (6).

**On the phone (moto g34, `CheatApplyTest` in `engine-libretro`, run with `connectedDebugAndroidTest`):** a synthetic GBA ROM and a synthetic DS ROM that only loop. A cheat planned by `GbaCorePlanner` / `NdsCorePlanner` writes its marker into memory on the real core (seen in the core's saved state, absent before), and after a state saved before the cheat is loaded the cheat puts the marker back by itself. Both pass. The cheat screen was also driven by hand for a GBA game: open from the pause menu, paste a raw code, type detected as raw and "decodes", toggle, saved across a restart, delete.

**Not proven:** a real game's cheat doing what its name says (no known-good code was available); the DS per-frame cost with many or long cheats and in heavy scenes. With one 1-line cheat on a real DS game (Sacred Gold, at its "communication error" screen) the emulator used 52 to 58 % of one core, against 52 to 57 % without it (4 samples of 2 s each: within noise). The DS cheat screen was driven by hand: paste, type shown as Action Replay DS, toggle, delete.

## What is not covered by an oracle

- **Master-code hooks** (GBA): decoded and recorded; mGBA's hook mechanism was not part of the scenarios, and we do not emulate it. See `docs/KNOWN_LIMITATIONS.md`.
- **IO writes and ROM patches** (PAR v3, raw ROM-range lines): checked for shape and for what mGBA accepts, not for memory effect (the harness RAM covers EWRAM and IWRAM only).
- **Cipher seeds 1 to 3** of the GameShark v1 / PAR v3 sets: used through the vectors generated from mGBA's own C code (`tools/cheats/verify_gba_cipher.sh`), not hand-checked. The vectors match.
- **File formats**: `.mch`, melonDS-Android XML and R4 `usrcheat.dat` were checked only against files built by hand from the documented layouts. No real database was available. Plain text and libretro `.cht` import/export are covered by round-trip tests.
- **Real cheat lists**: all scenarios are synthetic or hand-written. No commercial cheat database was used.
- **Hardware**: every oracle is an emulator. Nothing here says a code does the same on a real cartridge.

## Rerunning

```
./gradlew :cheats:cheats-gba:test :cheats:cheats-nds:test
```

The tests print `scenarios=… compared=… rejectedByBoth=… strictRefusals=…`, the operation coverage, and the detection accuracy (visible in `build/test-results/test/*.xml`). To regenerate expected output, build the harnesses (`tools/cheats/build_mgba_ref.sh`, `build_melonds_ar_ref.sh`; both need cmake or g++, ninja and gcc) and follow `tools/README.md`.
