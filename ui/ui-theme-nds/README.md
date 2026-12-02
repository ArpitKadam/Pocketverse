# ui-theme-nds

NDS mode theme (spec `docs/design/UI_SPEC_NDS.md`).

- **Type:** Android library.
- **Package:** `com.pocketverse.ui.theme_nds`. The module's public API lives in `com.pocketverse.ui.theme_nds.api`; everything else is `internal`.
- **May depend on:** ui-theme-api. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P6-3: `NdsTheme` (the `ThemeMode` with the sampled values of `docs/design/UI_SPEC_NDS.md`) and `NdsTokens` (NDS-only colours and sizes). Not yet applied to the app's screens (P6-6). Notes and deviations: `docs/architecture/THEMES.md`.
