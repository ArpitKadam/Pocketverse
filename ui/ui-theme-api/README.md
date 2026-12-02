# ui-theme-api

`ThemeMode` contract: tokens, library and in-game chrome variants, settings layout, transitions.

- **Type:** Android library.
- **Package:** `com.pocketverse.ui.theme_api`. The module's public API lives in `com.pocketverse.ui.theme_api.api`; everything else is `internal`.
- **May depend on:** core-model. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P6-1: the `ThemeMode` contract and its token types, `ThemeResolver` (game, global, platform order), `ThemeRegistry`, and the Compose host `PocketverseTheme` with an accessibility option. Concrete modes are P6-2 to P6-4. Design: `docs/architecture/THEMES.md`.
