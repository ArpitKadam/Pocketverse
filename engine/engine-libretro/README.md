# engine-libretro

Host for libretro cores (GBA via mGBA, NDS via melonDS).

- **Type:** Android library.
- **Package:** `com.pocketverse.engine.libretro`. The module's public API lives in `com.pocketverse.engine.libretro.api`; everything else is `internal`.
- **May depend on:** engine-api, core-*. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P3-3: `LibretroEngineProvider` (public) creates a `LibretroRuntime` per game. Runs mGBA (`libretro-mgba`) through LibretroDroid 0.14.0; melonDS joins in P3-6. Battery save is `save/<ROM base name>.sav` (raw, written by `flushSave`), states go to the file the player names, and bad ROMs are reported through `failureListener`.
- **Cores are not in git.** `tools/build-cores.sh` builds them and copies `lib*_libretro.so` into `src/main/jniLibs/arm64-v8a/` (gitignored). Without them the engine answers `LoadResult.Failed("... emulator is not part of this build")`.
- **Tests:** JVM unit tests for key mapping, save-file naming, play clock and the core table. `LibretroRuntimeTest` (androidTest) runs the real core on a device with a synthetic ROM: load, start, state save and load, battery save round trip, pause/resume, stop, close. Run: `./gradlew :engine:engine-libretro:connectedDebugAndroidTest` with a phone attached.
