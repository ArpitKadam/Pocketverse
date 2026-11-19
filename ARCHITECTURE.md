# Architecture

How Pocketverse is built **now**. Updated in place when structure changes. Why things are shaped this way: `docs/architecture/MODULE_MAP.md`, `docs/architecture/STORAGE.md`, `docs/research/re/SYNTHESIS.md`. Current state: Phase 4, P4-1 done (cheat model and text parser).

## Build

- Gradle 9.9.1 (wrapper), Android Gradle Plugin 9.5.1, Kotlin 2.4.21, JDK 17, Compose BOM 2026.09.00. Versions live in `gradle/libs.versions.toml` only.
- Convention plugins in `build-logic/` (`pocketverse.jvm-library`, `pocketverse.android-library`, `pocketverse.android-application`) hold the shared SDK levels (compileSdk 37, minSdk 26), Java 17 and the derived namespace `com.pocketverse.<group>.<name>`.
- Tests: JUnit 5 in the pure Kotlin modules; JUnit 4 with Robolectric in Android modules that need a fake Android environment (`core-database`).
- `./gradlew :app:assembleDebug` builds the app; `./gradlew check` runs the unit tests plus two repository checks (below).
- `local.properties` (SDK path) is per machine and gitignored.

## Modules

Layout is the revised tree in `CLAUDE.md` section 6: `app`, `core/*`, `feature/*`, `engine/*`, `cheats/*`, `ui/*`. Each module has its own `README.md` stating purpose, type, allowed dependencies and status.

- **Pure Kotlin/JVM** (unit-testable with no device): `core-model`, `core-common`, `core-storage`, `feature-import`, `engine-api`, `engine-compat`, `cheats-core`, `cheats-gba`, `cheats-nds`, `cheats-script`.
- **Android libraries:** `core-database`, `feature-library`, `feature-player`, `feature-cheats`, `feature-settings`, `engine-libretro`, `engine-mkxp`, `engine-renpy`, `engine-rpgmv`, `ui-theme-api`, `ui-theme-gba`, `ui-theme-nds`, `ui-theme-pc`.
- **Import and delete UI (`feature-library`):** the activity registers `OpenDocument` and `OpenDocumentTree`; the picked URI goes to `ImportController`, which runs `AndroidImportRunner` off the main thread and exposes `ImportUiState` for `ImportDialogs`. A picked folder is read through `TreeSource` (listing is bounded by the same `ImportLimits` as other sources). Password and choice prompts block the import thread until the UI answers. Deleting renames the game folder to `.deleting-*` and then removes it, so a crash never leaves a half-deleted game that still looks valid; leftovers are swept at start-up with abandoned imports.
- **`engine-api`:** the only way features talk to engines. `EngineProvider` (one per engine family) creates an `EngineRuntime` per game; `EngineCapabilities` tells the UI what the engine supports. State-file names are chosen by the player, battery saves by the engine. Pure Kotlin, so the view is typed `Any` and cast once by the player. See `docs/architecture/ENGINE_API.md`.
- **`engine-libretro`:** `LibretroEngineProvider` makes a `LibretroRuntime` per game, wrapping LibretroDroid's `GLRetroView`. Cores (`libmgba_libretro.so`, later `libmelonds_libretro.so`) are native libraries built by `tools/build-cores.sh`, extracted at install (`useLegacyPackaging`) and loaded by path. The battery save is `save/<rom>.sav` (raw SRAM from the core), written atomically on pause and stop. `AtomicFiles` lives in `core-common`.
- **`feature-player`:** `PlayerController` (plain Kotlin state machine over an `EngineProvider`) plus `PlayerScreen` (Compose: engine view, `PadLayouts` pad, pause menu). Features see only `engine-api`; the app injects `LibretroEngineProvider`. The engine is loaded before the screen is composed, because the engine's view must exist when Compose attaches it, and the engine only works once that view is on screen. `PlayerActivity` (in `app`) hosts it and records play time.
- **Save states:** `StateContainer` (engine-api) is the one file format. The player picks the file (`StateSlots`: quick, 1 to 8, auto); the engine writes it atomically with a thumbnail. Automatic state: written on Exit, on backgrounding and every minute; loaded once on the engine's ready signal. A state the engine rejects never stops a game from starting.
- **Cheats:** `core-model` holds `CheatEntry` (raw code lines are the source of truth); `cheats-core` parses pasted text into canonical lines; decoders live in `cheats-gba` and `cheats-nds`. Codes reach the running core as text through the libretro cheat call, because the host has no memory API. See `docs/architecture/CHEAT_ENGINE.md`.
- **Dual-screen (NDS):** the libretro runtime sets core options at load (absolute touch) and updates the layout while running. The player sizes the picture per layout and turns stylus input into `setTouch`. Reset is a new engine, not a core reset (see `ENGINE_API.md`). BIOS and firmware come from `<library>/.system/`.
- **`app`:** the composition root; depends on every module.
- Public API of a module lives in its `api` package; everything else is `internal`.

