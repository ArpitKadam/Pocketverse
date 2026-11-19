# feature-cheats

Per-game cheat manager UI.

- **Type:** Android library.
- **Package:** `com.pocketverse.feature.cheats`. The module's public API lives in `com.pocketverse.feature.cheats.api`; everything else is `internal`.
- **May depend on:** core-*, cheats-core, engine-api, ui-theme-api. Enforced by `./gradlew checkModuleBoundaries`.
- **Status (P4-8):**
  - `CheatsController` loads and saves a game's list through `CheatStore`, adds cheats from pasted text (type detected on add), toggles, renames, deletes and changes the code type. After every change, and once on load, it hands the codes to `onCodes` (the app passes `PlayerController::setCheatCodes`). A list that cannot be read (for example a newer schema) is left untouched and changes are refused.
  - `CheatsScreen` shows the list grouped by folder, with a switch, the code type (pick one for GBA), line count, and per row either "decodes", "cannot decode: ..." or "not running: ..." (an enabled cheat the emulator cannot run, from the planner).
  - `CheatBackend` is the platform's decoders as seen from here; the app implements it over `cheats-gba` / `cheats-nds` (`CheatBackends.kt`), because features may not depend on those modules. The player shows the screen from its pause menu through a slot parameter, so `feature-player` does not depend on this module either.
  - Not done: importing a file from storage (the importers exist in `cheats-core` / `cheats-nds`, no picker yet), reorder, search, editing a cheat's code lines, DS database lookup.
- **Tests:** `CheatsControllerTest` (JVM): add and detect, save and reload, problems and skips, bad text, delete/rename/type, newer-schema file untouched.
