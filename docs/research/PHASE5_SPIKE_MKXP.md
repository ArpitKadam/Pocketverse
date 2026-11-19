# Phase 5 spike: mkxp-z on Android (P5-1)

Question: can mkxp-z (commit `f02d586624`, GPL-2.0-or-later, effectively GPLv3 with OpenSSL) be built for arm64 Android with the NDK, and what has to be ported?

Short answer: **mkxp-z itself is not built yet, but its Ruby is, and it runs on the phone.** The configure step of mkxp-z's own Meson build gets most of its dependency tree for Android with only a cross file and two options, then stops on a structural problem. Nothing of mkxp-z's own code was compiled. Part 2 below (added the same day) built Ruby 3.1.3 with mkxp-z's patches for arm64 Android and ran it on the phone; that was the item the first pass flagged as the biggest unknown.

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
| 4 | Ruby 3.1.3 cross-build for `aarch64-linux-android` | **done, see Part 2**: builds with stock NDK, runs on the phone. Left: `psych`/`fiddle`/`openssl` (vendored libyaml, libffi, OpenSSL) | small |
| 5 | Audio: OpenAL Soft is vendored with OpenSL ES switched off (`'enable-opensles': false`, `src/meson.build:1102`); the Android backend is AAudio or OpenSL | `src/meson.build:28,1102` | small to medium |
| 6 | Graphics: GLES is the default on Android in the Meson file (`use_gles_by_default`) but mkxp-z's shaders and renderer were never run on a mobile GPU (Adreno 619 here) | `meson.build:46-53` | unknown until run |
| 7 | Windows-isms Pokémon Essentials games expect: `Win32API` (MiniFFI), `.exe`/`.dll` paths, backslashes, case-insensitive file names | `binding/miniffi*.cpp`, `docs/research/re/SYNTHESIS.md` | handled by `engine-compat` (P5-3) |
| 8 | Real file paths: mkxp-z reads game folders through PhysFS and needs real paths, not SAF | `docs/architecture/STORAGE.md` already chooses real paths | none |

## Part 2: Ruby 3.1.3 for arm64 Android (built and run)

Done in the same WSL tree (`~/pvspike`), outside the repo; the scripts are in the gitignored `.re-workspace/` (`ruby-android.sh`, `ruby-link.sh`, `rubytest.c`).

1. `meson subprojects download ruby-3.1` fetched Ruby 3.1.3 and applied mkxp-z's 28 patches. Files copied from the Windows checkout have CRLF line endings, which break `configure` (`/bin/sh^M`); they were converted to LF. Build from a Linux checkout to avoid this.
2. `configure --host=aarch64-linux-android --disable-shared --with-static-linked-ext --disable-rubygems --without-gmp` with the NDK r27b clang (`aarch64-linux-android26-clang`), mkxp-z's cache variables (`ac_cv_func___builtin_setjmp=no`, no `crypt`, atomic builtins) and `--with-out-ext=openssl,readline,dbm,gdbm,fiddle,psych,-test-/*`. It configured without any new patch.
3. `make -j8` first failed in Ruby's own `-test-` extensions (a C++ test extension needs the fake rbconfig path); excluding `-test-/*` fixed it. Result: `libruby-static.a` (29 MB, ELF64 AArch64) plus static extension archives for `zlib`, `stringio`, `etc`, `socket`, `date`, `digest`, `json`, `strscan`, `pathname`, `io`, `monitor`, `racc`, `ripper`, `bigdecimal`, `nkf`, and others. `win32` and `win32ole` are skipped, as expected. The `ruby` executable is an empty placeholder by mkxp-z's design; the host program (mkxp-z) links the archives.
4. Linked a small C host (`ruby_sysinit`, `ruby_init`, `ruby_options`, `ruby_exec_node`) against those archives with the NDK: a 26 MB arm64 executable.
5. With the owner's approval, pushed it to `/data/local/tmp` on the moto g34, ran it, and deleted it. Output: `3.1.3 aarch64-linux-android-android`, `Array#sum`, a `Marshal` round trip, `String#encode` to UTF-16LE, `Zlib.crc32`, `StringIO`, `Etc`, `Time`, and a 200,000-element map and sum (`40000200000`), exit code 0. Nothing else on the phone was touched.

What this proves: Ruby 3.1.3 with mkxp-z's patch set cross-builds for Android arm64 with the stock NDK and no further source patches, and its core, `Marshal` (the format RPG Maker data files use), encodings and the static extensions listed run on the phone.

What it does not prove: `psych` (YAML) and `fiddle` were left out (they need libyaml and libffi; mkxp-z vendors both, untested here); `openssl` was left out; no mkxp-z code ran on top of this Ruby; no RGSS script, no Pokémon Essentials code; speed was not measured (the 200,000-element loop finished without a visible delay, nothing more is claimed).

## Part 3 (P5-4): mkxp-z itself built and ran on the phone

After Part 2, the rest of the Android port turned out to be six edits, not a rewrite; they are listed in `docs/architecture/MKXP_HOST.md` and applied by `tools/mkxp-android/build.sh`. Results:

- `meson setup` now configures the whole dependency graph for `aarch64-linux-android26` (the earlier stop at SDL2_ttf came from SDL_ttf's Android-only CMake branch).
- `ninja` builds 2010 steps with 0 failures and links `mkxp-z.aarch64`, an AArch64 ELF that exports `SDL_main`, `JNI_OnLoad` and SDL's `Java_org_libsdl_app_*` entry points and needs only system libraries. It is 134 MB with symbols, 39.6 MB stripped.
- The stripped library, hosted by an `SDLActivity` subclass in its own process, ran a synthetic RGSS1 game on the moto g34: the game's Ruby, a `Bitmap` and `Sprite` drawn through OpenGL ES 3.2, the OpenAL OpenSL ES backend initialised, and the preload scripts and `ENV` prelude took effect. Details and limits: `MKXP_HOST.md`.

This removes the main risk of the earlier verdict (that the build might not be possible). Still open: a real game, saves going to `save/`, the patch hook, controls.

## Reference forks

The Android mkxp-z forks listed in `OPEN_SOURCE_ALTERNATIVES.md` carry no licence (all rights reserved), and `joiplay/android-mkxp` declares none, so no code may be taken from them. They were not re-read for this spike. They are evidence that an Android port is possible (several claim "almost works"), not a source to copy from.

## Go / no-go

**Go, high risk, and not a quick one.** Reasons:

- The licence is fine and the upstream already has an Android-aware option (`use_gles_by_default` for host `android`), so a port is allowed and the maintainers anticipated GLES.
- The work is real: items 1 to 3 are each days of effort. Item 4 (Ruby), the one that could have sunk it, is cleared: it builds and runs.
- The owner's main goal (Pokémon Essentials fan games) depends on this engine. Plain mkxp (Ruby 1.8) is not enough per community reports (unverified from a primary source).

## Next steps if the owner chooses to continue

1. Add `psych`, `fiddle` and `openssl` to the Ruby build with vendored libyaml, libffi and OpenSSL.
2. Build SDL2 2.28.x for Android the supported way (its own CMake/ndk-build with SDLActivity), then link SDL2_image, SDL2_ttf, SDL_sound from that instead of through mkxp-z's static Meson graph. Consider replacing mkxp-z's `meson.build` with a small CMake file for Android.
3. Run a synthetic RGSS game (a `Game.ini`, a `Scripts.rxdata` printing a line) on the phone and measure.

## Not covered

No SDL on Android, no compile of mkxp-z's own sources, no mkxp-z on a device, no audio or GL check. The exact dependency order of the configure pass was not logged, so "most of" is an inference from file order, not a count.
