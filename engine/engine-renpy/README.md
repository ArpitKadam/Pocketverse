# engine-renpy

Ren'Py runtime host.

- **Type:** Android library.
- **Package:** `com.pocketverse.engine.renpy`. The module's public API lives in `com.pocketverse.engine.renpy.api`; everything else is `internal`.
- **May depend on:** engine-api, engine-compat, core-*. Enforced by `./gradlew checkModuleBoundaries`.
- **What it does:** hosts the official Ren'Py 8.5.3 Android runtime in its own process (`:renpy`). `RenpyLauncher` builds the intent, `RenpyLaunchFiles` writes the generated early script, `RenpyActivity` points Ren'Py at the game folder. Design and what was run on the phone: `docs/architecture/RENPY_HOST.md`.
- **Generated, gitignored:** `src/renpy/` (Java glue and resources, lint skipped by `lint.xml`), `src/main/jniLibs/arm64-v8a/librenpython.so` and `src/main/assets/` (`private.mp3`, `x-renpy/`). Regenerate with `python -I tools/renpy-android/harvest.py --rapt <rapt zip> --apk <official android_build APK>`.
- **Not done:** `EngineRuntime` (P5-6), controls, pause menu, state handling, cheats (P5-8).
