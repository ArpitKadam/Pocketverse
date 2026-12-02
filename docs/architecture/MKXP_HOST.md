# Hosting mkxp-z (`engine-mkxp`, P5-4)

RPG Maker XP, VX and VX Ace games (`engine.id = "mkxp-z"`, variants `rgss1`, `rgss2`, `rgss3`, set by the importer) run on mkxp-z, built by us for arm64 Android and hosted in its own process. This page records how, what was shown on the phone, and what is still open. Build history: `docs/research/PHASE5_SPIKE_MKXP.md`.

## Shape

```
library row tapped
   -> PlayerActivity (main process) sees engine "mkxp-z", asks MkxpLauncher for an intent, finishes
   -> MkxpActivity (process ":mkxp", extends SDL's SDLActivity)
        loads libmain.so (mkxp-z + SDL + Ruby + OpenAL ... in one library)
        sets SRCDIR = <game>/engine/mkxp, SDL starts SDL_main on its own thread
   -> mkxp-z chdirs to SRCDIR, reads mkxp.json, runs the preload scripts, then the game's Scripts.rxdata
```

- `libmain.so` (39.6 MB stripped, arm64 only) is built by `tools/mkxp-android/build.sh` and is **not committed** (gitignored, like the libretro cores). It exports `SDL_main` and SDL's `Java_com_pocketverse_mkxp_sdl_*` entry points and needs only system libraries (`libandroid`, `liblog`, `libGLESv2`, `libc`, `libm`, `libdl`, `libOpenSLES`).
- SDL's Java side (zlib licence) is copied by the same script into `engine/engine-mkxp/src/sdl/java/com/pocketverse/mkxp/sdl/` (gitignored, excluded from `checkSpdx`). `MkxpActivity` extends its `SDLActivity`.
- The activity is declared in `app/AndroidManifest.xml` with `android:process=":mkxp"` (`MODULE_MAP.md` change 5): Ruby and SDL do not share the main process.
- This host does **not** implement `EngineRuntime`. That contract is built around a drawing `view` inside the player screen; an SDL activity in another process is a screen of its own. Integrating a pause menu, on-screen controls and state handling is P5-6.

## What the host writes (`MkxpLaunchFiles`, in `<game>/engine/mkxp/`, never in `game/`)

| File | Content |
| --- | --- |
| `mkxp.json` | `gameFolder` (the game's `game/`), `rgssVersion` (1, 2, 3 from the variant, 0 lets mkxp-z decide), `preloadScript` (mkxp-z's three CC0 scripts, then ours), `pathCache` true, `enableReset` and `enableSettings` false (the host's own menu replaces them), `fullscreen`, `fixedAspectRatio` |
| `prelude.rb` | `ENV` entries from `engine-compat` (`WindowsShim`) |
| `patches.json` | this game's patches from `engine-compat` (`PatchList.engineJson`); **no engine-side reader exists yet** |
| `UserData/AppData`, `UserData/Temp` | where `ENV['APPDATA']` and `ENV['TEMP']` point |

The preload scripts are copied out of the APK assets (`mkxp/scripts/preload/`, CC0, committed) into `filesDir/mkxp/scripts` at each launch, because mkxp-z reads them by path.

## Edits to mkxp-z's build (`tools/mkxp-android/build.sh`)

Upstream mkxp-z has no Android port (`PHASE5_SPIKE_MKXP.md`); these are the changes the recipe applies to a fresh checkout of `f02d586624`, each found by a failure:

1. SDL_ttf's CMake file has an Android-only branch (shared library, bundled FreeType) that breaks mkxp-z's static link; the generic branch is used instead.
2. `sonametool.py` treats Android like Linux (it did not know the system).
3. The host triplet for Ruby's `configure` becomes `aarch64-linux-android`, so Ruby picks its arm64 coroutine code and not the pthread one that needs `pthread_cancel`, which Android lacks.
4. `FileSystem::FileSystem` passes PhysFS a `PHYSFS_AndroidInit` (JNI environment and activity), which PhysFS requires on Android in place of `argv0`; without it `PHYSFS_init` crashes (seen on the phone: `SIGSEGV` in `PHYSFS_init`).
5. OpenAL Soft needs an `opensl.pc` for pkg-config, or it builds with no Android audio backend and mkxp-z shows "Could not detect an available audio device" (seen on the phone).
6. SDL's `SDLActivity` is patched not to start its HID manager, whose native methods are absent from this SDL build (seen on the phone: `UnsatisfiedLinkError`).
7. SDL's JNI entry points and Java package move from `org.libsdl.app` to `com.pocketverse.mkxp.sdl` (`SDL_android.c` and `hid.cpp` symbol names and class strings, the Java files' package line). Ren'Py's prebuilt SDL uses `org.libsdl.app` in the same app, and two different SDL Java packages with that name fail dex merging (`RENPY_HOST.md`, "SDL package clash"). The build script's Edit 5 does this.

The cross file adds `ANDROID_ABI`, `ANDROID_PLATFORM` and `ANDROID_NDK` to its `[cmake]` section, and `-Dangle=disabled -Dgfx_backend=gles` select native GLES.

