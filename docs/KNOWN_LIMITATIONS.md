# Known limitations

Honest list of what does not work or cannot be verified, and why. Updated as research proceeds.

| Area | Limitation | Reason | Source |
| --- | --- | --- | --- |
| RE of installed apps | Private data dirs (`/data/data/<pkg>`) unreadable | Device is unrooted, `ro.debuggable=0` | `docs/research/re/TOOLING.md` |
| Generic Windows `.exe` | Not supported | No Wine/Box64 layer in scope (CLAUDE.md §7.2) | project spec |
| Reverse engineering tooling | No method-level decompilation of any closed app; findings stop at manifest, symbol-name, string and observed-behaviour level | JADX, apktool and Ghidra providers behind REA are not configured on the dev machine; the Windows Ghidra profile only accepts PE targets | `docs/research/re/TOOLING.md` |
| JoiPlay launch intent | RPG Maker plugin extras are inferred, not source-verified | closed plugin; names confirmed only for the Ren'Py plugin's public source | `docs/research/re/joiplay-renpy-plugin.md` |
| RPG Maker XP/VX/VX Ace on Android | no maintained, licensed Android port of mkxp-z exists; several forks carry no licence | main mkxp-z repo has no Android code; forks unlicensed; JoiPlay's plugin shell has no declared licence | `docs/research/OPEN_SOURCE_ALTERNATIVES.md`, `docs/research/re/joiplay-rpgm-plugin.md` |
| Ren'Py shared runtime | no documented way to run arbitrary games from one shared runtime in a generic launcher | official RAPT builds one app per game; JoiPlay's approach is partly proprietary | `docs/research/re/joiplay-renpy-plugin.md` |
| Live2D in Ren'Py | not supported in our baseline | Live2D Cubism Core is proprietary and needs a licence agreement | `docs/licenses/COMPATIBILITY_MATRIX.md` |
| Migration of John GBA Lite states | may be importable only as battery saves | `.jg0` is a VBA-style v10 state; mGBA acceptance is unverified | `docs/research/re/SYNTHESIS.md` section 3 |
| Migration of MelonDS states | cross-version states may be rejected | state container has a major version check; owner's state is major 13, upstream core is 14 | `docs/research/re/melonds.md` section 4.2 |
| UI reference capture | landscape not captured for John GBA Lite and MelonDS; DS screen arrangement modes taken from source, not observed; no screen recordings (animations unknown) | no change to the phone's rotation setting was made without approval; only static screenshots were taken | `docs/design/UI_SPEC_*.md` |
| Pokémon Essentials save location under JoiPlay's plugin | unconfirmed | no in-game save was made during the test run | `docs/research/re/joiplay-rpgm-plugin.md` |
| GameShark DS / Code Breaker DS | not supportable from what we have | undocumented in every source read; only Action Replay DS has an implementation in melonDS, DeSmuME and NooDS | `docs/research/CHEAT_FORMATS.md` sections 3, 8 |
| GBA cheat semantics | emulators disagree on several behaviours (IO write width, button masks, group write count, GameShark E-range, Code Breaker E add width) | mGBA, VBA-M and gpSP differ; hardware truth not verified; no encrypted-code test vectors exist upstream | `docs/research/CHEAT_FORMATS.md` section 8 |
| melonDS nested conditionals | unclear handling of nested IF inside a false IF | code reading only; looks unbalanced compared with DeSmuME | `docs/research/CHEAT_FORMATS.md` section 8 |
| melonDS-Android cheat XML | `<codes>` whitespace layout and the newline handling before the native call not found | not located in source | `docs/research/CHEAT_FORMATS.md` section 8 |
| Archive import | RAR is not supported | no suitable permissively licensed reader was adopted; the archive is refused with a clear message | `feature/feature-import` (P2-3) |
| Archive import | Password-protected 7z is implemented but untested | no way to create an encrypted 7z in the test environment; encrypted zip is tested | `feature/feature-import` (P2-3) |
| Folder import | Save files that sit inside a source folder (for example `UserData/`, `saves/`) are copied into `game/` as part of the tree | the importer does not yet split saves out; they are excluded from the game's identity hash, and moving them into `save/` is a later step | `docs/architecture/STORAGE.md` |
| Import UI | `DocumentsTree`, `AndroidImportRunner` and the pickers have not been run on a device | only JVM tests with fakes exist; installing the debug APK on the owner's phone needs approval | `feature/feature-library` (P2-4) |
| Delete game | no export of `save/` before deleting, no "remove from library only" | the library index is rebuilt from folders; export is a later step | `docs/architecture/STORAGE.md` |
| NDS performance | Only calm scenes were measured (38 to 58 % of one core); heavy scenes untested; no real frame-time capture | P3-2 spike measured CPU share through `top`, not per-frame time | `docs/research/PHASE3_SPIKE.md` |
| melonDS libretro build | needs a one-line local patch to compile for Android | upstream assumes the GNU `strerror_r` only on glibc | `tools/patches/melonds-libretro-android-strerror.patch` |
| GBA engine | Not yet tried with a real game through our runtime, only a synthetic ROM on the device; real battery saves (for example Mythic Legends `.sav`) are checked in P3-5 | the player screen that can host a game arrives in P3-4 | `engine/engine-libretro/README.md` |
| GBA battery save | mGBA pads a cartridge of unknown save type to 128 KiB when written back, so a flushed `.sav` can be larger than the one imported | mGBA behaviour seen with a synthetic ROM; real games unverified | `engine/engine-libretro` |
| Engine API | `setTouch` does nothing yet | the GBA has no touch screen; DS touch arrives with the NDS core (P3-6) | `docs/architecture/ENGINE_API.md` |
| Engine builds | cores are not in git; a fresh checkout has no emulator until `tools/build-cores.sh` has run | keeps binaries out of the repo and builds reproducible | `engine/engine-libretro/README.md` |
| Player | GBA only; the pause menu has Resume, Reset and Exit but no save or load state yet | NDS screens and touch are P3-6, state slots P3-5 | `feature/feature-player/README.md` |
| Player | The pad is not editable, opacity is fixed at 50 %, no turbo, no physical-gamepad focus navigation yet | reference parity work is Phase 6 | `docs/design/UI_SPEC_NDS.md` |
| Player | Once, after returning from the home screen, the first Back key press did not open the pause menu; the second did | seen once through adb `input keyevent`; not reproduced or diagnosed | `feature/feature-player` |
| Library screen | Content draws under the status bar (title overlaps the clock), and status-bar icons are unreadable on the light background | the activity theme is not edge-to-edge aware (since P1-5); seen on the phone during the P3-4 run | `app/src/main/kotlin/com/pocketverse/app/MainActivity.kt` |
| Library title | A GBA game imported from a file is titled with its file name (`pv-mythic`), not the title in the ROM header | import uses the file name as the title; header title is only stored as ROM info | `feature/feature-import` |
| Save states | A core update can make old states unloadable; the user is told "saved with an older emulator version" but the states are not converted | libretro states are only valid for the core build that wrote them | `docs/architecture/ENGINE_API.md` |
| Autostate | A game always resumes from its automatic state; there is no "start fresh" besides Reset | the library has no per-game launch options yet | `feature/feature-player/README.md` |
| Autostate | A crash can lose up to one minute of play | the automatic state is written every 60 s, on pause and on exit | `feature/feature-player` |
| Thumbnails | A state saved while the picture cannot be copied (screen off, app in the background) has no thumbnail or a stale one | PixelCopy needs a live surface; the pause picture waits at most 250 ms; failures are logged and ignored | `engine/engine-libretro` |
| GBA battery save | Written back as 128 KiB for the owner's 128 KiB `.sav`; after the game itself ran, the file differs from the imported one (the game writes on Continue), so a byte-for-byte "unchanged" check was not made | a clean before/after comparison needs a session that exits without the game saving | `docs/research/PHASE3_SPIKE.md` |
