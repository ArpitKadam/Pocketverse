# engine-mkxp

RPG Maker XP/VX/VX Ace: mkxp-z built for arm64 Android, hosted in its own process. Design, evidence and open items: `docs/architecture/MKXP_HOST.md`.

- **Type:** Android library.
- **Package:** `com.pocketverse.engine.mkxp`. The module's public API lives in `com.pocketverse.engine.mkxp.api`; everything else is `internal`.
- **May depend on:** engine-api, engine-compat, core-*. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P5-4 in part. A synthetic game ran from the library on the phone; no real game yet.

## Build the native part first

`libmain.so` (mkxp-z with SDL, Ruby and the rest linked in) and SDL's Java glue are not committed. Run `tools/mkxp-android/build.sh` once (about 40 minutes, Linux or WSL); it fills `src/main/jniLibs/` and `src/sdl/java/`. Without them the module does not compile (`MkxpActivity` extends SDL's `SDLActivity`).

## API

- `MkxpLauncher.intent(context, record, paths, patches)`: writes the generated files and returns the intent that starts `MkxpActivity`.
- `MkxpActivity`: the SDL activity; the app declares it with `android:process=":mkxp"`. Back leaves the game and ends the process.
- `MkxpLaunchFiles.prepare(...)`: writes `mkxp.json`, `prelude.rb`, `patches.json` and the `UserData` folders into `<game>/engine/mkxp/`.

## Tests

`./gradlew :engine:engine-mkxp:testDebugUnitTest` (3 tests on the config and file layout). The launcher and the activity are checked only on the phone.
