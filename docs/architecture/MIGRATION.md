# Migrating saves from the old apps (P6-10)

`CLAUDE.md` 7.4: offer to bring saves from John GBA Lite, MelonDS and JoiPlay into a game's `save/` folder. Always copy, never modify the originals. The owner keeps all three apps installed.

## How it works

Game menu, **Import old saves…** (every game). The player picks the old files with Android's file picker (it can browse `/sdcard/Johnemulators/...`, `/sdcard/NDS Games/` and JoiPlay's game folders; an app's private data cannot be reached, nor can `Android/data` on Android 11 and up). Each file is copied to a temporary place, then `SaveMigration.plan` decides, per file, what it is and where it goes, and `apply` copies it in:

| Game | Moves | Does not move, and why |
| --- | --- | --- |
| GBA | the battery save `.sav` / `.srm`, copied unchanged to `save/<ROM name>.sav` (size checked: 512 bytes, 8, 32, 64 or 128 KiB) | John GBA Lite's states (`.jg0`, `.jga`, thumbnails): a VBA-style state that mGBA is not known to read, so only the battery save is moved |
| NDS | the battery save `.sav` (up to 16 MiB), to `save/<ROM name>.sav` | MelonDS states `.ml0` to `.ml8`: the core rejects a state of another core version (the owner's is major 13, the bundled core is 14); `.dsv` files, which carry a DeSmuME footer |
| Ren'Py | `*.save`, `persistent` and the save pictures, to `save/` | anything else |
| RPG Maker | `Save*.rxdata`, `.rvdata`, `.rvdata2`, to `game/` (where mkxp-z reads and writes saves, see `KNOWN_LIMITATIONS.md`) | anything else |

Rules kept: only the first of several battery saves is used and the rest are listed as skipped; a file that is already in the game's folder is first copied to `engine/pre-migration/<time>/` before it is replaced; a destination outside the game's folder is refused; the picked files are copies in the app's cache and are deleted afterwards. The result is said in a message: what was imported, what it replaced, what was left out and why.

## Verified

`SaveMigrationTest` (6 tests): a GBA battery save is named after the ROM and John's states are skipped with a reason; an impossible save size is refused; a DS save moves while `.ml0` and `.dsv` do not; only the first of two battery saves is used; Ren'Py and RPG Maker routing; applying copies, leaves the source byte-for-byte alone and keeps what it replaced. The menu entry shows for every game (`ModeLibraryTest`).

**Not run on the phone:** the picker and a real import. The owner's real saves are already in place in the library, and importing over them would change real data, so no test copy was made; the three formats were checked against the notes and the files seen in earlier tasks (`docs/research/re/`), not by importing from the apps' folders in this task.

## Not done

- No state migration at all (see the table). A conversion from `.jg0` to an mGBA state, or a check that mGBA loads one, would be a separate investigation.
- JoiPlay's own saves for Pokémon Essentials (`UserData/AppData/...`) were never located (`KNOWN_LIMITATIONS.md`), so an RPG Maker save is accepted by name only.
- No bulk or automatic discovery: the player picks the files. Matching a save to the right game is the player's choice (the menu belongs to one game).
