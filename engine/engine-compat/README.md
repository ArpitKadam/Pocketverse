# engine-compat

Shared compatibility data for script engines (`engine-mkxp`, `engine-renpy`): a patch-list schema and the Windows environment shim. Design, evidence and what was left out (including why there is no path-case index): `docs/architecture/COMPAT.md`.

- **Type:** pure Kotlin/JVM library.
- **Package:** `com.pocketverse.engine.compat`. The module's public API lives in `com.pocketverse.engine.compat.api`; everything else is `internal`.
- **May depend on:** core-model, core-common. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P5-3 done. `engine-mkxp` uses `WindowsShim` and writes the per-game patch JSON (P5-4); no engine-side reader for the patches exists yet; `engine-renpy` comes in P5-5.

## API

- `PatchList`: `patches.json` v1 (`decode`, `encode`), `forGame`, `apply` (literal text replacement, the reference for the engine-side hook), `engineJson` (the per-game JSON the hook reads).
- `Patch`, `PatchEngine` (`rgss`, `renpy`), `PatchResult`, `PatchFileException`.
- `WindowsShim`: `preloadScripts` (mkxp-z's CC0 preload scripts in its order), `env(userDataDir)`, `rubyPrelude(env)`.

## Tests

`./gradlew :engine:engine-compat:test` (12 patch-list tests, 3 shim tests).
