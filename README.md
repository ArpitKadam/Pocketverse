# Pocketverse

One Android app for `.gba`, `.nds` and `.exe`-style (RPG Maker XP/VX/VX Ace and Ren'Py) games: one library, one import flow, one save, state and cheat system, and three looks (GBA, NDS, PC) that recreate the apps they replace. Offline, no accounts, no ads. Pocketverse includes no games and no console BIOS; you import your own.

**Status: early alpha (0.1.0).** Phases 0 to 6 are built; it is not signed off. Read `docs/KNOWN_LIMITATIONS.md` before relying on it, and `docs/design/PARITY.md` for what is still missing against the reference apps.

## What it does

- **GBA and NDS** through libretro cores (mGBA, melonDS): save states (a quick slot plus numbered slots), automatic resume, fast forward, screenshots, an editable on-screen pad, cheats (GameShark, Action Replay, Code Breaker; Action Replay DS).
- **RPG Maker XP/VX/VX Ace** through mkxp-z built for Android, and **Ren'Py** through the official runtime, each in its own process, with an on-screen pad, a pause menu and cheats (switches, variables, gold, items, your own Ruby or Python).
- **A home screen with three entrances** (GBA, NDS, .exe / PC); each opens its own library in its own look. GBA has nine colours, PC has System, Wallpaper, Day, Night and Amoled themes.
- **Per-game folders** that carry the game, saves, states and cheats; export a game as a package, import it elsewhere; copy-only migration of battery saves from John GBA Lite, MelonDS and JoiPlay.
- Not supported: a generic Windows `.exe`, RPG Maker MV/MZ (deferred), `.jgp` and `.rga` imports, DSiWare.

## Install (Android)

Download `Pocketverse-0.1.0-debug.apk` from the latest release and install it (arm64 phones, Android 8 or newer). It is signed with a debug key, so it is an alpha for testing, not a store build. Put your own games in through the Import button; for the optional DS boot files see Settings.

## Build

Needs JDK 17 and an Android SDK (`local.properties`: `sdk.dir=`), then `./gradlew :app:assembleDebug`; checks: `./gradlew check` (no phone needed).

The native engines are not in git. A fresh checkout builds and passes `check` but has no emulator until you produce them:
- `tools/build-cores.sh` (mGBA and melonDS libretro cores, NDK 27, Linux or Git Bash with the sources cloned under `research/sources/`)
- `tools/mkxp-android/build.sh` (mkxp-z for arm64, about 40 minutes, Linux or WSL)
- `tools/renpy-android/harvest.py` (the Ren'Py runtime, from the official packages)

Each is documented in `tools/README.md`. "PC" here means the `.exe`-style game mode on the phone; there is no desktop build of Pocketverse.

## Licence

GPL-3.0-only (see `LICENSE`, `docs/licenses/DECISION.md`). Third-party components and their licences: `docs/licenses/THIRD_PARTY.md` (mGBA MPL-2.0, melonDS GPL-3.0, mkxp-z GPL-2.0-or-later, Ren'Py MIT with LGPL parts, Montserrat OFL-1.1, others). Game and BIOS files are yours; none are bundled. UI artwork is drawn for this project; names and artwork of the apps it recreates are not used.

## Layout

- `app/`, `core/`, `feature/`, `engine/`, `cheats/`, `ui/`: Gradle modules, each with a `README.md`
- `ARCHITECTURE.md`, `docs/architecture/`: how it is built; `docs/design/`: UI specs, owner answers, parity, measured animations
- `docs/research/`: open-source comparison, reverse-engineering notes, cheat formats; `docs/cheats/`: conformance
- `TASK.md`: the task list; `CLAUDE.md`: the project spec; `tools/`: dev scripts
- `research/`, `.re-workspace/`, `DemoGames/`: local working material, not in git
