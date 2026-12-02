# ui-theme-pc

PC mode theme (spec `docs/design/UI_SPEC_PC.md`).

- **Type:** Android library.
- **Package:** `com.pocketverse.ui.theme_pc`. The module's public API lives in `com.pocketverse.ui.theme_pc.api`; everything else is `internal`.
- **May depend on:** ui-theme-api. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P6-4: `PcTheme` in five themes (System, Wallpaper, Day, Night, Amoled) with the measured Night palette, `withPrimary` for a player accent, and `PcTokens`. Not yet applied to the app's screens (P6-6). Notes: `docs/architecture/THEMES.md`.