Reproducibility: the recipe's steps are exactly what was run by hand. The script was also run from scratch in a clean WSL directory; see the result at the end of this page.

## Shown on the moto g34 (a synthetic game, 3 files of my own)

A game folder in the library layout with a `Game.ini`, a `Scripts.rxdata` (zlib-packed Ruby: opens a `Bitmap`, fills three rectangles, makes a `Sprite`, loops on `Graphics.update`, writes a log) and a `meta.json`:

- Tapped in the library; `PlayerActivity` started `MkxpActivity` in `:mkxp`; mkxp-z logged "RGSS version 1 (RPG Maker XP)", the OpenAL OpenSL ES backend, GL ES 3.2 on the Adreno 619, and "Loading path cache... completed".
- The game's own Ruby ran: `RUBY_VERSION` 3.1.3, `ENV['USERNAME']` "Pocketverse" and `ENV['TEMP']` inside `engine/mkxp/UserData/Temp` (so the prelude and config work), a log file written there, and the picture (blue field, yellow and green squares) was on screen. Frame counter: 300 frames per 7.5 s, which is RPG Maker XP's 40 fps.
- The emulation thread used about 5 % of a core and the audio thread about 2 % while idle in that loop (`top -H`, one sample).
- Back (key event) leaves the game and returns to the library; the `:mkxp` process ends; a second launch started cleanly. The game's `game/` folder held only `Data` and `Game.ini` afterwards.
- A first launch crashed in `PHYSFS_init`, a second showed the audio error, a third crashed on the HID natives; those are edits 4 to 6.
- Repeated after edit 7 (the SDL package move, P5-5), with the app installed over the P5-4 build: the same game, library tap to `MkxpActivity`, logs `pv-test: start ruby=3.1.3`, `sprite ready` and `frame 300`, Back back to the library. Between the P5-4 and P5-5 builds the native library, the SDL glue and `PlayerActivity` (a Ren'Py branch) changed; the mkxp launch path did not.

## Not proven or not done

- **No real game.** Only a synthetic one. No Pokémon Essentials or other fan game was run; fonts, tilemaps, audio playback, input, `Win32API` calls and speed under load are all untested.
- **Where a game's own saves go.** mkxp-z changes into `gameFolder`; the test logged `Dir.pwd` as the game's `game/`. A game that writes `Save1.rxdata` relative to the working directory would therefore write into `game/`, against the folder rules (`CLAUDE.md` 7.1). Not solved. Ideas not tried: a generated overlay folder as the working directory with links to `game/`, or a preload hook that redirects save paths into `save/`. It needs a real game that saves.
- **Patches have no reader.** `patches.json` is written but mkxp-z does not read it; the hook needs a change to mkxp-z's script loading (C++).
- **Orientation.** The activity asks for sensor landscape; on the phone with rotation locked it opened in portrait (`Device size: 720x1600`). Controls and layout are P5-6.
- **Pad and pause menu** were added in P5-6 (`SCRIPT_HOST_UI.md`): Back opens the menu, Exit game closes the game, and the game keeps running under the menu. No state slots, autostate or cheats; `saveStates` is false for this engine.
- **Fonts and soundfont.** mkxp-z logged "Primary font not found: Arial" and "No soundfont specified, sound might be mute" (MIDI music needs a soundfont we do not ship).
- **Only arm64.** The recipe builds one ABI.
- **Size.** The debug APK is about 52 MB with `libmain.so` (39.6 MB) in it. Delivery as an on-demand pack is a later decision (`MODULE_MAP.md` change 11).
- **Licences of the linked libraries** (OpenAL Soft, FluidSynth, FreeType, libjxl and others, all vendored by mkxp-z's subprojects) are recorded in `THIRD_PARTY.md` as mkxp-z's, not each checked; verify before a release. OpenAL Soft and FluidSynth are LGPL, which matters for static linking.

## Recipe check

Run 1 (before edit 7): `tools/mkxp-android/build.sh` from scratch in a clean WSL folder (fresh clone of mkxp-z at `f02d586624`, NDK downloaded, all edits applied by the script): 2011 build steps, exit 0, `libmain.so` 39,674,752 bytes. That library and the script's SDL glue were put into `engine-mkxp`, the app rebuilt, and the same synthetic game ran on the phone with the same log lines and the same picture, left with Back, and was deleted through the app's own Delete action.

Run 2 (P5-5, with edit 7): the script again from scratch (`WORK=~/mkxp-build3`, `OUT=~/mkxp-verify-out2`): 2011 build steps, exit 0, `libmain.so` 39,674,752 bytes. The output exports 44 `Java_com_pocketverse_mkxp_sdl_*` symbols and none under `Java_org_libsdl_app_*`. Its SDL Java glue is byte-identical to the copy in `engine-mkxp`.

The `libmain.so` in the tree (39,595,144 bytes) is the hand-built relocated build that ran on the phone in P5-5. Run 2's output is not copied into the tree and has not run on the phone; the hand-built and the script's builds differ in size (39,595,144 and 39,674,752 bytes); the difference was not investigated. The script has not been run on a second machine.
