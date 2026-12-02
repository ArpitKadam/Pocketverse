# Script engines: on-screen pad and pause menu (`engine-scripthost`, P5-6)

RPG Maker (mkxp-z) and Ren'Py games run in their own processes and activities (`MKXP_HOST.md`, `RENPY_HOST.md`). The player screen cannot draw over them, so the controls live in the engine's activity. This page records the shape, the decisions, and what was run on the phone.

## Shape

```
engine activity (MkxpActivity, RenpyActivity), process :mkxp or :renpy
   -> ScriptHost.install()  adds ScriptPadView and the pause menu over SDL's view
        finger on the pad  -> PadState (sends changes only) -> ScriptKeys -> sendKey(keyCode, down)
                           -> SDLActivity.onNativeKeyDown / onNativeKeyUp  (SDL injects the key into the engine)
        menu button or Back -> ScriptHost.toggleMenu()  (pad hides, held buttons are released)
        Resume              -> toggleMenu()
        Exit game           -> onExit -> activity.finish() -> process ends (onDestroy)
```

- The pad and the menu are Android Views added with `Activity.addContentView`, over the engine's surface. They are not Compose: the engine activities extend SDL's activity, which has no Compose owner.
- `engine-scripthost` holds the code, depends only on `engine-api`, and has no SDL. Each activity passes in the key sender, so the module tests on the JVM.

## Keys

The pad sends Android key codes, and SDL maps them to the engine's keys. Only keys that both engines read for the same action are used.

| Pad | Key sent | mkxp-z (`src/input/keybindings.cpp`) | Ren'Py (`renpy/common/00keymap.rpy`) |
| --- | --- | --- | --- |
| Up, Down, Left, Right | D-pad keys | Input Up, Down, Left, Right | focus and input arrows (`anyrepeat_K_UP` etc.) |
| A | Enter | Input C (confirm) | `dismiss`, confirm |
| B | X | Input B (cancel) | unbound |

Not used: Escape. mkxp-z binds it to B, but Ren'Py opens its game menu on it, so B sends X instead.

## Pad layout

Positions are fractions of the shorter screen side, so the same layout works upright and sideways (`ScriptPadGeometry`):
- D-pad: bottom left. A is bottom right, B is left of A, the menu button is top right.
- A diagonal on the D-pad presses two directions. A dead zone at the D-pad's centre presses nothing.
- Each finger is tested separately, so two thumbs work together.

Deviation: the layout is fixed. The GBA and DS players have editable pads (`UI_SPEC_NDS.md`); script pads are not editable yet (ponytail, see `KNOWN_LIMITATIONS.md`).

## Back and the menu

- Back opens the pause menu (the GBA and DS players do the same). Back again closes it.
- Ren'Py's own Back is rollback or its game menu. The host takes it, so Back does not roll back a Ren'Py game. Rollback is not on the pad.
- Cheats (P5-9) opens the game's cheat screen, an activity of the main process (`SCRIPT_CHEATS.md`); the game is paused by Android while it is on top. The entry shows only when the launch intent carries the screen's intent.
- Exit game ends the game and the process. Nothing is saved on Exit: neither engine gives the host a state to save (see autostate).

## Autostate: not built

Neither engine exposes a state the host can write or read. mkxp-z keeps its state inside the RGSS game's own save calls; Ren'Py's saves are made by the game's script. An autostate written by the host would need a snapshot API neither engine has. So `saveStates` is false for these engines, and the pause menu has no save or load entry. A game's own save (an RGSS `Save1.rxdata`, a Ren'Py `renpy.save`) is the only save.

## Why `EngineRuntime` is not implemented for these engines

`EngineRuntime` is a view-based contract: `feature-player` owns the surface, feeds the pad, and reads frames and state. An out-of-process SDL activity gives the host no frame and no state, so an implementation would be empty methods behind a claim of support. The launch path stays as it was: the library starts the engine's intent and the player screen finishes (`MKXP_HOST.md`, `RENPY_HOST.md`).

## Changes outside the new module

- `PadState` moved from `feature-player` to `engine-api` (it is `PadButton` logic and the script host needs it). Its `held` set is read-only for drawing.
- `MkxpActivity` and `RenpyActivity`: Back opens the menu instead of closing; `onCreate` installs the host; key sending goes through SDL's static key methods.

## Phone run (moto g34, P5-6 build over the P5-5 build)

Two synthetic games: `rgss-test` (RPG Maker, 3 files) and `renpy-test` (Ren'Py, 2 files). Every tap was checked against the top activity first and a screenshot was read before choosing a target.

- **Pad drawn** over both games, in landscape: D-pad bottom left, B and A bottom right, menu top right.
- **D-pad and B reach mkxp-z.** Holding the right arm and B (400 ms each) logged `pv-test: dir4 6`, `dir4 0`, `B down`, `B up`. Holding A logged `C down` and `C up`.
- **A advances Ren'Py.** Holding A (300 ms) moved the first line to the second ("If you read this, the game folder in the library was used.").
- **Pause menu.** The menu button opened "Paused", Resume and Exit game, and hid the pad. Resume closed it. Back opened and closed it once each (two presses, two toggles, no double firing), in both engines.
- **Exit game** returned to the library, and the `:mkxp` and `:renpy` processes ended in both cases.
- **The game keeps running under the menu.** The RPG Maker frame counter went on (`frame 1200`, then `frame 1500`) with the menu open, and the Ren'Py scene stayed on screen dimmed. The pause menu does not freeze the engine.
- **Quick adb key taps were not seen by the test game.** `input keyevent KEYCODE_ENTER` and `KEYCODE_X` left no log line, while `KEYCODE_DPAD_RIGHT` did. The test samples held state per frame, so a tap shorter than a frame can be missed. The pad holds each key for the duration of the touch, so it was not affected. Not investigated further.
- The test game first ran without `Input.update` in its loop, so it saw no keys at all; that was a bug in the test game, fixed in `.re-workspace/make-rgss-test.rb`.

Not proven: a real game's controls (menus, walking, text input); a game that needs keys the pad does not send (START, SELECT, L, R, shoulder keys, Escape); the Ren'Py game's own menu keys; gamepad and hardware keyboard routing; the layout in portrait, which was not run.

Both test games were deleted through the app's Delete action after the run, and only `pv-gold` and `pv-mythic` remain on the phone.
