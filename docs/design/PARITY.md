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
| S1 Library | Orange toolbar, hamburger, list rows with a drawn letter tile, title, kind and play time. Partial: no search, folder or import icons in the toolbar (an Import button instead), no thumbnails (letter tiles; nothing copied) | Import FAB; no ads |
| S2 Drawer | Light drawer: Games, Settings, Back to start. Partial | Favorites and History removed (owner); no Theme or Cloud rows |
| S3 Library overflow | Not built | Library rescans on start |
| S4 Settings | One scrolling page: GBA colour, PC theme, touch targets, controls opacity, DS screens, DS boot files, library orientation, About. Partial | Pocketverse-wide settings, not the reference's list |
| S5 Theme dialog | Nine colour swatches in Settings. Done | Our names; only Amber measured |
| S6 Cloud settings | Dropped. Backup and restore on hold until the end | No companion app |
| S7 About | A few lines in Settings (version, licence, font). Partial | Own text |
| S8/S9 In-game | Action row (quick save, quick load, 2x fast forward, messages), 3:2 picture, pad (L/R, D-pad, A/B, SELECT/START), editable layout. Partial: no clock or battery | No ad row; pad editor added |
| S10 In-game menu | Resume, Save state, Load state, Cheats, Screenshot, Edit controls, Reset, Exit. Partial | No Settings, Controller Settings or Speed rows (speed is the 2x button); Reset asks first |
| S11 State list | Quick slot plus 7 numbered slots with thumbnails. Done | No "Undo loading state" |
| S12-S15 Cheats | Shared cheat screen with decode status. Done | More code families |
| S16 Controller settings | Not built; pad opacity in Settings and the pad editor instead | |
| S17 Speed dialog | Not built; one 2x toggle | |
| S18 Exit confirm | Not built; Exit saves the automatic state | |
| S19 Ad | Dropped | No ads |

## NDS mode

| Reference screen | Our implementation | Deviation |
| --- | --- | --- |
| Library, empty / with ROM | Grey toolbar with a back arrow and a gear, 64 dp rows with a tile, a gear per row that opens details. Partial: no search, sort or pull to refresh | Details first (owner) |
| Overflow menu, sort menu | Not built (the sort popup has no active-option mark in the reference, nothing to copy) | |
| Settings | The shared page, DS screens and DS boot files sections. Partial | Boot files: our importer; DSiWare Manager not built |
| ROM details | PLAY (accent pill), Settings, Import old saves, Delete. Partial: no play-time tabs or config rows | |
| Emulation, portrait/landscape | Installed MelonDS control placement; screens side by side by default, stacked or automatic by setting. Done in landscape on the phone; portrait side by side not seen | Accessibility toggle |
| Pause dialog | Pause, Resume, Save state, Load state, Cheats, Screenshot, Edit controls, Reset, Exit (scrolls). Partial | More rows |
| Save-slot dialog | Quick slot plus 8 numbered slots. Done | |
| Cheats | Shared cheat screen. Done | |
| Layout list / editor | Our own pad editor (move, resize). Partial | Not the reference's editor |

## PC mode

| Reference screen | Our implementation | Deviation |
| --- | --- | --- |
| Library (grid) | Two-column cards with a drawn tile, title, kind, a card menu button. Partial: no version line or cover images | |
| Library layouts | Grid large only. Not built: Grid small and List (they exist in the reference; metrics unknown) | |
| Add menu | Import: a file, a folder, a Pocketverse package. Partial | `.jgp` and `.rga` not built (no samples); Import Archive is the file import |
| Add-game wizard | Not built (import detects the game by content) | Refusals explained in words |
| Archive import progress | Existing import dialogs. Partial | |
| Folder browser | Android's system picker | Owner's choice |
| Filter dialog, overflow menu | Not built (Settings and Back to start in the toolbar) | Compatibility List dropped by design; Backup/Restore on hold |
| Settings | The shared page. Partial: no seven collapsible groups, no per-game dropdown (a game's settings are in its menu) | Only what we ship |
| Game card menu | Cheats, Settings, Apply patch, Open folder, Export, Create shortcut, Import old saves, Delete. Done | Per-engine tools (Decrypt, Optimize Maps, Decompile) not built |
| Delete dialog | Confirm, then delete the folder. Done | No "remove from library only" yet |
| In-game overlay | Our own pad (D-pad, A, B, menu), pause menu with Resume, Cheats, Exit. Done | Not the reference's key layout; no top bar |
| Close confirmation | Not built (Exit leaves at once) | |
| Plugin info, permission flow | Not applicable (no plugin apps) | |

## Still open before a sign-off

Everything marked Partial or Not built above; the two captures still missing (`ANIMATIONS_MEASURED.md`); the owner's side-by-side review on the phone for each screen; Grid small, List and the per-engine card items for PC; the GBA clock and battery; and a real game in every mode (all three PC checks used synthetic games).
