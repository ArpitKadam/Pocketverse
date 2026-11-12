# Phase 3 hosting spike (P3-2)

Question: can LibretroDroid host mGBA and melonDS on the owner's phone (moto g34 5G, Snapdragon 695 / Adreno 619, 120 Hz screen), with cores we build ourselves? Answer: yes. Both ran a real game.

## What was done

1. Checked LibretroDroid on GitHub and JitPack: licence file is GPL-3.0, release 0.14.0 (2026-05-24), AAR, sources jar and POM are on `jitpack.io`. Compatible with our GPL-3.0-only licence.
2. Built both cores for arm64-v8a with NDK 27.1.12297006 (`tools/build-cores.sh`).
   - mGBA `662dada8b7` (MPL-2.0): CMake, `BUILD_LIBRETRO=ON`, no zlib/png/ffmpeg. 7.0 MB unstripped `.so`. Built without changes.
   - melonDS libretro `66b5d2634c` (GPL-3.0): `ndk-build` on its `jni/Android.mk`. 2.1 MB `.so`. One upstream fix needed: `src/dolphin/CommonFuncs.cpp` assumes the GNU `strerror_r` only on glibc, but Android's libc returns the GNU variant too. The one-line patch is `tools/patches/melonds-libretro-android-strerror.patch`. Not yet sent upstream.
3. Wrote a throwaway app (`tools/spike-libretro`, package `dev.pocketverse.spike`, not part of the main build). It puts a `GLRetroView` on screen, loads the core from the APK's native library directory and a ROM from the app's own external folder.
4. Installed it on the phone (with the owner's approval), ran the owner's own GBA and NDS games for about 30 seconds each, then uninstalled it. The existing emulator apps and their saves were not touched. Screenshots are in `.re-workspace/spike/` (gitignored).

## Results

| | GBA (mGBA, Mythic Legends) | NDS (melonDS, Sacred Gold) |
| --- | --- | --- |
| Core loads and game starts | yes | yes |
| Picture on screen | yes (intro art) | yes (title scene, top screen; bottom screen black in this scene) |
| Core target rate | 59.73 fps | 59.90 fps |
| Emulation thread (`top -H`, 6 samples of 3 s) | 22 to 32 % of one core | 38 to 58 % of one core |
| Audio | started (32768 Hz, about 33 ms low-latency stream) | started |
| Crashes or errors in logcat | none | none |

Both ran on a 120 Hz display. LibretroDroid reported "vsync: 0" and presents at the display rate, so the measured 120 fps "display fps" says nothing about emulation speed.

## What this does and does not show

- **Shows:** both cores load through LibretroDroid with our own builds, render through OpenGL ES 3.2, open the owner's real files, and use well under one core at the title scenes.
- **Does not show:** per-frame core time, behaviour in heavy scenes (battles, 3D areas in NDS games), long-session stability, or that the audio never underruns. The numbers are CPU share of one thread, not frame times; I did not run a frame-time capture. Treat NDS headroom as "probably fine, unproven": at 38 to 58 % in a calm scene, a heavy scene could approach the limit.
- melonDS: the core's JIT is compiled in for arm64, but I did not verify at run time that it is enabled.
- NDS without a BIOS in the system folder printed "Missing bios/firmware in system directory. Using FreeBIOS" and the game still booted. FreeBIOS is BSD-licensed (readme in the core repo), so a bundled open BIOS is possible. Games that need real firmware features may still fail; P3-6 tests this.
- ROM paths: the core reads the game by file path, so games must be real files (they are, per `docs/architecture/STORAGE.md`).

## Decision

Use LibretroDroid as the host and build mGBA and melonDS libretro cores ourselves, package them as native libraries (`.so` named `lib*_libretro.so`, extracted at install, loaded by absolute path). Revisit direct melonDS embedding only if heavy NDS scenes miss real time on this phone; P3-6 includes a heavy-scene check.

## Open items

- Pin the build (core commits, flags) in `tools/build-cores.sh` when `engine-libretro` starts consuming the cores in P3-3. Where the built `.so` files live in the app module (build step versus checked-in) is decided then.
- Strip the cores for release (mGBA is 7 MB unstripped).
- JitPack availability is an external dependency of the build; consider vendoring the AAR or building LibretroDroid from source if that becomes a risk.
