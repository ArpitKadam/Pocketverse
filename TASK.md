# TASK.md — Pocketverse backlog

Mode: gated. One task at a time; next starts on "Go for Task n".
Phase: 4 (cheat engine). Phases 0 to 3 done. Decision log: app licence = GPLv3 open source. No EXPLANATION.md (owner request).

| # | Task | Status |
| --- | --- | --- |
| 1 | Skeleton, `.gitignore`, `TASK.md`, `TOOLING.md`, read-only adb inventory | done, committed |
| 2 | Open-source alternatives matrix, licence compatibility matrix, `docs/licenses/DECISION.md` | done, committed |
| 3 | RE note + UI capture: John GBA Lite | done, committed |
| 4 | RE note + UI capture: MelonDS (upstream source first) | done, committed |
| 5 | RE note + UI capture: JoiPlay main | done, committed |
| 6 | RE note: JoiPlay Ren'Py plugin | done, committed |
| 7 | RE note: JoiPlay RPG Maker plugin (+ Ruffle runtime observation) | done, committed |
| 8 | `SYNTHESIS.md`, `CHEAT_FORMATS.md`, `UI_SPEC_GBA/NDS/PC.md`, module map revision, exit checklist | done, committed |
| 9 | Phase 0 follow-ups: owner answers applied (module map into CLAUDE.md, GPL-3.0-only, NDS control placement, PC scope, landscape captures) | done, committed |

## Task 1 acceptance

- [x] Folder skeleton under `docs/`, `research/`, `.re-workspace/`, `tools/`
- [x] `.gitignore` covers `DemoGames`, `research/`, `.re-workspace/`
- [x] Phone authorized, five packages found, versions recorded
- [x] `docs/research/re/TOOLING.md`
- [x] `docs/KNOWN_LIMITATIONS.md` seeded

Do not start Phase 1 until the Phase 0 exit checklist (CLAUDE.md §5.3) is reviewed.

## Phase 0 exit checklist (CLAUDE.md section 5.3)

