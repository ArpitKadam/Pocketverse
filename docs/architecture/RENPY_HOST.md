# Hosting Ren'Py (`engine-renpy`, P5-5)

Ren'Py games (`engine.id = "renpy"`) run on the official Ren'Py 8.5.3 Android runtime, hosted in its own process. This page records how, what the harvest script takes from the official packages, what was seen on the phone, and what is still open. Experiment history: `docs/research/PHASE5_SPIKE_RENPY.md`.

## Shape

```
library row tapped
   -> PlayerActivity (main process) sees engine "renpy", starts RenpyLauncher.intent(context, paths), finishes
   -> RenpyActivity (process ":renpy", extends the official PythonSDLActivity)
        preparePython(): the official code sets ANDROID_PUBLIC to the app's external files folder;
                         we then set ANDROID_PUBLIC = <game>, ANDROID_PACK_FF1 = <game>/engine/renpy/pack
   -> Ren'Py searches <game>/game first, then the pack's game/, then its own bundled files
```

- `RenpyLaunchFiles.prepare` writes `<game>/engine/renpy/pack/game/pocketverse_early.rpy` on each launch. It is an `init -999 python early:` block that sets `config.savedir` to `<game>/save`. Ren'Py reads `savedir` after the early Python blocks have run, and its own documentation says to set it in one.
- `RenpyActivity` kills its process in `onDestroy`, as `MkxpActivity` does. SDL and Python keep static state that a second launch would inherit.
- `RenpyLaunchFiles.prepare` also writes the cheat pack `pocketverse_cheats.rpy` beside the early script and publishes the saved script cheats (`SCRIPT_CHEATS.md`).
- The activity is declared in `app/AndroidManifest.xml` with `android:process=":renpy"`, `sensorLandscape`, `singleTop` and `alwaysRetainTaskState`.
- This host does not implement `EngineRuntime` (same reason as `engine-mkxp`, `MKXP_HOST.md`). Controls, pause menu and state handling are P5-6.

## What the runtime is, and where it comes from

`tools/renpy-android/harvest.py` fills `engine/engine-renpy` from two official inputs. Nothing from them is committed; the outputs are gitignored.

| Input | Taken | Output |
| --- | --- | --- |
| `renpy-8.5.3-rapt.zip` (renpy.org) | Java glue under `rapt/prototype/renpyandroid`, `res/xml/file_paths.xml`, `jniLibs/arm64-v8a/librenpython.so` | `src/renpy/java`, `src/renpy/res/xml`, `src/main/jniLibs/arm64-v8a/librenpython.so` (36 MB) |
| APK from the official `renpy launcher android_build` | `assets/private.mp3` (Python 3.12 library, compiled engine, `main.py`), `assets/x-renpy/**` (common engine scripts) | `src/main/assets/private.mp3`, `src/main/assets/x-renpy/**` |

The script writes `res/values/renpy_private.xml` with the md5 of `private.mp3` as `private_version`, so the activity unpacks the payload again when it changes.

Edits the script makes to the official code:

1. **Google Play asset packs are cut out of `PythonSDLActivity`.** The official activity fetches asset packs through Play Core. We set `Constants.store = "none"` and `assetPacks = {}`, and the script asserts that no `AssetPack` or `google` text is left. So no Play library is linked into the app.
2. **`RenPyFileProvider` uses our `R` class** (`com.pocketverse.engine.renpy.R.xml.file_paths`), because the official build's R class is in another package.

Run: `python -I tools/renpy-android/harvest.py --rapt <rapt zip> --apk <official android_build APK>`.

## SDL package clash

Both engines ship SDL's Java glue. The Ren'Py natives are prebuilt against `org.libsdl.app`, and mkxp-z's SDL is a different version in the same package. Dex merging failed on `org.libsdl.app.DummyEdit`. The fix is on mkxp's side: its SDL moved to `com.pocketverse.mkxp.sdl` (`MKXP_HOST.md`, edit 7). Ren'Py keeps `org.libsdl.app`. A third engine that embeds SDL would need the same treatment.

## Saves

`config.savedir` points at `<game>/save`. `RenpyLaunchFiles.prepare` creates that folder before launch, and it was modified during the test run (the mtime moved to the launch time). The save file itself could not be read: adb's shell user has no access to the app's external folder (`ls` on `save/` gives "Permission denied"), and `run-as` is denied there too. `renpy.save("1-1")` ran without an error in the log. So the save is not proven; see below.

## Shown on the moto g34 (synthetic game)

A two-file game in the library layout: `game/game/script.rpy` (a `Character` line and `renpy.save("1-1")`) and `meta.json`, engine id `renpy`.

- Tapped in the library. `RenpyActivity` ran in `:renpy`. The screen was landscape, 1600x720, and showed "Ren'Py shared runtime test.".
- logcat, tag `python`: `Version: Ren'Py 8.5.3.26051504`, then `Mobile search paths` listing `<game>/game/game`, the runtime's own `files/game`, and `<game>/engine/renpy/pack/game`. That confirms `ANDROID_PUBLIC` and `ANDROID_PACK_FF1` took effect.
- "Interface ready" after 3.6 s.
- Ren'Py wrote `game/game/script.rpyc` (next to the script) and `game/log.txt` in the game folder. Its bytecode and screen caches went to the app's internal `files/game/cache/`, not to the game folder. No `cache/` appeared in the game folder.
- Back did not leave the game. Ren'Py takes Back for itself (rollback or the game menu), and this test game has neither. Exit from the game is in P5-6. The test was left with `am force-stop`.
- Deleting the game through the app's Delete action removed the folder, including the engine's files and the save folder.

The same phone run included the RPG Maker synthetic game (`rgss-test`) with the SDL relocation in place: it started, logged `frame 300` and returned to the library with Back. So the relocation did not break mkxp.

## Not proven or not done

- **No real game.** Only the two-file synthetic one. Fan games with Ren'Py's own `renpy/` folder are ignored by design, but not tried. Pokémon-style Ren'Py content is untested.
- **Ren'Py 7 (Python 2) games.** The runtime is 8.5.3 on Python 3.12. Games that ship only 7.x `.rpyc` files may not load. A second runtime would double the size. Not verified.
- **Saves.** The `save/` redirect is set and the folder was touched, but no save file was seen. Whether the file lands in `save/` and under which name is unconfirmed.
- **Engine files in the game folder.** Ren'Py writes `game/log.txt`, `.rpyc` files next to the scripts and its own errors into the game's folder. These are not in `save/`. Acceptable for now (`CLAUDE.md` 7.1 allows writes inside the game's own folder), but the layout says the folder should hold only the game.
- **Back key.** Back opens the pause menu (P5-6, `SCRIPT_HOST_UI.md`), so Ren'Py's own Back (rollback or its game menu) is not reachable. Exit game ends the game.
- **Private payload.** The script takes only `private.mp3` and `x-renpy` from the APK. We did not check that `private.mp3` contains no game files; the test game was the only game the runtime found.
- **Audio, video, touch and key mapping.** Nothing was played or tapped inside the game. Ren'Py's own touch and mouse handling is untested here.
- **Orientation.** Landscape, as requested by the activity. Rotation with a locked phone was not tried.
- **Patches.** `engine-compat`'s patch list has no Ren'Py reader. The hook would live in the runtime's script loading, which is not reached from our code.
- **Size.** `librenpython.so` is 36 MB; the debug APK is 57 MB with it and `libmain.so`.
- **Licences.** Recorded in `THIRD_PARTY.md` from the Ren'Py licence file (MIT, with LGPL and other parts). The RAPT Java glue is assumed to be under Ren'Py's terms; its headers were not checked file by file.
