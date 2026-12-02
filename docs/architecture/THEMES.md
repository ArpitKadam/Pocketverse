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

## Verified

`ui-theme-api` unit tests (7, with Robolectric for the Compose host): resolver order and platform defaults, registry fallback and its refusals, accessibility sizes, colour tokens in Material's slots, and a mode switch recomposing the same content with the new tokens.