- [x] Open-source comparison matrix and recommendations: `docs/research/OPEN_SOURCE_ALTERNATIVES.md`
- [x] Licence compatibility matrix and app licence: `docs/licenses/COMPATIBILITY_MATRIX.md`, `DECISION.md` (GPLv3; "only" vs "or later" still open)
- [x] Five RE notes plus synthesis: `docs/research/re/` (John GBA Lite, MelonDS, JoiPlay, Ren'Py plugin, RPG Maker plugin, `SYNTHESIS.md`)
- [x] Three UI specs written: `docs/design/UI_SPEC_GBA.md`, `UI_SPEC_NDS.md`, `UI_SPEC_PC.md` (owner review pending; `PARITY.md` is a Phase 6 deliverable)
- [x] Cheat-format research: `docs/research/CHEAT_FORMATS.md`
- [x] Module map revised: `docs/architecture/MODULE_MAP.md`
- [x] Owner has reviewed Phase 0 (answers received 2026-11-12; Phase 1 released)

## Phase 1 tasks (skeleton, storage, library DB)

| # | Task | Status |
| --- | --- | --- |
| P1-1 | `docs/architecture/STORAGE.md` decision, `meta.json` v1 schema, folder layout spec | done, committed |
| P1-2 | Gradle multi-module skeleton (all modules from CLAUDE.md section 6, empty with READMEs), version catalog, builds, `ARCHITECTURE.md`, SPDX header check | done, committed |
| P1-3 | `core-model`, `core-common`, `core-storage`: `GameFolder` API, folder creation, `meta.json` read/write, unit tests | done, committed |
| P1-4 | `core-database`: Room library index, rebuild from folders, tests | done, committed |
| P1-5 | `feature-library` + `app` wiring: empty library screen, folder layout created on import stub, instrumented test | done, committed |

Do not start P1-n+1 before "Go for P1-n+1".

## Phase 2 tasks (import pipeline and format detection, CLAUDE.md sections 7.2 and 7.3)

| # | Task | Status |
| --- | --- | --- |
| P2-1 | `feature-import`: `GameSource` abstraction and pure content-based `FormatDetector` (GBA, NDS headers; RPG Maker XP/VX/Ace, MV/MZ, Ren'Py folders; explicit rejection reasons), synthetic fixtures, checked against the owner's real files | done, committed |
| P2-2 | Cartridge import pipeline: hash, copy into `game/`, `meta.json`, free-space check, progress and cancellation; zip with one ROM | done, committed |
| P2-3 | Folder and archive import: manifest hash, tree copy, zip/7z unpack with password prompt hook, wrapper-folder handling | done, committed |
| P2-4 | App integration: pick file or folder (Storage Access Framework), import UI with progress and rejection reasons, delete-game flow | done, awaiting review |

Do not start P2-n+1 before "Go for P2-n+1".

## Phase 3 tasks (embedded GBA and NDS emulation, CLAUDE.md section 4)

| # | Task | Status |
| --- | --- | --- |
| P3-1 | `engine-api` contract (runtime, provider, capabilities, lifecycle) and `docs/architecture/ENGINE_API.md` | done, awaiting review |
| P3-2 | Hosting spike: build mGBA and melonDS libretro cores for arm64 with the NDK, confirm the LibretroDroid artifact and licence, run a ROM on the owner's phone and measure frame time | done, awaiting review (CPU share measured, not frame time) |
| P3-3 | `engine-libretro`: provider and runtime (load, run, pause, input, audio, SRAM save) for GBA | done, awaiting review |
| P3-4 | `feature-player`: in-game screen, on-screen pad (MelonDS placement), pause menu, wired from the library | done, awaiting review |
| P3-5 | Save states, state slots UI and autostate (resume, crash recovery) | done, awaiting review |
| P3-6 | NDS: dual-screen layouts, touch, BIOS handling (open-source replacement first) | done, awaiting review (real-BIOS check done 2026-11-19: with the owner's dumps the communication error is gone) |

Do not start P3-n+1 before "Go for P3-n+1".

## Phase 4 tasks (cheat engine for GBA and NDS, CLAUDE.md section 8)

Design and findings: `docs/architecture/CHEAT_ENGINE.md`. Format reference: `docs/research/CHEAT_FORMATS.md`.

| # | Task | Status |
| --- | --- | --- |
| P4-1 | Canonical cheat model (`core-model`), pasted-text parser in `cheats-core`, `CHEAT_ENGINE.md` (what the cores can do) | done, awaiting review |
| P4-2 | `cheats-gba`: GameShark/PAR cipher (tables, reseed), GameShark v1 and raw decoders, test vectors from a reference run | done, awaiting review (vectors checked against mGBA's own cipher code compiled with gcc) |
| P4-3 | `cheats-gba`: Pro Action Replay v3 decoder (writes, conditionals, blocks, slides), executor, mGBA conformance harness | done, awaiting review |
| P4-4 | `cheats-gba`: Code Breaker decoder (plain and encrypted) and GBA format detection | done, awaiting review |
| P4-5 | `cheats-nds`: Action Replay DS decoder and operation list | done, awaiting review |
| P4-6 | Cheat storage in the game's `cheats/` folder and import/export (text, libretro `.cht`, `.mch`, XML, `usrcheat.dat`) | done, awaiting review (DS database formats checked against hand-built files only) |
| P4-7 | Applier: `engine-api` cheat hook, libretro implementation for GBA and NDS, device check | done, awaiting review (device check passed on the phone: synthetic ROMs on both cores, DS cost with one cheat within noise; no real-game cheat) |
| P4-8 | `feature-cheats` UI (list, add and paste, toggle, folders, format indicator, decode errors) wired into the player menu | done, awaiting review (seen on the phone for GBA and DS; no file import, reorder or search) |
| P4-9 | `docs/cheats/CONFORMANCE.md` (format x opcode x vector x result) and limitations | done, awaiting review |

Do not start P4-n+1 before "Go for P4-n+1".

## Phase 5 tasks (`.exe`-style engines, CLAUDE.md sections 4 and 8.1)

Starting point: `docs/research/OPEN_SOURCE_ALTERNATIVES.md` (section 3: no licensed Android port of mkxp-z exists, no documented shared Ren'Py runtime) and `docs/KNOWN_LIMITATIONS.md`. Both engines are risky, so each gets a spike before any module is built. `engine-api` and the import detectors already exist (P2-1, P3-1).

| # | Task | Status |
| --- | --- | --- |
| P5-1 | Spike: build mkxp-z (Ruby 3.1 and its dependencies) for arm64 Android with the NDK, find what breaks, write `docs/research/PHASE5_SPIKE_MKXP.md` with a go/no-go and the porting list | done, awaiting review (mkxp-z not built: configure stops at SDL2_ttf PIC; Ruby 3.1.3 cross-built and run on the phone; go, high risk) |
| P5-2 | Spike: run Ren'Py from one shared runtime that loads an arbitrary game folder on the phone (RAPT and joiplay/renpy as reference), `docs/research/PHASE5_SPIKE_RENPY.md` | done, awaiting review (official 8.5.3 runtime built and run on the phone: a game in the external `game` folder replaced the bundled one; only a synthetic game tried) |
| P5-3 | `engine-compat`: patch-list schema, Win32/ENV shim spec (path-case index not built: mkxp-z and Ren'Py index case themselves, see `docs/architecture/COMPAT.md`) | done, awaiting review (15 unit tests; nothing consumes it until P5-4/P5-5) |
| P5-4 | `engine-mkxp`: own process, launch from the library, save folder in the game's `save/` | done in part, awaiting review (mkxp-z for arm64 Android built, hosted in `:mkxp`, ran a synthetic RGSS game on the phone from the library; no real game; saves still land in `game/`; no `EngineRuntime`, that is P5-6; `docs/architecture/MKXP_HOST.md`) |
| P5-5 | `engine-renpy`: provider, own process, launch from the library, saves in `save/` | done, awaiting review (official Ren'Py 8.5.3 runtime hosted in `:renpy`; a two-file synthetic game ran from the library on the phone; the save file was not visible over adb; Back does not leave a Ren'Py game; no real game; `docs/architecture/RENPY_HOST.md`) |
| P5-6 | Player integration for script games: touch and key overlay (JoiPlay-style), pause menu, autostate where the engine allows | done, awaiting review (`engine-scripthost`: pad and pause menu in the engine's activity, Back opens the menu, Exit closes the game; run on the phone with both synthetic games; no autostate, the engines expose no state; the game keeps running under the menu; `docs/architecture/SCRIPT_HOST_UI.md`) |
| P5-7 | `cheats-script`: trigger protocol and the RGSS pack (switches, variables, party, items, gold; set once and freeze) | done, awaiting review (protocol, store, validation and the Ruby pack; 36 harness cases pass; seeded cheats applied on the phone in a synthetic game; no real game; `docs/architecture/SCRIPT_CHEATS.md`, `docs/cheats/SCRIPT_CONFORMANCE.md`) |
| P5-8 | `cheats-script`: Ren'Py pack (variables, console, developer hooks) | done, awaiting review (`set` and `python` kinds through `config.periodic_callbacks`; 18 harness cases pass; seeded cheats changed a synthetic game's variables on the phone; Ren'Py's own console and `config.developer` are not used; no real game; `docs/architecture/SCRIPT_CHEATS.md`) |
| P5-9 | `feature-cheats` for script games, conformance notes and limitations | done, awaiting review (`ScriptCheatsScreen` and controller; opened from the library and from the pause menu; a cheat switched off and on from the pause menu was re-applied in the running game on the phone; Add dialog not run on the phone; `docs/architecture/SCRIPT_CHEATS.md`, `docs/cheats/SCRIPT_CONFORMANCE.md`) |
| P5-10 | RPG Maker MV/MZ (WebView wrapper): decide, then build or defer | done, awaiting review (decision: defer; no MV/MZ game to test with and not the owner's target; the app now says so plainly on launch; `docs/architecture/MV_DECISION.md`) |

Do not start P5-n+1 before "Go for P5-n+1".

## Phase 6 tasks (theme modes and polish, CLAUDE.md sections 9 and 7.4)

Starting point: the three UI specs in `docs/design/` (owner review of the specs is taken as given by "Go for Phase 6"; their open questions are still open) and `MODULE_MAP.md` ("`ThemeMode` contract"). `UiMode` and the per-game `UiPrefs` already exist in `core-model`.

| # | Task | Status |
| --- | --- | --- |
| P6-1 | `ui-theme-api`: the `ThemeMode` contract (tokens, layout variants, chrome), mode resolution (global default, per-game override, platform default; the global default is replaced by the home screen in P6-5) and a Compose host | done, awaiting review (7 tests; nothing uses it yet; `docs/architecture/THEMES.md`) |
| P6-2 | `ui-theme-gba`: tokens from `UI_SPEC_GBA.md`, library and chrome variants | done, awaiting review (`GbaTheme` and `GbaTokens`; 6 tests; only the orange variant was measured; not applied to screens until P6-6; `docs/architecture/THEMES.md`) |
| P6-3 | `ui-theme-nds`: same for `UI_SPEC_NDS.md` | done, awaiting review (`NdsTheme` and `NdsTokens`; 5 tests; text colours proposed not sampled, no light variant; not applied to screens until P6-6; `docs/architecture/THEMES.md`) |
| P6-4 | `ui-theme-pc`: same for `UI_SPEC_PC.md`, with the themes System, Wallpaper, Day, Night, Amoled | done, awaiting review (`PcTheme`, `PcThemeChoice`, `PcTokens`; 8 tests; Night measured, Day, Amoled and Wallpaper designed by us; not applied to screens until P6-6; `docs/architecture/THEMES.md`) |
| P6-5 | Home screen with three entrances (GBA, NDS, .exe / PC) that open that kind's library in its mode; remove the global mode idea; `feature-settings` (pad opacity, accessibility, PC themes, per-game override with the dimmed marker, own library orientation) | done, awaiting review (`HomeScreen`, `feature-settings`, nine GBA colours, `ThemeSelection`; seen on the phone; `docs/architecture/THEMES.md`) |
| P6-6 | Library, player pad and pause menu rendered through the active mode (NDS: details first; GBA: action row under the status bar, quick-load up-arrow, 2x fast-forward) | done in part, awaiting review (libraries and details wear the mode, the player pad follows the mode and the pad opacity setting; seen on the phone; quick-load up-arrow and 2x fast-forward are in P6-7; the script engines' pad is not themed) |
| P6-7 | GBA extras: editable pad layouts per game and orientation, quick slot plus 7 slots, Favorites and History not built, Reset confirm, Screenshot into `screenshots/` | done, awaiting review (action row with quick save, quick load and 2x fast forward; seen on the phone with a real GBA game; fast-forward speed and the DS not measured; `docs/architecture/PLAYER_EXTRAS.md`) |
| P6-8 | NDS extras: installed MelonDS control placement, side-by-side cards default, boot firmware and DSiWare manager | done in part, awaiting review (screens setting with side by side as default, boot files screen with import, details-first seen on the phone; DSiWare manager not built; `docs/architecture/PLAYER_EXTRAS.md`) |
| P6-9 | PC extras: card menus per engine, `.jgp` package and `.rga` patch import spikes, own package export, system file picker | done in part, awaiting review (card menu actions, our own package export and import, patch overlay with backups, system pickers; `.jgp` and `.rga` not built: no sample files; pickers not run on the phone; `docs/architecture/PC_EXTRAS.md`) |
| P6-10 | Migration of saves from John GBA Lite, MelonDS and JoiPlay into `save/` (copy only; the apps stay installed) | done in part, awaiting review (battery saves, Ren'Py saves and RPG Maker saves through "Import old saves…"; states are not migrated; the picker and a real import were not run on the phone; `docs/architecture/MIGRATION.md`) |
| P6-11 | Missing reference captures, screen-recording pass, `docs/design/PARITY.md`, side-by-side check on the phone, font licences, polish | done in part, awaiting review (recording pass of three reference apps with measured timings applied to screen changes, extra captures, `PARITY.md`, Montserrat licence recorded; PC keyboard overlay and portrait pad not captured, no owner side-by-side sign-off yet; `docs/design/ANIMATIONS_MEASURED.md`, `docs/design/PARITY.md`) |
| P6-12 | Backup and restore (library folder and settings), put on hold by the owner until the end | on hold |

Owner answers and chosen defaults: `docs/design/PHASE6_ANSWERS.md`.

Do not start P6-n+1 before "Go for P6-n+1".
