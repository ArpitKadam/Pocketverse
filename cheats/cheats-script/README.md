# cheats-script

Cheats for script games (RPG Maker through mkxp-z, Ren'Py), which have no cartridge-style codes: the game's own scripting language applies them.

- **Type:** pure Kotlin/JVM library. Package `com.pocketverse.cheats.script`; the public API lives in `...script.api`.
- **May depend on:** core-model, core-common. Enforced by `./gradlew checkModuleBoundaries`.
- **Parts:** `ScriptCheat` and `ScriptCheatCheck` (the model and its validation), `ScriptCheatStore` (`script-cheats.json` in the game's `cheats/` folder), `ScriptCheatProtocol` (the two text files shared with the game: `commands.txt`, `status.txt`), `ScriptPacks` (the engine-side code: `rgss_pack.rb` and `renpy_pack.rpy` are resources of this module).
- **Used by:** `engine-mkxp` and `engine-renpy` (they write the pack and publish the saved list at launch) and the app's script cheat screen (P5-9).
- **Design, kinds and limits:** `docs/architecture/SCRIPT_CHEATS.md`. Results: `docs/cheats/SCRIPT_CONFORMANCE.md`.
