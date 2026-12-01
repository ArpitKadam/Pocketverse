# Phase 5 spike: one shared Ren'Py runtime for any game folder (P5-2)

Question: can the app run an arbitrary Ren'Py game folder from one shared Ren'Py runtime, without building one APK per game as the official RAPT does?

Short answer: **yes, shown on the phone.** The official Ren'Py 8.5.3 Android runtime, built unchanged, ran a game that was not in the APK, taken from a folder in the app's external files directory. See "Experiment". Source reading (the section after it) explains why it works.

## Evidence

Sources: upstream Ren'Py `074f2b639c` (`research/sources/renpy`), the official RAPT 8.5.3 package (`renpy-8.5.3-rapt.zip`, 68.5 MB, downloaded from renpy.org into the gitignored `.re-workspace/renpy-rapt/`), the official SDK 8.5.3 zip (163 MB, same place), and our earlier note `docs/research/re/joiplay-renpy-plugin.md`.

1. **Upstream already looks for a game outside the APK.** `renpy.py` (`predefined_searchpath`): on Android, if `$ANDROID_PUBLIC/game` exists it is put **first** in the search path, ahead of the game bundled in the APK. So a runtime built with an empty or placeholder game plus a folder at `<ANDROID_PUBLIC>/game` runs that folder, with no change to Ren'Py. `renpy.android` itself is just "the environment has `ANDROID_PRIVATE`" (`renpy/__init__.py`).
2. **Where the variables come from.** RAPT's `PythonSDLActivity.preparePython()` sets `ANDROID_PRIVATE` (the app's files dir), `ANDROID_PUBLIC` (the app's external files dir, `getExternalFilesDir(null)`), `ANDROID_OLD_PUBLIC` and `ANDROID_APK` through a public native method `nativeSetEnv`. The game folder is therefore inside the app's own storage, which needs **no all-files permission** when the runtime lives in our own package. That differs from JoiPlay's plugin, which sets `ANDROID_PUBLIC` to the game's folder and so needs all-files access.
3. **Saves.** Ren'Py picks the first writable of `$ANDROID_OLD_PUBLIC/game/saves`, `$ANDROID_PRIVATE/saves`, `$ANDROID_PUBLIC/saves` that already exists (`renpy.py`). Our layout wants `save/`; the name differs (`saves`), so a game folder either uses `saves` as an alias or a small override is needed. Open item.
4. **The engine is prebuilt and official.** The RAPT package ships `librenpython.so` for `arm64-v8a` (35 MB), `armeabi-v7a` and `x86_64`, and the Java glue (SDL2 `SDLActivity`, `PythonSDLActivity`, asset extraction, audio helper). Building the engine from source with `renpy-build` is not needed; it asks for a dedicated Ubuntu 20.04 machine with 64 GB, root access and a system-wide install (its README), so it is out of scope for us.
5. **JoiPlay proves the idea in the wild.** Its plugin runs arbitrary game folders from one APK (two runtimes, 8.1.3 and 7.6.3) through `ANDROID_PUBLIC` and a few more variables (RE note section 4). Its source is a fork of Ren'Py and renpy-build; we use the official packages, not its code.
6. **What the engine needs besides the library.** RAPT packs a "private" tar (`private.mp3`) with the Python standard library, the compiled `renpy` package and a `main.py`, and unpacks it to `ANDROID_PRIVATE` at first start (`unpackData("private", getFilesDir())`). That tar is created by RAPT's Python tooling from a distributed game; it is **not** in the prototype. How to produce it without running a whole per-game build is the unanswered build question (below).

## Experiment (done, with the owner's approval)

1. Installed RAPT's own Android SDK copy inside the gitignored scratch folder (`rapt/Sdk`, the owner accepted the Android SDK terms at the prompt); JDK 21 (Temurin) also in scratch. The real Android SDK was not touched.
2. Ran the official command `renpy.exe launcher android_build the_question`. It prepared the Gradle project; the packaging step failed only because the Gradle wrapper timed out downloading Gradle 9.1.0 (10 s limit). Downloaded the zip with curl, pointed the scratch project's wrapper at the local file, and `gradlew assembleDebug` built a 70.6 MB debug APK in 3 min (`org.renpy.thequestion`, Ren'Py 8.5.3.26051504, arm64 included).
3. On the moto g34 (with approval): installed that APK (a new package; no other app touched), created `<files>/game/script.rpy` in its external files directory with a three-line synthetic game, launched it and read logcat and screenshots.
4. Result: the engine started (`Version: Ren'Py 8.5.3.26051504`, "Mobile search paths: /storage/emulated/0/Android/data/org.renpy.thequestion/files/game /data/user/0/org.renpy.thequestion/files/game", "Total time until interface ready: 2.56s"). The bundled tutorial game's main menu appeared. Tapping Start (after a screenshot and a top-activity check) showed **"Pocketverse shared runtime test."** from my external `script.rpy`, not the bundled game's own `label start`. `.rpy` files compile on the device at launch, and saves go to `<files>/saves`.
5. One failure on the way, worth keeping: the first launch failed with `PermissionError: [Errno 13] ... /files/game`, because `adb shell mkdir` made the folder owned by the shell user with mode `drwxrws---`. After `chmod -R 777` on that folder it worked. Files created by our own app (the importer) will be owned by the app, so this is an adb artefact, but the import code must create the game folder as the app, not rely on an external tool.
6. Cleanup: the test app was uninstalled (its external folder went with it); `pm list` afterwards still showed the owner's other apps.

