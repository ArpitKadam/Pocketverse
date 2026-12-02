# Phase 6: owner answers and defaults

Answers the owner gave to the open questions in `UI_SPEC_GBA.md` section 10, `UI_SPEC_NDS.md` section 11 and `UI_SPEC_PC.md` section 10 (2026-12-03), plus the defaults chosen where the owner said "decide it yourself". They override the specs where they differ. Items marked **default** are ours and can be changed on request.

## Structure

- **No global mode setting.** On opening, the app shows three entrances: **GBA**, **NDS**, **.exe / PC**. Opening one shows the games of that kind, in that mode's look. (Replaces the "global default plus per-game override" idea: `ThemeResolver.forApp` and the global `UiMode` setting go away; the home screen picks the mode.) The home screen itself uses a neutral Pocketverse look (**default**, to be designed in P6-5).
- Dark only for GBA and NDS modes. PC mode keeps its theme choices (below).
- The library keeps its own orientation, independent of a game's rotation (PC spec question 10).
- "Make it beautiful": the fonts, spacing and motion get real design effort, within the specs' measured values and the no-copied-assets rule. One open-licence geometric sans (Montserrat, OFL) for all three modes, logged in `THIRD_PARTY.md`.

## GBA mode

- All **9 colour variants** of the theme dialog (our own names; only orange was measured, the other eight are designed by us from the spec's variant list).
- The pad **layout editor** is wanted (move and resize controls, saved per game and per orientation).
- Up-arrow in the action row loads the quick slot. Fast-forward jumps to **2x** speed.
- The game picture sits directly under the status bar (no ad row gap).
- Save states: the **quick-save slot is separate**, plus **7 numbered slots**. No "Undo loading state" slot (**default**, as the owner named only the two groups).
- **Favorites and History are removed**; the drawer keeps the list view only.
- Reset asks for confirmation (**default**). Screenshot is written into the game's own `screenshots/` folder, with a short "Screenshot saved" label (**default**; keeps the rule of never writing outside the game folder).
- "Cloud settings" is not replaced for now; backup and restore is on hold until the end of the phase.

## NDS mode

- Library tap opens the **game's details first**, then PLAY.
- Control placement: the **installed MelonDS placement** (controls inset about 26 dp, SELECT and START left of centre).
- Screen layout: **cards side by side** is the layout the owner uses (the core's side-by-side arrangement); stacked stays available.
- Pad opacity: 50 % default with a setting (**default**).
- **Boot firmware and the DSiWare manager are in scope** (later task).

## PC mode

- Settings groups: only those for engines we ship (App, Gamepad, Ren'Py, RPG, P.Essentials); HTML (MV/MZ) when that engine exists; no Flash.
- Themes: **System, Wallpaper (dynamic colour), Day, Night, Amoled** (**default**; Day and Amoled designed by us, Night is the default).
- Importing: Android system file picker. **Both** JoiPlay package (`.jgp`) and `.rga` patch import are wanted, best effort and later (the formats are undocumented, so each needs its own spike).
- Per-game inherit-or-override display: dimmed value with a marker for settings that differ from global (**default**: yes).
- Card menu for Ren'Py and MV/MZ games (**default**): Edit, Export, Delete, Open Folder, About, Settings, Create Shortcut, plus Decompile Scripts for Ren'Py; the RPG Maker-only items (Decrypt Files, Optimize Maps, scripts) are hidden for other engines.
- Top bar: "normal stuff" (volume and gear as a regular app bar; nothing special to reproduce).

## All modes

- Menus are fully focus-navigable: D-pad plus A and B for select and back.
- Capture pass (**default**): the missing screens (PC on-screen keyboard overlay, portrait pad, layout submenus, sort lists, NDS sort tick) are captured read-only from the owner's phone by us, in P6-8.
- A **screen-recording pass** for transitions and animations is wanted, replacing the proposed defaults in the specs' animation sections (P6-8; recording needs the phone).
- Migration of old saves: yes. All the reference apps stay installed on the phone, so migration reads from their folders and only ever copies.
- Licence stays GPL-3.0-only (the owner answered "yes" to the current choice; say so if "or later" was meant).
- Nothing is replaced for now in branding (name and logo stay; the trademark risk stays in `KNOWN_LIMITATIONS.md`).
- MV/MZ stays deferred (`MV_DECISION.md`).
- Mode display names (**default**): "Handheld" (GBA), "Dual screen" (NDS), "Desktop" (PC); the three entrances on the home screen are labelled GBA, NDS and .exe / PC, as the owner named them.
