# cheats-core

Canonical cheat model, storage, import/export for text, `.cht` and XML.

- **Type:** pure Kotlin/JVM library.
- **Package:** `com.pocketverse.cheats.core`. The module's public API lives in `com.pocketverse.cheats.core.api`; everything else is `internal`.
- **May depend on:** core-model, core-common, engine-api. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** `CheatText` (P4-1): pasted text to named cheats of canonical lines, with per-line errors and warnings. Storage and import/export follow in P4-6.
- **Design:** `docs/architecture/CHEAT_ENGINE.md`.