What this proves: the unmodified official runtime loads a game folder from the app's external files directory, ahead of the bundled one, on arm64 Android, with no all-files permission.

What it does not prove: a real third-party game (only a 3-line synthetic one); a game folder located elsewhere than `<files>/game` (our per-game library folders; needs `nativeSetEnv("ANDROID_PUBLIC", …)` from our own activity, untested); the `private` payload without a bundled game (this APK still carries the tutorial game and its assets); Ren'Py 7 / Python 2 games; launch from our library or in our own process; audio, video, input mapping, battery; the save name `save/` versus Ren'Py's `saves`.

## Licences

Ren'Py: MIT with LGPL-derived parts (`docs/licenses/COMPATIBILITY_MATRIX.md`); SDL2: zlib (and `SDLActivity.java` comes from SDL). The rest of RAPT's Java glue is assumed to be under Ren'Py's terms; I did not check the headers file by file, and the SDK's `LICENSE.txt` was not re-read. Record each piece in `THIRD_PARTY.md` when it is vendored. The Live2D Cubism Core is **not** part of the official `librenpython.so` set listed above; the file list of the RAPT package showed no Live2D library. Live2D games stay unsupported (`KNOWN_LIMITATIONS.md`).

## Design this points to

- `engine-renpy` is an Android library built from the official `renpyandroid` module (Java glue and the `librenpython.so` set), plus our own activity in its own process (`MODULE_MAP.md` change 5) that calls `nativeSetEnv` for the game's location, then starts Ren'Py. The game folder stays in our library layout; `ANDROID_PUBLIC` points at the folder that contains `game/` (and `saves/`).
- The runtime ignores any `renpy/` engine files that a game ships, and uses ours. Games depend on that engine version (see risks).
- Cheats (P5-8): the official Ren'Py console reads and sets story variables when `config.developer` is on; our pack can ship as a small `.rpy` placed outside the game's folder via an extra search path. Not designed here.

## Risks (none checked on a device)

| Risk | Why |
| --- | --- |
| **Games built for Ren'Py 7 (Python 2)** | The official 8.x runtime runs Python 3.12. Games that ship only compiled `.rpyc` from 7.x may not load; JoiPlay keeps a 7.6.3 runtime beside 8.1.3, which suggests the same need. A second (7.x) official runtime would double the size and work. Not verified. |
| **Private payload build** | The official `android_build` produced it for us (JDK 21, its own SDK copy, Gradle download), but it is tied to a game and a Windows GUI-less run took a manual Gradle download. Producing a game-free runtime payload reproducibly (a build script in `tools/`) is still to do. |
| **Per-game fixes** | Real fan games need patches (JoiPlay keeps a `patches.json` of text replacements). We would reuse the `engine-compat` patch-list schema (P5-3), unbuilt. |
| **Hardware video, GL variants, the phone UI variant** | Ren'Py's own settings; not tried on the moto g34. |
| **Size** | `librenpython.so` is 35 MB for arm64 alone; the private tar adds the Python library and the engine. Dynamic feature or pack delivery is a later decision (`MODULE_MAP.md` change 11). |

## What was not done

- A second test with `ANDROID_PUBLIC` pointing at a folder of our choosing, a real game, and Ren'Py 7 content (see the list above).
- Done in P5-5 for a synthetic game, see "Hosted in our app" below and `docs/architecture/RENPY_HOST.md`.

## Hosted in our app (P5-5)

`engine-renpy` hosts the same official runtime in its own process. `RenpyActivity` (`:renpy`) sets `ANDROID_PUBLIC` to the library's game folder and `ANDROID_PACK_FF1` to a generated early script that moves saves into `save/`. A two-file synthetic game ran from the library on the moto g34: the search path and the screen showed the game folder, and the runtime's files appeared in the game folder as described in `docs/architecture/RENPY_HOST.md`. The second test in the list above is therefore done for a synthetic game. Still open: a real game, Ren'Py 7 content, the save file (not readable over adb), and whether the engine's own files may stay in the game folder.

## Go / no-go

**Go.** The shared-runtime question that `OPEN_SOURCE_ALTERNATIVES.md` called undocumented is answered on a device: the official runtime runs a game from an external `game` folder. Remaining work is packaging (a game-free runtime build, our own activity and process, our folder layout, Ren'Py 7 games), not engine research.
