# ui-theme-gba

GBA mode theme (spec `docs/design/UI_SPEC_GBA.md`).

- **Type:** Android library.
- **Package:** `com.pocketverse.ui.theme_gba`. The module's public API lives in `com.pocketverse.ui.theme_gba.api`; everything else is `internal`.
- **May depend on:** ui-theme-api. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P6-2: `GbaTheme` (the `ThemeMode` with the measured values of `docs/design/UI_SPEC_GBA.md`) and `GbaTokens` (GBA-only drawer, HUD and size tokens). Not yet applied to the app's screens (P6-6). Notes and deviations: `docs/architecture/THEMES.md`.
