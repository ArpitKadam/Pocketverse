# Phase 5 spike: mkxp-z on Android (P5-1)

Question: can mkxp-z (commit `f02d586624`, GPL-2.0-or-later, effectively GPLv3 with OpenSSL) be built for arm64 Android with the NDK, and what has to be ported?

Short answer: **not built yet.** The configure step of mkxp-z's own Meson build gets most of its dependency tree for Android with only a cross file and two options, then stops on a structural problem. Nothing was compiled or run, so nothing here says mkxp-z runs on the phone. What the spike did prove is a concrete list of what is missing.

## What was done

- Environment: WSL Ubuntu on the dev PC (build tools installed by the owner with apt), Linux NDK r27b (same major as the NDK 27.1 used for the libretro cores), Meson 1.12.1 in a venv, scratch tree in `~/pvspike` inside WSL. Nothing was changed on the phone and nothing in the repo besides these docs.
- Copied `research/sources/mkxp-z` and ran `meson setup` with an Android cross file: `system = 'android'`, `cpu_family = 'aarch64'`, `aarch64-linux-android26-clang`, `cmake` and `pkg-config` entries, `default_library = 'static'`, `b_staticpic = true`.
- Options needed to get past the first failures: `ANDROID_NDK` in the environment (the vendored zlib is a CMake subproject and CMake's Android platform needs it), `-Dgfx_backend=gles`, `-Dangle=disabled` (ANGLE is a desktop translation layer; Android has native GLES, and its soname tool failed on `android`).

## Result

Configure ran through the subprojects that `src/meson.build` evaluates before SDL2_ttf (seen in the log: mesa headers, libiconv, zlib; by file order also physfs, SDL2, OpenAL and the SDL2 add-ons), so the dependency set resolves on an Android cross file. I only watched the log tail, so the passed list beyond the three named is inferred from file order, not observed. It failed at:

```
subprojects/SDL_ttf-release-2.0.18/meson.build:147:0: ERROR: Can't link non-PIC static
library 'freetype' into shared library 'SDL2_ttf'. Use the 'pic' option to static_library to build with PIC.
```

Passing `-Dfreetype:b_staticpic=true` did not change it. The cause is in how the tree is wired: mkxp-z builds every dependency as a static library and links them into one executable (`default_library: 'static'` in `src/meson.build`, `meson_base_options`), but on Android SDL2_ttf's CMake file produces a shared library, which cannot take non-PIC static members. The same assumption will hit the other SDL parts. This is an upstream-build problem, not a toolchain problem.

## What is missing for Android (porting list)

Found by reading the sources; each item is unbuilt and unverified on a device.

| # | Item | Evidence | Size |
| --- | --- | --- | --- |
| 1 | Build graph: static, desktop-only; needs PIC, shared-library output | the failure above; `is_unix` in `meson.build` is true only for BSD and Linux, so every X11, Wayland and DRM branch is skipped on Android and nothing replaces them | medium |
| 2 | Entry point: mkxp-z produces an executable with `main(argc, argv)` (`src/main.cpp:243`); Android loads a shared library and calls `SDL_main` from a Java `SDLActivity` | `src/main.cpp`, no Android glue anywhere in the tree | medium |
| 3 | SDL2 on Android: the vendored SDL2 wrap is a desktop Meson port; Android needs SDL's Java side (SDLActivity, input, audio, window), JNI and a Gradle module | `subprojects/sdl2.wrap` and its patches mention no Android | large |
| 4 | Ruby 3.1.3 cross-build for `aarch64-linux-android`: wrap applies 28 patches (mkxp-z's own), none for Android; only `config.guess` and `config.sub` mention it | `subprojects/ruby-3.1.wrap`, `packagefiles/ruby-3.1/` | large, **biggest unknown**: standard-library extensions (`zlib`, `openssl`, `stringio`, `etc`) all have to cross-build and load without `dlopen` surprises |
| 5 | Audio: OpenAL Soft is vendored with OpenSL ES switched off (`'enable-opensles': false`, `src/meson.build:1102`); the Android backend is AAudio or OpenSL | `src/meson.build:28,1102` | small to medium |
| 6 | Graphics: GLES is the default on Android in the Meson file (`use_gles_by_default`) but mkxp-z's shaders and renderer were never run on a mobile GPU (Adreno 619 here) | `meson.build:46-53` | unknown until run |
| 7 | Windows-isms Pokémon Essentials games expect: `Win32API` (MiniFFI), `.exe`/`.dll` paths, backslashes, case-insensitive file names | `binding/miniffi*.cpp`, `docs/research/re/SYNTHESIS.md` | handled by `engine-compat` (P5-3) |
| 8 | Real file paths: mkxp-z reads game folders through PhysFS and needs real paths, not SAF | `docs/architecture/STORAGE.md` already chooses real paths | none |

## Reference forks

The Android mkxp-z forks listed in `OPEN_SOURCE_ALTERNATIVES.md` carry no licence (all rights reserved), and `joiplay/android-mkxp` declares none, so no code may be taken from them. They were not re-read for this spike. They are evidence that an Android port is possible (several claim "almost works"), not a source to copy from.

## Go / no-go

**Conditional go, high risk, and not a quick one.** Reasons:

- The licence is fine and the upstream already has an Android-aware option (`use_gles_by_default` for host `android`), so a port is allowed and the maintainers anticipated GLES.
- The work is real: items 1 to 4 are each days of effort, and item 4 (Ruby) is the one that can still sink it. No evidence yet that Ruby 3.1 with mkxp-z's patches builds for Android.
- The owner's main goal (Pokémon Essentials fan games) depends on this engine. Plain mkxp (Ruby 1.8) is not enough per community reports (unverified from a primary source).

## Next steps if the owner chooses to continue

1. Cross-build **Ruby 3.1.3 alone** for `aarch64-linux-android26` (one task, no SDL): `./configure --host=aarch64-linux-android26`, with mkxp-z's patches applied. If this fails in a way that needs deep patches, stop: this is the decision point.
2. Build SDL2 2.28.x for Android the supported way (its own CMake/ndk-build with SDLActivity), then link SDL2_image, SDL2_ttf, SDL_sound from that instead of through mkxp-z's static Meson graph. Consider replacing mkxp-z's `meson.build` with a small CMake file for Android.
3. Run a synthetic RGSS game (a `Game.ini`, empty `Scripts.rxdata` printing a line) on the phone and measure.

## Not covered

No Ruby build, no SDL on Android, no compile of mkxp-z sources, nothing on a device, no audio or GL check. The exact dependency order of the configure pass was not logged, so "most of" is an inference from file order, not a count.
