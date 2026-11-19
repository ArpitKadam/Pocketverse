# Third-party components

Emulator cores and engines are listed below as they enter the build. Entries are added when a dependency enters the build; transitive AndroidX and Kotlin libraries follow the licences of the entries below (all Apache-2.0).

| Name | Version / commit | Licence (SPDX) | Source URL | Linking | Added in |
| --- | --- | --- | --- | --- | --- |
| Gradle (wrapper, build tool) | 9.9.1 | Apache-2.0 | https://gradle.org | build tool, not shipped | P1-2 |
| Android Gradle Plugin | 9.5.1 | Apache-2.0 | https://developer.android.com/build | build tool, not shipped | P1-2 |
| Kotlin (stdlib, Gradle plugin, Compose compiler plugin) | 2.4.21 | Apache-2.0 | https://github.com/JetBrains/kotlin | stdlib linked statically into the app | P1-2 |
| AndroidX Compose (BOM, UI, Material 3) | BOM 2026.09.00 | Apache-2.0 | https://developer.android.com/jetpack/androidx | linked into the app | P1-2 |
| AndroidX Activity Compose | 1.13.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx | linked into the app | P1-2 |
| kotlinx.serialization (JSON) | 1.13.0 | Apache-2.0 | https://github.com/Kotlin/kotlinx.serialization | linked into the app | P1-3 |
| JUnit (BOM, Jupiter, Platform Launcher) | 6.1.3 | EPL-2.0 | https://junit.org | test only, not shipped | P1-3 |
| AndroidX Room (runtime, compiler) | 2.8.5 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/room | linked into the app | P1-4 |
| KSP (Kotlin Symbol Processing) | 2.3.13 | Apache-2.0 | https://github.com/google/ksp | build tool, not shipped | P1-4 |
| kotlinx.coroutines | 1.11.0 | Apache-2.0 | https://github.com/Kotlin/kotlinx.coroutines | linked into the app | P1-4 |
| Robolectric | 4.16.1 | MIT | https://github.com/robolectric/robolectric | test only, not shipped | P1-4 |
| AndroidX Test Core | 1.7.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/test | test only, not shipped | P1-4 |
| zip4j | 2.11.6 | Apache-2.0 | https://github.com/srikanth-lingala/zip4j | linked into the app | P2-3 |
| Apache Commons Compress (and its dependencies commons-io, commons-lang3, commons-codec) | 1.28.0 | Apache-2.0 | https://commons.apache.org/proper/commons-compress/ | linked into the app | P2-3 |
| XZ for Java | 1.12 | 0BSD / public domain | https://tukaani.org/xz/java.html | linked into the app | P2-3 |
| JUnit 4 | 4.13.2 | EPL-1.0 | https://junit.org/junit4 | test only, not shipped | P1-4 |
| AndroidX Lifecycle (ViewModel, runtime-compose) | 2.11.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/lifecycle | linked into the app | P1-5 |
| AndroidX Compose Foundation | BOM 2026.09.00 | Apache-2.0 | https://developer.android.com/jetpack/androidx | linked into the app | P1-5 |
| AndroidX Compose UI Test (junit4, manifest), kotlinx-coroutines-test, AndroidX Test (ext-junit, runner) | BOM 2026.09.00; 1.11.0; 1.3.0, 1.7.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx | test only, not shipped | P1-5 |

Candidate components under evaluation are in `docs/research/OPEN_SOURCE_ALTERNATIVES.md` and `COMPATIBILITY_MATRIX.md`.
| LibretroDroid | 0.14.0 | GPL-3.0 (GitHub licence file) | https://github.com/Swordfish90/LibretroDroid | linked into the app as an AAR from JitPack (`engine-libretro`); also used by the spike in `tools/spike-libretro` | P3-2, P3-3 |
| mGBA GameShark / PAR cipher tables (data only) | `662dada8b7` | MPL-2.0 | https://github.com/mgba-emu/mgba (`src/gba/cheats/gameshark.c`, `parv3.c`) | 2 x 2 tables of 256 bytes copied into `cheats/cheats-gba/src/main/resources/.../gameshark-tables.txt`, which keeps the MPL notice (file-level licence); read at run time | P4-2 |
| mGBA libretro core | `662dada8b7` | MPL-2.0 | https://github.com/mgba-emu/mgba | our own NDK build (`tools/build-cores.sh`), packaged as `libmgba_libretro.so`, loaded by file path (dynamic); unmodified | P3-2, P3-3 |
| melonDS libretro core | `66b5d2634c` | GPL-3.0 | https://github.com/libretro/melonDS | our own NDK build (`tools/build-cores.sh`), packaged as `libmelonds_libretro.so`, loaded by file path (dynamic); one patch (`tools/patches/`) | P3-2, P3-6 |
| FreeBIOS (Drastic BIOS replacement, inside the melonDS libretro repo) | `66b5d2634c` | BSD-2-Clause (per its readme) | https://github.com/libretro/melonDS (`freebios/`) | built into the melonDS core; used when no BIOS files are in `<library>/.system` | P3-2, P3-6 |
| mkxp-z | `f02d586624` | GPL-2.0-or-later (README and headers; binaries with OpenSSL are effectively GPLv3) | https://github.com/mkxp-z/mkxp-z | our own NDK build (`tools/mkxp-android/build.sh`, six edits listed in `docs/architecture/MKXP_HOST.md`), packaged as `libmain.so`, loaded by SDL's activity in its own process | P5-4 |
| mkxp-z's vendored dependencies (SDL 2.28.1, Ruby 3.1.3, OpenAL Soft 1.24.3, PhysFS, FluidSynth, FreeType, SDL_image with libjxl, SDL_ttf, SDL_sound, libvorbis, libogg, pixman, zlib, libiconv, uchardet and others) | as pinned by mkxp-z's `subprojects/*.wrap` | not individually checked here (SDL and PhysFS are zlib; OpenAL Soft and FluidSynth are LGPL; Ruby is Ruby/BSD-2-Clause) | the wrap files in https://github.com/mkxp-z/mkxp-z `subprojects/` | statically linked into `libmain.so` | P5-4 |
| SDL Android Java glue (`org/libsdl/app/*.java`) | 2.28.1 (the copy in mkxp-z's SDL) | Zlib | https://github.com/libsdl-org/SDL | copied into `engine/engine-mkxp/src/sdl/java` by the build script, not committed, excluded from `checkSpdx`; one line patched (HID manager off) | P5-4 |
| mkxp-z preload scripts (`ruby_classic_wrap.rb`, `mkxp_wrap.rb`, `win32_wrap.rb`) | `f02d586624` | CC0-1.0 (headers) | https://github.com/mkxp-z/mkxp-z `scripts/preload/` | committed unchanged under `engine/engine-mkxp/src/main/assets/mkxp/scripts/preload/`, copied out at launch | P5-4 |
