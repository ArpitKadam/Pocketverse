# Cheat engine design (Phase 4)

Scope: GameShark, Action Replay and Code Breaker codes for GBA games, Action Replay codes for NDS games. Script games (`.exe`-style) get engine-native cheats in Phase 5 (`cheats-script`) and are not covered here. Format details and sources: `docs/research/CHEAT_FORMATS.md`.

## Layers

| Layer | Module | Holds |
| --- | --- | --- |
| Model | `core-model` | `CheatEntry`, `CodeFormat`, `CheatOrigin`, `GameKey`. `rawLines` is the source of truth; nothing decoded is stored. |
| Text | `cheats-core` | `CheatText`: pasted text to named cheats of canonical code lines; shape checks per platform. Later: storage and file import/export. |
| Decoders | `cheats-gba`, `cheats-nds` | Canonical lines to a typed operation list (or a plain-language decode error). Pure Kotlin, unit-tested against vectors. |
| Applier | `engine-api` hook + `engine-libretro` | Gets cheats into the running core. |
| UI | `feature-cheats` | One screen per game. |

## What the cores give us (checked, P4-1)

- LibretroDroid 0.14.0 exposes `GLRetroView.setCheat(index, enabled, code, ...)` and nothing for reading or writing emulated memory. So cheats reach a core only as code text through `retro_cheat_set`.
- **mGBA** keeps its own cheat device and re-applies it every frame. It takes GameShark v1, Pro Action Replay v3, Code Breaker and raw lines, and auto-detects the family from the first 16-digit line. `retro_cheat_set` ignores `index` and `enabled`, so changing one cheat means reset and re-add of all enabled ones.
- **libretro melonDS** (`66b5d2634c`) is older than upstream melonDS: D4 is a plain add, `if` ignores the offset, and `ARCode` holds 64 lines. `retro_cheat_set` does not check the length, so a longer code overruns the buffer in the core, and it copies 128 bytes from the code string for the name, so the applier must pass a buffer of at least 128 bytes. `retro_cheat_reset` does nothing, and `retro_cheat_set` runs the Action Replay code **once, immediately**, and returns for disabled codes. A real Action Replay re-runs every frame, so a host that calls it once only gets a one-shot write.

## Decisions so far

1. **Decode in our own modules, apply through the core.** The decoders exist for validation, display, and the conformance matrix (CLAUDE.md 8.1). The core still runs the code, because there is no memory API.
2. **GBA family is decided once, shown, and overridable.** `GbaFormatDetector` guesses it (mGBA's scoring, summed over the first three lines, 88 % right on synthetic cheats) and the choice is stored in `CheatEntry.format`.
   **Never guessed at apply time.** mGBA's auto-detect scores the first line only. The stored `CodeFormat` (set by detection plus user override) decides; the applier hands the core lines it will classify the same way, or the decoder re-emits plain-text equivalents (raw lines) when the family is ambiguous. Settled in P4-7: `GbaCorePlanner` skips a cheat whose chosen family mGBA would not detect (see "Applying").
3. **NDS needs a per-frame call.** Settled in P4-7: the runtime sets every enabled code again on each `FrameRendered` event (see "Applying"). A core patch in `tools/patches/` stays as the fallback if the phone check shows a cost.
4. **Master codes and hooks are recorded, not emulated** for GBA. Cheats are applied once per frame. Games that rely on the hook go in `docs/KNOWN_LIMITATIONS.md` when the first one is found.
5. **Decoders follow mGBA** (the core that runs GBA codes), so what we show matches what happens. Where mGBA is undefined or swallows lines (group write counts 0 and 1, selectors above 3, ID lines) the decoder is stricter or skips, and says so in its comment.
6. **mGBA is the oracle.** `tools/cheats/` builds mGBA for the PC and runs scenarios through its real cheat engine; our decoders and executor must reproduce its memory exactly (`MgbaConformanceTest`). Lines we refuse although mGBA accepts are marked `strict` and listed in `ParDecoder` / `GameSharkDecoder`.
7. **Disagreements between emulators** (`CHEAT_FORMATS.md` section 8) are resolved case by case in the decoder tasks and each choice is listed in `docs/cheats/CONFORMANCE.md`.

## Storage and files (P4-6)

`<game>/cheats/cheats.json` (`{ schemaVersion, cheats[] }`, one `CheatEntry` each; a newer schema is refused and never overwritten; a damaged entry is skipped and reported) plus `originals/` with imported files untouched (name sanitised, never overwritten). Import: plain text, libretro `.cht` (RetroArch memory-search entries skipped), melonDS `.mch`, melonDS-Android XML, R4 `usrcheat.dat` (keyed by game code and the NOT-CRC32 of the ROM's first 512 bytes). Export: plain text, libretro `.cht`, `.mch`. Not done: DeSmuME `.dct`, NooDS `.cht`, EZ Flash `.cht`, encrypted `usrcheat.dat`, VBA-M binary lists.

## Applying (P4-7)

`EngineRuntime.setCheatCodes(codes)` (no effect unless `EngineCapabilities.memoryCheats`) replaces the cheats the engine keeps applied. The caller builds the strings with a planner, which also reports the enabled cheats the core cannot run:

- `GbaCorePlanner.plan(cheats)` and `NdsCorePlanner.plan(cheats)` return a `CorePlan(codes, skipped)`; each skip has a plain-language reason for the cheat screen. Only enabled cheats of the right platform are looked at; a cheat that does not decode cleanly is skipped with the decoder's reason.
- **GBA (mGBA).** `retro_cheat_set` takes 12 and 16 digit lines only, adds every cheat to one shared set, and reads all 16 digit lines of that set in the family it detects from the first line. The plan therefore (1) rewrites raw `AAAAAAAA:VV` lines as plain Code Breaker writes (`3AAAAAAA 00VV`, `8AAAAAAA VVVV`; checked equal to the raw decoder's memory in `GbaCorePlannerTest`), and skips raw lines in the ROM range (a patch, not a write); (2) runs one 16 digit family: the first cheat whose chosen format is what mGBA detects for it decides, and cheats of another family, or of a format mGBA would detect differently, are skipped; (3) puts plain lines first and keeps one Code Breaker seed (`9...`) cheat, after which the other Code Breaker lines are taken as encrypted. The runtime calls `retro_cheat_reset` and adds all codes on every change; mGBA re-runs them each frame itself.
- **DS (melonDS core).** `retro_cheat_set` runs a code once, immediately, and `retro_cheat_reset` does nothing, so the runtime sets every code again on each frame the view draws (LibretroDroid's `FrameRendered`, one per GL draw), with the string padded to 128 characters (the core copies 128 bytes for a name). Both calls take LibretroDroid's core lock, so they never run inside a frame. A code longer than 64 lines is skipped (the core would overrun its buffer). **No core patch is needed** if the phone check shows the call keeps up; `tools/patches/` stays as the fallback.
- Not applied by either route: GBA ROM patches and master-code hooks (recorded only, decision 4), DS cheats the core refuses.

Device check (open): a cheat enabled on the phone must hold a value for GBA and DS, and the per-frame DS calls must not cost frames.
