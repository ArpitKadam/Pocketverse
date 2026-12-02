# Parity with the reference apps (`CLAUDE.md` 9.5)

Per screen: what the reference does (in words), what Pocketverse does now, and where it differs on purpose. "Done" means built and seen on the owner's phone; "Partial" means some of it; "Not built" says so. Reference behaviour comes from `UI_SPEC_GBA.md`, `UI_SPEC_NDS.md`, `UI_SPEC_PC.md`; owner decisions from `PHASE6_ANSWERS.md`.

**This table is not a sign-off.** The task is complete only when the owner has compared each screen side by side and approved it (`CLAUDE.md` 9.5). Side-by-side pictures of the three libraries (reference left, ours right) were made in the gitignored workspace (`.re-workspace/shots/sbs-*.png`) and look close in layout, colour and density; the rest below is the honest gap list.

## Structure (all modes)

| Reference | Pocketverse | Deviation |
| --- | --- | --- |
| Three separate apps | One app. Home screen with GBA, NDS and .exe / PC entrances; each opens its own library in its own look. Done | Owner's design; replaces the "global mode" idea |
| Fonts unknown | Montserrat (OFL) for all three modes. Done | Substitute chosen by the owner's approval |
| Dark, sometimes light | GBA and NDS dark only; PC has System, Wallpaper, Day, Night, Amoled. Done | Day, Amoled and Wallpaper values are our design |
| Touch targets under 48 dp in places | Original sizes by default; "Larger touch targets" in Settings lifts to 48 dp. Done | Accessibility toggle, as the specs plan |

## GBA mode

| Reference screen | Our implementation | Deviation |
| --- | --- | --- |
| S1 Library | Orange toolbar with hamburger, search, import-a-folder, import-a-file and overflow icons (all drawn); list rows with the game's last picture (its resume picture) or a drawn letter tile, title, kind and play time. Built and unit tested; not yet seen on the phone. | Import button replaced by the toolbar icons; no ads; unplayed games show the letter tile, not black |
| S2 Drawer | Light drawer: Games, Theme, Settings, Help, About, Back to start. Built and unit tested; not yet seen on the phone. | Favorites and History removed (owner); Theme opens the Settings page; no Cloud row (backup on hold) |
| S3 Library overflow | Overflow with the three sort choices (a tick on the active one) and Rescan storage. Done on the phone | The reference's "View" entry has no counterpart (one list layout) |
| S4 Settings | One scrolling page: GBA colour, PC theme, touch targets, controls opacity, DS screens, DS boot files, library orientation, About. Done | Different by design: it holds Pocketverse-wide settings, not the reference's list (video, audio and layout choices belong to the cores or to the in-game menu) |
| S5 Theme dialog | Nine colour swatches in Settings. Done | Our names; only Amber measured |
| S6 Cloud settings | Dropped. Backup and restore on hold until the end | No companion app |
| S7 About | A dialog from the drawer (version, licence, source address, font, no ads) plus the lines in Settings. Built and unit tested; not yet seen on the phone. | Own text and icon-free |
| S8/S9 In-game | Action row (quick save, quick load, 2x fast forward, messages), 3:2 picture, pad (L/R, D-pad, A/B, SELECT/START), editable layout, grey clock (12-hour, bottom left) and battery percent (bottom right). Done in portrait on the phone; landscape not seen | No ad row; pad editor added; no "Clock & Battery meter" switch (always shown) |
| S10 In-game menu | Pause, Resume, Save state, Load state, Cheats, Screenshot, Edit controls, Controller settings (GBA), Speed, Reset, Exit. Built and unit tested; not yet seen on the phone. | No in-game Settings row (settings are app-wide); Reset asks first |
| S11 State list | Quick slot plus 7 numbered slots with thumbnails. Done | No "Undo loading state" |
| S12-S15 Cheats | Shared cheat screen with decode status. Done | More code families |
| S16 Controller settings | Four check rows: hide virtual pad, A autofire, B autofire, L and R latching. Built and unit tested; not yet seen on the phone. | The reference's "Toggle L/R" meaning is unknown; ours latches the shoulder buttons (one tap holds, the next lets go). Choices last for the session |
| S17 Speed dialog | Radio rows x1 (default), x2, x4, x8, x16, beside the 2x button. Built and unit tested; not yet seen on the phone. | No x0.25 or x0.5: the emulator core only speeds up (`KNOWN_LIMITATIONS.md`) |
| S18 Exit confirm | "Leave the game?" with the play time and Save, Don't save, Cancel. Built and unit tested; not yet seen on the phone. | Don't save skips the resume state only; the game's own save is still written by the core |
| S19 Ad | Dropped | No ads |

