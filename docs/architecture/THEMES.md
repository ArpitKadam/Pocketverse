# Theme modes (`ui-theme-api`, P6-1)

Pocketverse has three UI modes that recreate the look and flow of the apps it replaces (`CLAUDE.md` section 9): GBA, NDS and PC. A mode is a `ThemeMode`. Feature modules read the active mode and never name a concrete one, so a fourth mode touches no feature module (`MODULE_MAP.md`, "ThemeMode contract").

## Parts (all in `ui-theme-api`)

| Part | What it is |
| --- | --- |
| `ThemeMode` | The contract: `id`, `displayName`, `colors`, `type`, `spacing`, `shapes`, `libraryLayout`, `libraryChrome`, `gameMenu`, `settingsLayout`, `padOpacity`. |
| `ThemeColors`, `ThemeType`, `ThemeSpacing`, `ThemeShapes` | Tokens as plain numbers (colours as `0xAARRGGBB`, sizes in dp and sp), filled by each mode from section 6 of its spec. Names are ours; values are the measured facts. |
| `LibraryLayout`, `LibraryChrome`, `GameMenuStyle`, `SettingsLayout` | Layout variants a screen picks from. Values are added when a spec needs one (adding a value breaks no mode). |
| `ThemeResolver` | Which mode a screen gets: the game's own choice (`meta.json` `ui.mode`), then the global setting, then the platform's (GBA to GBA, DS to NDS, script games to PC). `UiMode.DEFAULT` means "no choice here". Screens that belong to no game (library, settings) use the global choice, or a fallback. |
| `ThemeRegistry` | The modes this build has. A missing mode falls back to the first, so a screen always has a theme. |
| `PocketverseTheme`, `PocketTheme` | The Compose host. It sets Material's colours from the tokens and exposes the mode to screens. Switching mode is a new argument and a recomposition, so no restart and no lost state (`CLAUDE.md` 9.4). |

## Accessibility

`ThemeSpacing.accessible()` lifts toolbar, list rows and the minimum touch target to 48 dp and never lowers a larger value. `PocketverseTheme(accessibility = true)` applies it on top of any mode. The look is otherwise the mode's own, as the spec asks (original look by default, an opt-in toggle, the deviation noted). Colour contrast is not adjusted yet.

## Decisions and open points

- Colours are numbers, not Compose `Color`, so the contract and the resolver test on the JVM without a UI. Only `toColorScheme` and the host touch Compose.
- Fonts are not in the contract yet: the specs propose an open-licence geometric sans and the choice and its licence entry belong to P6-8.
- The library fallback when the global setting is `DEFAULT` is GBA, a placeholder; which mode the library should wear when no game decides is an owner question (P6-5).
- Nothing here changes a screen yet. The concrete modes are P6-2 to P6-4; settings are P6-5; applying the active mode to the library, pad and pause menu is P6-6.

## GBA mode (`ui-theme-gba`, P6-2)

`GbaTheme` is the `ThemeMode` for GBA mode, with the values of `UI_SPEC_GBA.md` section 6: orange toolbar `#FF9C00`, dark surface `#303030`, dialog `#424242`, accent `#29B6F6`, scrim 60 % black; list library with a drawer, tap-and-hold game menu, flat settings list. Sizes marked XML in the spec (toolbar 48, library row 74, gutter 16, dialog margin 26, list row 48 dp) are exact; type sizes are the middle of the spec's estimated ranges (PNG~). `GbaTokens` holds what the shared contract has no slot for (drawer colours, fixed sizes, pad piece sizes, HUD text colour) for the GBA chrome in P6-6.

