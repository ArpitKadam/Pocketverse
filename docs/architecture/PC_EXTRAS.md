# PC mode extras (P6-9)

Owner answers behind these: `docs/design/PHASE6_ANSWERS.md` (PC section).

## Card menu per game

`gameActions` builds one list for the game's menu; PC mode shows it as the card menu (the "⋯" button on each card, or press and hold). For Ren'Py and RPG Maker games, in this order: Cheats, Settings, Apply patch, Open folder, Export, Create shortcut, Delete. An action that is not wired is not offered. MV/MZ cards get the same list (the engine is not built, `MV_DECISION.md`). The RPG Maker-only items of the reference (Decrypt Files, Optimize Maps, scripts) are not built, so they do not appear; Decompile Scripts for Ren'Py is not built either.

- **Settings** opens the game's own settings (pad opacity override, dimmed until set).
- **Open folder** shows the game folder's path with a Copy path button. Android 11 and up stop apps from opening another app's folder in the file manager, so a real "open in files" is not possible from here.
- **Create shortcut** asks the launcher to pin a shortcut that starts the game (`ShortcutManager.requestPinShortcut`); launchers that cannot pin say so.
- **Delete** asks first, as before.

## Our own package: Export and Import

`GamePackages` (`core-storage`):
- **Export** writes a zip of the whole game folder (`meta.json`, `game/`, `save/`, `state/`, `autostate/`, `cheats/`, `art/`, the pad layouts and settings), without `engine/` (generated caches and logs), through the system "create document" picker. Copying the package to another phone and importing it restores the game with saves, states and cheats (`CLAUDE.md` 7.1).
- **Import a Pocketverse package** (the Import button's menu) reads a package through the system picker. It needs a valid `meta.json` at the top; every entry is checked so nothing can land outside the game's folder (zip-slip); a game with the same content hash is refused; nothing is visible in the library until it is complete. Errors are said in plain words.
- **Apply patch** copies a zip's files over the game's `game/` folder. Each file it replaces is first copied to `<game>/engine/patch-backups/<time>/`, so the patch can be undone by hand. A zip with one top-level folder is applied from inside it.

Verified by `GamePackagesTest` (7 tests): a package restores a game with its saves and cheats and leaves out generated files; the same package twice is refused; a zip without `meta.json` and a file that is not a zip are refused and leave nothing behind; a `../` entry is refused; a patch replaces files, saves the originals, adds new ones, makes no backup when it only adds, and refuses an escaping path. On the phone: the PC card menu showed all seven entries and Open folder showed the path. **Not run on the phone:** the system pickers (Export, Import package, Apply patch) and the shortcut pin; they sit behind Android's own screens and were covered by the unit tests of the logic only.

## JoiPlay's `.jgp` and `.rga`: spike result, nothing built

The owner wants both formats read. What is known: a `.jgp` is JoiPlay's game package (the installer has a VIEW filter for it, and its game menu can export one that carries files, metadata and the game's settings; `docs/research/re/joiplay.md`); an `.rga` is the patch file for its "Import RGA File". Neither format is documented anywhere we found, the reference app is closed source, and **no sample of either was available**: a search of the phone's shared storage found none (JoiPlay's own folder there holds `games`, `RTP` and `patches.json`). Guessing a container layout would mean building a reader for a format nobody has looked at, so nothing was built. To do this: please share one `.jgp` (a small game exported from JoiPlay) and one `.rga`. The reader would then be a spike of its own (identify the container, list its entries and its metadata, map them to `meta.json` and the game folder), not a promise yet.