## NDS mode

| Reference screen | Our implementation | Deviation |
| --- | --- | --- |
| Library, empty / with ROM | Grey toolbar with a back arrow, search, sort and overflow icons, 64 dp rows with a tile, a gear per row that opens details. Pull down to refresh, and Refresh ROM list in the overflow. Rows show the game's last picture or a drawn tile. Built and unit tested; not yet seen on the phone. | Details first (owner) |
| Overflow menu, sort menu | Overflow: Refresh ROM list, Settings (Boot firmware and DSiWare Manager are not there; boot files live in Settings). Sort popup: Unsorted, Name, Recently played, with a tick on the active one. Done on the phone | The reference's popup has icons per option and no tick; the tick is ours, for clarity |
| Settings | The shared page, DS screens and DS boot files sections. Done | Different by design: shared page; boot files use our importer; DSiWare Manager not built |
| ROM details | The game's picture and title, then Play time, Played, Last played and Added rows, PLAY (accent pill), Settings, Import old saves, Delete. Built and unit tested; not yet seen on the phone. | No tabs (nothing to put in a second one) and no RetroAchievements |
| Emulation, portrait/landscape | Installed MelonDS control placement; screens side by side by default, stacked or automatic by setting. Done in landscape on the phone; portrait side by side not seen | Accessibility toggle |
| Pause dialog | Pause, Resume, Save state, Load state, Cheats, Screenshot, Edit controls, Reset, Exit (scrolls). Done | More rows than the reference (Speed, Screenshot, Edit controls) |
| Save-slot dialog | Quick slot plus 8 numbered slots. Done | |
| Cheats | Shared cheat screen. Done | |
| Layout list / editor | Our own pad editor (move, resize, reset), per game and orientation. Done | Different by design: not the reference's editor, no list of saved layouts |

## PC mode

| Reference screen | Our implementation | Deviation |
| --- | --- | --- |
| Library (grid) | Cards with the game's own cover (Set cover… in the card menu) or a drawn tile, title, kind and a card menu button. Built and unit tested; not yet seen on the phone. | No version line: Pocketverse does not store a game version |
| Library layouts | Overflow, Layout: Grid (small, 3 columns), Grid (large, 2 columns, the default), List with a card-menu button, a tick on the active one. Done on the phone | Metrics are ours (the reference's were not measured); the choice is kept while the app runs, not across restarts; no "Disable Animations" switch |
| Add menu | Import: a file, a folder, a Pocketverse package. Partial | `.jgp` and `.rga` not built (no samples); Import Archive is the file import |
| Add-game wizard | No wizard: import detects the game by content; Rename… and Set cover… in the card menu replace the wizard's name and icon fields. Built and unit tested; not yet seen on the phone. | No version field; refusals explained in words |
| Archive import progress | Dialog with the phase, a progress bar, bytes done of total, percent and Cancel. Done | Cancel and percent added beyond the reference |
| Folder browser | Android's system picker | Owner's choice |
| Filter dialog, overflow menu | Filter icon opens a dialog with a search box, the sort choices, Clear and Filter; overflow has Layout, Rescan storage, Settings; Back to start is the toolbar's back arrow. Done on the phone | No Type row (one kind of library); Compatibility List dropped by design; Backup/Restore on hold; Help and About not built |
| Settings | The shared page. Done | Different by design: no seven collapsible groups (only engines we ship have settings), no per-game dropdown (a game's settings are in its card menu) |
| Game card menu | Cheats, Settings, Apply patch, Open folder, Export, Create shortcut, Import old saves, Delete. Done | Per-engine tools (Decrypt, Optimize Maps, Decompile) not built |
| Delete dialog | Confirm, then delete the folder. Done | No "remove from library only" yet |
| In-game overlay | Our own pad (D-pad, A, B, menu), pause menu with Resume, Cheats, Exit. Done | Not the reference's key layout; no top bar |
| Close confirmation | "Do you want to close the game?" No and Yes before Exit game closes a script game. Built and unit tested; not yet seen on the phone. | None |
| Plugin info, permission flow | Not applicable (no plugin apps) | |

## Still open before a sign-off

Everything marked Partial or "not yet seen on the phone" above (the phone was locked when these were finished); the two captures still missing (`ANIMATIONS_MEASURED.md`); the owner's side-by-side review on the phone for each screen; the per-engine card items for PC; the GBA clock in landscape; and a real game in every mode (all three PC checks used synthetic games).
