# Animations measured on the reference apps (P6-11)

The owner asked for a screen-recording pass to replace the "PROPOSED" animation defaults in the three specs (section 8 of each). Done on the owner's own phone with Android's `screenrecord`, driving each app normally (a few guarded taps, no changes made in any app). `tools/capture/motion.py` finds the bursts of motion in a recording from the frame differences and times them with the video's own timestamps. Android's recorder gives about 60 frames per second in motion, so each time is good to about one frame (16 ms). Raw recordings stay in the gitignored workspace.

| App | Action | Measured | Notes |
| --- | --- | --- | --- |
| John GBA Lite | navigation drawer opens (hamburger tap) | **333 ms** | 21 frames, strong motion (the drawer and its scrim) |
| John GBA Lite | drawer closes (tap on the scrim) | **334 to 348 ms** | |
| MelonDS | sort popup opens | **about 140 to 190 ms** | small area, threshold lowered to 0.1 |
| MelonDS | sort popup closes (Back) | not separable | too quick or too small to tell from the recording |
| MelonDS | Settings opens from the overflow menu | **about 400 ms** | includes the menu closing first |
| MelonDS | Back from Settings to the library | **about 200 ms** | |
| JoiPlay | overflow menu opens | **about 200 ms** | |
| JoiPlay | overflow menu and submenu close (Back) | under 50 ms in short bursts | effectively instant |

Other facts seen while capturing:
- JoiPlay's Layout submenu has **Grid (Small)**, **Grid (Large)**, **List** and a **Disable Animations** checkbox. The first three answer the spec's open question about the layout choices; Pocketverse's PC mode offers the same layouts (the list and small-grid metrics are still not measured, only that they exist) and does not add an animation switch (see below).
- JoiPlay's filter dialog is a search box with a drop-down, a "Type" row (All), a "Sort" row (Unsorted), a "Set as default sorting" checkbox and Clear and Filter pill buttons; it is a rounded dark card on a scrim.
- MelonDS's sort popup has an icon beside each option (A to Z, a clock) and **no tick or other mark on the active option**: the spec's question 6 is answered, nothing to reproduce.
- MelonDS's overflow menu: Boot firmware (with a submenu arrow), DSiWare Manager, Refresh ROM list, Settings.
- JoiPlay's overflow menu: Layout (submenu), Compatibility List, Settings, Backup/Restore, Remove Missing Games, Help, About.

## What was applied

- **Screen changes** in the app (Home to a library to settings): a fade and a short slide, **250 ms in and 150 ms out**, within the 200 to 400 ms the reference apps took for a screen change; going back slides the other way.
- **Menus and dropdowns** keep Material's own timing, which is in the same range as the 140 to 200 ms measured for the popups.
- **The drawer** uses Material's drawer animation, not the 333 ms measured; the difference was not worth a custom drawer.
- **Pad press, dialog enter and exit, the drawer scrim** were not measured separately (they are too small or fast for this method) and keep the specs' proposed values or Material's.

## Not measured

- Anything in a game's own screen (the in-game menus, state slot dialogs, fast-forward indicator), because the recordings were of the apps' library screens: JoiPlay has no game in it at the moment and a game launch in the other two would load the owner's games.
- Transitions in landscape, and the reference apps' behaviour when "Disable Animations" is on.
- Easing curves: the method gives durations, not curves.

## What was not captured

The spec's remaining capture requests need a game running in JoiPlay's plugins: the on-screen keyboard overlay and the portrait pad. JoiPlay's library was empty and its plugin games were removed in an earlier task, so these two stay open (`KNOWN_LIMITATIONS.md`); nothing in Pocketverse depends on them (the script pad is our own design, `SCRIPT_HOST_UI.md`).
