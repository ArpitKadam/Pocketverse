# engine-scripthost

The on-screen pad and the pause menu for the script engines (`engine-mkxp`, `engine-renpy`), which run in their own processes and activities.

- **Type:** Android library. Package `com.pocketverse.engine.scripthost`; the public API lives in `...scripthost.api`.
- **May depend on:** engine-api. Enforced by `./gradlew checkModuleBoundaries`.
- **What it does:** `ScriptHost` adds a transparent pad and a pause menu over an engine activity's view. Pad presses leave as Android key codes through a callback the activity supplies (the activity passes them to SDL). Back and the menu button open the pause menu; Resume closes it, Cheats (when the launch intent carries the screen's intent) opens the game's cheat screen, Exit finishes the activity.
- **Parts:** `ScriptKeys` (button to key code), `ScriptPadGeometry` (where the controls sit and what a finger touches; pure, tested), `ScriptPadView` (draws and handles touches), `ScriptHost` (the views, the menu).
- **Not here:** no SDL and no engine code. Key injection is the activity's job, so this module can be tested on the JVM.
- **Design and what was run on the phone:** `docs/architecture/SCRIPT_HOST_UI.md`.
