# Player extras (P6-7)

Owner answers behind these: `docs/design/PHASE6_ANSWERS.md` (GBA section). They apply to the in-process players (GBA and NDS); the script engines have their own pad and menu (`SCRIPT_HOST_UI.md`).

## What was added

| Feature | Where | Notes |
| --- | --- | --- |
| Action row (GBA only) | `PlayerScreen.ActionRow` | three buttons at the top: quick save, quick load, fast forward, plus a one-second message ("Quick saved", "Quick loaded", "Screenshot saved", or the error). The picture sits under it; Favorites and History are not built, by decision. |
| Quick slot and numbered slots | `StateSlots(paths, numbered)` | the quick slot is separate (`state/quick.state`); the GBA has **7** numbered slots, the DS keeps 8. No "Undo loading state" slot (a default we chose). |
| Fast forward 2x | `EngineRuntime.setSpeed`, `PlayerController.toggleFastForward` | libretro: `GLRetroView.frameSpeed`. Toggles between 1 and 2; resets on Reset. |
| Screenshot | `EngineRuntime.captureScreenshot`, menu row "Screenshot" | PNG in `<game>/screenshots/<yyyyMMdd-HHmmss>.png` (new folder, written by the app, inside the game folder). Full size while the game runs; while the pause menu is open it is the picture taken at pause (320 px wide). |
| Reset asks first | pause menu | a dialog: "Start over?" with Reset and Cancel. All players. |
| Edit controls | menu row "Edit controls", `PadEditor`, `PadOverrides` | drag a control to move it, slider to resize it, Reset, Done. Kept per game and orientation in `<game>/controls/portrait.json` and `landscape.json` as a difference from the default layout (so a different screen size still gets a sensible layout; Reset deletes the file). All players. |

The quick-load button is the up arrow and the fast-forward button the double arrow, as the owner described.

## Verified

- `GbaExtrasTest` (6 tests): slot counts (7 and 8), quick save and load through the quick slot with their messages, fast forward calls (`speed:2`, `speed:1`), screenshot path and name, a tweaked layout applied over the default (move, resize, untouched controls unchanged), scale limits and the file round trip per orientation. The full player suite passes (6 suites).
- On the moto g34 with the owner's GBA game (`pv-mythic`): the action row showed; quick save wrote `state/quick.state` and showed "Quick saved"; the fast-forward button showed "2x"; quick load showed its message; the menu showed Screenshot, Edit controls and Reset; Screenshot wrote a PNG to `screenshots/`; the editor opened, a drag moved the D-pad, Done wrote `controls/portrait.json`, and the moved layout showed; Reset in the editor removed the file again. Left on the phone by this check: `state/quick.state` and `quick.png`, and one screenshot (the app owns them; adb cannot delete them).

## Not verified or not done

- **Speed.** The fast-forward state and the engine call were seen; the game was idle, so that it really runs twice as fast was not measured.
- **Quick load** was triggered and its message seen; that the picture came back to the saved moment was not checked.
- **The DS** got the shared parts (Screenshot, Edit controls, Reset confirm) but was not run on the phone in this task; the DS pad editor has not been tried with two screens or sideways.
- **The editor** has move and resize only. No presets, no per-resolution layouts (the reference's "layouts by resolution"), no snap grid, and no gamepad or keyboard use of the editor.
- **Screenshot while paused** is the small pause picture, not full size.

# NDS extras (P6-8)

- **Control placement.** The installed MelonDS placement was already what `PadLayouts.nds` uses (the owner's "My Layout", percentages from `UI_SPEC_NDS.md` 6.1); unchanged.
- **Screens side by side.** A new setting, "DS screens": Side by side (the default, the owner's choice), Stacked, or Automatic (stacked upright, side by side sideways, as before). `PadLayouts.nds(..., screens)` takes `DsScreens`; `PadLayout.sideBySide` tells the engine which arrangement to draw. Upright with side by side the two screens share the top strip (8:3), so each is small; that is the setting's price.
- **Boot files.** Settings has "DS boot files": a tick per file (ARM7 BIOS, ARM9 BIOS, firmware) and "Add your dumps…", which opens Android's file picker (several files at once), tells each file by its size (16,384, 4,096 and 131,072 / 262,144 / 524,288 bytes) and copies it into `<library>/.system` under the right name. A file of any other size is refused with a message. Nothing is bundled; the files are optional.
- **DSiWare manager: not built.** The bundled melonDS core does have a DSi mode, but it needs DSi BIOS, firmware and NAND dumps (`dsi_*` files) and installing DSiWare means writing into that NAND with a tool we do not have. This is its own task (an investigation first); recorded in `KNOWN_LIMITATIONS.md`.

Verified: `NdsLayoutTest` (4) for the arrangements and the unchanged control placement; `BootFilesTest` (4) for identification by size, import and refusal, a wrong-size file not counting as present, and the stored layout setting. On the phone: NDS from the home screen opened the game's details first (PLAY, Settings, Delete), PLAY ran the game (side by side, the phone was sideways), the Settings screen showed the DS screens choice and the boot files with their ticks. Not seen on the phone: side by side with the phone upright, the picker and an import (the owner's files are already in place), and Stacked.

Found and fixed during the check: the pause menu (now nine rows) was taller than a sideways screen, so it scrolls; the PLAY button was almost invisible in NDS grey, so it uses the accent colour; the NDS picture on the home screen overflowed its card when sideways.
