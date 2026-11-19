# tools

Dev scripts. Each one is stdlib-only and documented here.

| Script | Purpose |
| --- | --- |
| `axml_dump.py` | Decode a binary `AndroidManifest.xml` (pulled out of an APK with `unzip`) into indented text for component, permission and intent-filter inventory. Exists because the REA Android providers are not configured on the dev machine (see `docs/research/re/TOOLING.md`). Usage: `python tools/axml_dump.py AndroidManifest.xml`. |
| `build-cores.sh` | Build the mGBA and melonDS libretro cores for arm64-v8a with the NDK into `research/build/` (gitignored). Needs the two source clones under `research/sources/`; applies `patches/melonds-libretro-android-strerror.patch`. Bash, Android SDK with NDK 27.1.12297006. |
| `mkxp-android/build.sh` | Build mkxp-z for arm64 Android (Linux or WSL, NDK r27b downloaded into the work folder) and copy `libmain.so` and SDL's Java glue into `engine/engine-mkxp` (both gitignored). Applies the six edits in `docs/architecture/MKXP_HOST.md`. About 40 minutes; needs cmake, ninja, autoconf, bison, ruby, python3-venv. |
| `spike-libretro/` | Throwaway Gradle project for the P3-2 hosting spike (LibretroDroid plus the two cores, package `dev.pocketverse.spike`). Not part of the main build. Copy the built `.so` files to `app/src/main/jniLibs/arm64-v8a/` as `libmgba_libretro.so` and `libmelonds_libretro.so`, then `./gradlew -p tools/spike-libretro :app:assembleDebug`. Launch with `--es core <lib> --es rom <file in the app's external files dir>`. |
| `cheats/gba_cipher_reference.py` | Regenerate the GameShark cipher tables and test vectors for `cheats-gba` from the mGBA clone (`python -I tools/cheats/gba_cipher_reference.py`). Vectors come from a Python transcription of mGBA's cipher. |
| `cheats/build_mgba_ref.sh`, `cheats/mgba_cheat_ref.c` | Build mGBA (library only, for the PC) and a harness that runs cheat scenarios through its real cheat engine and prints the resulting memory. Needs cmake, ninja and gcc; output goes to `research/build/mgba-host/` (gitignored). |
| `cheats/gen_gba_scenarios.py` | Writes `gba-scenarios.txt` for `cheats-gba` (hand-written plus seeded random scenarios). Pipe it through the harness (`ref.exe < gba-scenarios.txt \| grep -E "^[a-z0-9-]+ (add\|dump\|cipher\|detect\|ERROR)" > gba-expected.txt`) to get `gba-expected.txt`. The harness also encrypts Code Breaker lines with mGBA's own state and prints mGBA's format guess. |
| `cheats/build_melonds_ar_ref.sh`, `cheats/melonds_ar_ref.cpp`, `cheats/ndsar-shim/` | Build a harness around the libretro melonDS core's own `AREngine.cpp` (with a trivial RAM bus) in `research/build/ndsar/`. Needs g++. |
| `cheats/gen_nds_scenarios.py` | Writes `nds-scenarios.txt` for `cheats-nds`. Pipe it through `ar_ref.exe` and keep the `dump` lines as `nds-expected.txt`. |
| `cheats/verify_gba_cipher.sh` | Compiles mGBA's own cipher code (needs `gcc`, e.g. winget `BrechtSanders.WinLibs.POSIX.UCRT`) with `gba_cipher_driver.c` and checks it prints exactly the vectors in `cheats-gba`. |
