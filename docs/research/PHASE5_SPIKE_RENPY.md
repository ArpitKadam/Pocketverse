# Phase 5 spike: one shared Ren'Py runtime for any game folder (P5-2)

Question: can the app run an arbitrary Ren'Py game folder from one shared Ren'Py runtime, without building one APK per game as the official RAPT does?

Short answer: **very likely yes, and cheaper than expected, but not run yet.** The evidence below is from reading source and from the official 8.5.3 packages. Nothing was built or started on the phone; the one experiment planned (an APK with an empty game, a game folder placed beside it) was blocked, see "What was not done".

## Evidence

Sources: upstream Ren'Py `074f2b639c` (`research/sources/renpy`), the official RAPT 8.5.3 package (`renpy-8.5.3-rapt.zip`, 68.5 MB, downloaded from renpy.org into the gitignored `.re-workspace/renpy-rapt/`), the official SDK 8.5.3 zip (163 MB, same place), and our earlier note `docs/research/re/joiplay-renpy-plugin.md`.

1. **Upstream already looks for a game outside the APK.** `renpy.py` (`predefined_searchpath`): on Android, if `$ANDROID_PUBLIC/game` exists it is put **first** in the search path, ahead of the game bundled in the APK. So a runtime built with an empty or placeholder game plus a folder at `<ANDROID_PUBLIC>/game` runs that folder, with no change to Ren'Py. `renpy.android` itself is just "the environment has `ANDROID_PRIVATE`" (`renpy/__init__.py`).
2. **Where the variables come from.** RAPT's `PythonSDLActivity.preparePython()` sets `ANDROID_PRIVATE` (the app's files dir), `ANDROID_PUBLIC` (the app's external files dir, `getExternalFilesDir(null)`), `ANDROID_OLD_PUBLIC` and `ANDROID_APK` through a public native method `nativeSetEnv`. The game folder is therefore inside the app's own storage, which needs **no all-files permission** when the runtime lives in our own package. That differs from JoiPlay's plugin, which sets `ANDROID_PUBLIC` to the game's folder and so needs all-files access.
3. **Saves.** Ren'Py picks the first writable of `$ANDROID_OLD_PUBLIC/game/saves`, `$ANDROID_PRIVATE/saves`, `$ANDROID_PUBLIC/saves` that already exists (`renpy.py`). Our layout wants `save/`; the name differs (`saves`), so a game folder either uses `saves` as an alias or a small override is needed. Open item.
4. **The engine is prebuilt and official.** The RAPT package ships `librenpython.so` for `arm64-v8a` (35 MB), `armeabi-v7a` and `x86_64`, and the Java glue (SDL2 `SDLActivity`, `PythonSDLActivity`, asset extraction, audio helper). Building the engine from source with `renpy-build` is not needed; it asks for a dedicated Ubuntu 20.04 machine with 64 GB, root access and a system-wide install (its README), so it is out of scope for us.
5. **JoiPlay proves the idea in the wild.** Its plugin runs arbitrary game folders from one APK (two runtimes, 8.1.3 and 7.6.3) through `ANDROID_PUBLIC` and a few more variables (RE note section 4). Its source is a fork of Ren'Py and renpy-build; we use the official packages, not its code.
6. **What the engine needs besides the library.** RAPT packs a "private" tar (`private.mp3`) with the Python standard library, the compiled `renpy` package and a `main.py`, and unpacks it to `ANDROID_PRIVATE` at first start (`unpackData("private", getFilesDir())`). That tar is created by RAPT's Python tooling from a distributed game; it is **not** in the prototype. How to produce it without running a whole per-game build is the unanswered build question (below).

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
| **Private payload build** | The tar needs RAPT's Python tools (JDK 21, Android SDK, Gradle downloads, a signing key); how much of that can be driven headlessly and reproducibly is unknown. |
| **Per-game fixes** | Real fan games need patches (JoiPlay keeps a `patches.json` of text replacements). We would reuse the `engine-compat` patch-list schema (P5-3), unbuilt. |
| **Hardware video, GL variants, the phone UI variant** | Ren'Py's own settings; not tried on the moto g34. |
| **Size** | `librenpython.so` is 35 MB for arm64 alone; the private tar adds the Python library and the engine. Dynamic feature or pack delivery is a later decision (`MODULE_MAP.md` change 11). |

## What was not done

- The planned experiment: build the official `android_build` flow for Ren'Py's tutorial game with JDK 21 and an Android SDK, then place a game in `<files>/game` and run it from the phone. The first step needed a directory junction from the RAPT folder to the real Android SDK on the dev PC; the tool-use classifier denied that action (the build tooling can modify the SDK folder through it). I did not look for another route around the denial. The alternative that does not touch the real SDK is letting RAPT download its own SDK copy into the scratch folder (a few GB, interactive licence acceptance).
- Nothing was installed on the phone. No Ren'Py code ran.
- Not verified: that `nativeSetEnv` called after `preparePython()` still takes effect before Python starts; that an `ANDROID_PUBLIC` pointing at our game folder works with the official activity (JoiPlay does it, with its own activity); the 7.x question above; which Ren'Py games load (no real game was tried).

## Go / no-go

**Go**, with the experiment above as the first step of P5-5. The shared-runtime question that `OPEN_SOURCE_ALTERNATIVES.md` called undocumented has an answer in the source: the game search path accepts an external `game` folder. The remaining work is packaging, not engine research.