Deviations and unknowns, kept on purpose:
- The display name is "Handheld"; the reference app's name and the console names are not used.
- The minimum touch target is 21 dp (the reference's SELECT and START pills), as the original look is the default; the accessibility option raises it to 48.
- The muted grey (`#888888` on `#303030`) has a contrast of about 3.5:1, under 4.5:1; kept for fidelity and covered by a test that pins it as a known deviation.
- Only the orange variant was measured. The other eight colour variants of the reference's theme dialog, the pad opacity and any light variant are unknown (spec 6.1, open question 7); nothing was invented for them.
- Fonts: not set (P6-8). Nothing uses the theme yet: the app's screens adopt it in P6-6.

## NDS mode (`ui-theme-nds`, P6-3)

`NdsTheme` carries `UI_SPEC_NDS.md` section 7: toolbar `#333333`, surface `#303030`, red accent `#F44336`, dialog `#424242`, pad fill `#525252`; a toolbar-only library of 64 dp rows whose gear opens the game's details, grouped settings pages, 56 dp toolbar. Colours were sampled from flat regions, sizes come from the dumps, type sizes are the middle of the spec's ranges. `NdsTokens` holds the rest (status bar, switch and field colours, FAB, PLAY button, row, field and control sizes).

Deviations and unknowns, kept on purpose:
- The display name is "Dual screen"; the reference app's name is not used.
- Text colours were never sampled (anti-aliased); the spec proposes white at 87 % and 60 %, flattened onto the surface here (`#DEDEDE`, `#A3A3A3`, both over 4.5:1).
- Red accent text on the surface is about 3.4:1, under 4.5:1; kept for fidelity, pinned by a test.
- The smallest control is 40 dp (utility buttons); the accessibility option raises it to 48.
- Whether a row tap launches the game or opens details, the pad's real compositing opacity, and a light theme are unknown (spec question 2, question 4, 7.1); `padOpacity` is the source default 0.5 and there is no light variant.
- The DS screen arrangement modes belong to the player (P6-6), not to the tokens.
- Fonts: not set (P6-8). Nothing uses the theme yet (P6-6).

## PC mode (`ui-theme-pc`, P6-4)

`PcTheme` is the `ThemeMode` for PC mode, in five themes chosen with `PcThemeChoice`: System (follows the phone's dark or light setting), Wallpaper (the phone's dynamic colour), Day, Night, Amoled. `PcTheme.of(choice, systemDark, wallpaper)` returns the theme; `withPrimary` applies the player's own accent colour and picks black or white text for readability. `PcTokens` holds PC-only sizes (card 95 x 127 dp, FAB, top bar, group pitch, pad key radii).

- **Night** is the measured palette of `UI_SPEC_PC.md` 6.1 (surface `#1B1B1B`, text `#E2E2E2`, pills `#C6C6C6`, pad key `#242424`), and the default.
- **Day, Amoled and Wallpaper were never captured**: their values are our design (Day light grey `#F2F2F2`, Amoled true black, Wallpaper from the colours the app reads from the system). All three keep Night's structure and meet 4.5:1 for text, muted text, text on the pill and dialog text, checked by tests. Without dynamic colour (before Android 12) Wallpaper falls back to Night. The game surface and the pad stay dark in every theme because they sit over the game.
- **One palette everywhere**: the reference's plugin dialogs used a separate blue; ours follow the launcher's palette (spec 6.5).
- Layout: two-column game grid (`GRID_LARGE`, the default grid inferred as two columns), toolbar-only chrome, the card menu per game, collapsible settings groups, 64 dp toolbar, 20 dp dialog radius. The List and Grid-small metrics and the layout submenu were not captured; `libraryRowDp` is a placeholder until P6-11.
- The smallest control is the 31 dp top-bar button; the accessibility option raises it to 48.
- The display name is "Desktop". Fonts: not set (P6-8 slice item, now P6-11). Nothing uses the theme yet (P6-6); where the theme choice is stored is P6-5.

## The app's screens (P6-5 and P6-6)

- **Home.** The app opens to `HomeScreen`: three entrances, GBA, NDS and .exe / PC, with a count and a drawn picture each (no artwork shipped). An entrance opens that kind's library (`LibraryKind`: GBA games, NDS games, RPG Maker and Ren'Py and MV/MZ) in its own mode. There is no global mode setting; `ThemeResolver.forApp` and the DEFAULT mode are no longer used by the app. Home and settings wear a neutral dark look (the PC Night theme).
- **`ThemeSelection`** (app) is the one place that knows the concrete themes: GBA with the chosen colour (`GbaVariant`, nine), NDS, PC with the chosen theme (system, wallpaper from Android's dynamic colour, day, night, amoled). A game plays in its platform's mode with the pad opacity from the settings.
- **Library chrome and layout come from the mode** (`ModeLibraryScreen`): GBA: orange toolbar, light side drawer (Games, Settings, Back to start), list rows, tap-and-hold menu. NDS: grey toolbar, rows with a gear that opens the game's **details first** (PLAY, then its actions). PC: toolbar on the surface, two-column card grid, a card menu button per game. Game actions are one list (`gameActions`): Cheats (script games), Settings, and for script games Open folder, Export, Create shortcut, then Delete; an action that is not wired is not offered.
- **Settings** (`feature-settings`): GBA colour (9), PC theme (5), larger touch targets, pad opacity (10 to 100 %, default 50), library orientation (automatic, portrait, landscape; a game's rotation never changes it). A game's own settings screen overrides the pad opacity only; the value is dimmed with "Using the global value" until set, with "Use the global value" to go back. Stored in `settings.json` (app) and `<game>/settings.json` (only when overridden).
- **Typography and shapes:** every mode uses Montserrat (SIL OFL 1.1, `ui/ui-theme-api/OFL-Montserrat.txt`) in the mode's sizes, with the mode's corner radii; the pad in the player reads its colour and opacity from the mode.
- The contract gained `toolbar`, `onToolbar`, `drawer`, `onDrawer` colours (defaulted, so a mode that does not care is unchanged).

Not done in these tasks: covers are a drawn letter tile (no artwork is read from the game folder yet); the script engines' own pad (`engine-scripthost`) still uses its fixed look and opacity; Favorites and History are not built, by decision; Open folder, Export and Create shortcut menu entries appear when P6-9 wires them.

## Verified

`feature-settings` tests (5: store, controller, overrides) and `feature-library` tests (5: kinds, filtering, game actions). `ui-theme-pc` tests (8): the measured Night palette, layout and sizes, readability of the three fixed themes, true black and light surfaces, the choice mapping, Wallpaper with and without dynamic colour, and the player accent. `ui-theme-nds` tests (5): sampled colours, differences from GBA mode in chrome, game menu and settings layout, the accessibility lift, and the contrast figures above. `ui-theme-gba` tests (6): the measured colours, the XML-exact sizes, the layout variants, the registry and resolver handing it out for GBA games, the accessibility lift, and the contrast figures above. `ui-theme-api` unit tests (7, with Robolectric for the Compose host): resolver order and platform defaults, registry fallback and its refusals, accessibility sizes, colour tokens in Material's slots, and a mode switch recomposing the same content with the new tokens.