## What exists in code

- **`core-model`:** `Platform`, `GameRecord` and its parts (`EngineRef`, `ContentHash`, `RomInfo`, `ImportInfo`, `UiPrefs`, `PlayStats`, typed `SettingValue`). `GameRecord.raw` carries the JSON it was read from so unknown keys survive a rewrite.
- **`core-common`:** `Hashing` (SHA-256, CRC-32).
- **`core-storage`:** `Library` (root, scan, transactional import: `beginImport` to a hidden `.importing-*` folder, then `commit` renames it into place, or `abort`), `GameFolder` (the only place that builds paths inside a game folder; atomic `meta.json` read/write), `FolderNames` (sanitising and naming rules), `MetaException`. `MetaJson` and `AtomicFiles` are internal.
- **`core-database`:** `LibraryIndex` over one Room table. `meta.json` is the source of truth; the table only lets the library be listed, sorted and searched without opening every folder. `sync(library)` reuses `Library.scan()` and updates only rows whose `meta.json` changed; a stale schema is dropped and rebuilt (`fallbackToDestructiveMigration`), which is safe because nothing in it is not in a folder. Play statistics are written to `meta.json` first, then the row.
- **`feature-library`:** `LibraryScreen` (stateless Compose), `LibraryViewModel`, `LibraryUiState`. The screen shows loading, error, an empty-state, or the game list, plus a note when folders could not be read. No theme yet.
- **`app`:** `PocketverseApp` builds the `Library` (`getExternalFilesDir(null)/Pocketverse`) and the `LibraryIndex` by hand (no DI framework yet); `MainActivity` hosts `LibraryScreen` through the view model; `DebugImportStub` exists only to put a test game in debuggable builds until `feature-import` exists.
- **`feature-import`:** `GameSource` abstraction and `FormatDetector` (pure, content-based). Cartridge headers are parsed per the public GBATEK layout; header problems that real ROM hacks have (wrong GBA checksum, wrong NDS CRC) are warnings, not rejections. Folder games are recognised by engine files, and a Windows `.exe` is never an engine marker. Verified against the owner's real GBA and NDS ROMs (local, gitignored) and synthetic fixtures.
- **Cartridge import (`feature-import`):** `CartridgeImporter.import(source, detection)` checks free space (size plus margin), copies the ROM once into a hidden staging folder while computing SHA-256 and CRC-32, then calls `Library.beginImport` (which refuses duplicates) and moves the file into `game/`, writes `meta.json` and commits with one rename. Cancellation is polled per 64 KiB chunk; every failure path removes the staging folder. `ZipSource` lets a zip with a ROM go through the same path.
- **Folder and archive import (`feature-import`):** `GameImporter.import(file)` is the entry point. An archive is unpacked by `ArchiveExtractor` into a hidden staging folder (path-escape entries skipped, links skipped, count and size limits against declared sizes, writes capped at the declared size, free-space check per entry, password hook), then `FormatDetector` runs on the unpacked tree. A folder game's identity is `ManifestHash` (computed from the file list, so a duplicate is refused before copying); the unpacked tree is moved into `game/` with one rename, while a folder the user picked is copied. Several ROMs in one source give `NeedsChoice`. Verified end to end on the owner's real 2.6 GB, 26,778-file RPG Maker archive (opt-in slow test).
- Everything else is still an empty module with a README.

## Invariants (enforced by `./gradlew check`)

1. **`checkModuleBoundaries`:** features reach engines only through `:engine:engine-api` and see only `:ui:ui-theme-api`; `core` depends on nothing above it; engines, cheats and themes never depend on features; cheats use only `engine-api`.
2. **`checkSpdx`:** every `.kt`, `.kts` and `.java` file starts with `// SPDX-License-Identifier: GPL-3.0-only` (`docs/licenses/DECISION.md`).

## Storage and data

- Library layout, naming, hashing and write rules: `docs/architecture/STORAGE.md`.
- Per-game `meta.json` v1: `docs/architecture/META_SCHEMA_V1.md` and `.json`.
- The Room database (`core-database`) is an index only and is rebuilt from the game folders.

## Directory map

```text
app/  core/  feature/  engine/  cheats/  ui/      Gradle modules
build-logic/                                       convention plugins
docs/                                              research, design, licences, architecture
tools/                                             dev scripts
research/  .re-workspace/  DemoGames/              gitignored working material
```
