# Script-engine compatibility layer (`engine-compat`, P5-3)

`engine-compat` holds the data that `engine-mkxp` (RPG Maker XP/VX/VX Ace) and `engine-renpy` share so that games built for Windows run on Android. It is a pure Kotlin module: no Android, no engine code. The engine hosts (P5-4, P5-5) consume it.

The original plan (`MODULE_MAP.md` change 3) listed three things: a patch-list schema, a path-case index, and a Win32/ENV shim spec. Reading the engines' sources showed that one of the three is already done inside the engines, so it was **not built**. What was built and what was left out, with the evidence:

## 1. Patch list: built

**Need.** Real fan games break on small things: a script that calls a method with the arguments in the wrong order, a Windows-only call. JoiPlay solves this with one `patches.json` of text replacements applied to script source before it runs (`docs/research/re/joiplay.md`, `joiplay-renpy-plugin.md` section 5: "Loaded 6 patches" in the engine log, the engine logs "Applied patch A to B"). Neither engine can do this by itself: mkxp-z's own `patches` option in `mkxp.json` is an *asset overlay* (extra folders or archives searched before the game's), not text replacement (`research/sources/mkxp-z/mkxp.json`, comment on `"patches"`).

**What exists.** `PatchList` (`com.pocketverse.engine.compat.api`):

- File `patches.json`, `schemaVersion` 1: `{ "schemaVersion": 1, "patches": [ { "id", "engine", "games"?, "file"?, "find", "replace", "note"? } ] }`. This is our own format, not JoiPlay's.
- `engine` is `rgss` (match by script title) or `renpy` (match by path under `game/`). `games` (game ids) and `file` narrow the patch; both optional.
- Matching is **literal** and replaces every occurrence, in list order, so a later patch sees an earlier one's result. A patch whose text is not found does nothing and is not reported as applied. Regular expressions are left out on purpose: Ruby, Python and Kotlin disagree on their dialect, so one pattern could behave three ways. Upgrade path: add a `regex` flag when a real game needs it, with test vectors run on both engines.
- Damaged entries are skipped with a reason ("entry 2: unknown engine") and the rest load; a file from a newer schema is refused whole (same rules as `cheats.json`).
- `engineJson(engine, gameId)` returns the patches for one game as a small JSON array. The engine host writes it into its own generated folder (never into `game/`, `MODULE_MAP.md` change 4) and the engine-side hook reads it. The hook itself (Ruby for mkxp, Python for Ren'Py) is **not written yet**: it belongs to P5-4 and P5-5, and `PatchList.apply` plus the vectors in `PatchListTest` define what it must do.
- Where the list lives (app-wide file in the library root, plus per-game entries) is **not decided here**; the class only reads and writes text.

Checked: 12 unit tests (replace all, order, literal match, filters, case and slash handling, round trip, damaged entries, newer schema, per-game JSON).

## 2. Windows shim: built, small

**What mkxp-z already does** (`research/sources/mkxp-z/scripts/preload/`, all CC0, public domain):

- `win32_wrap.rb`: a cross-platform `Win32API` covering `keybd_event`, `GetKeyState`, `GetAsyncKeyState`, `GetKeyboardState`, `ShowCursor`, `GetCursorPos`, `GetClientRect`, `ScreenToClient` and `FindWindowA`. For any other call it returns 0 and logs once (`TOLERATE_ERRORS` defaults to true in the code; the header comment suggests otherwise, the code decides).
- `ruby_classic_wrap.rb` (RPG Maker's older Ruby behaviour) and `mkxp_wrap.rb` (names mkxp renamed), listed in that order with `win32_wrap.rb` in the config comments. `kgl2_wrap.rb` is a graphics-library shim that requires `win32_wrap.rb`.

So we do **not** reimplement `Win32API`. `WindowsShim.preloadScripts` lists the three scripts in mkxp-z's order; the engine host copies them from the mkxp-z source it builds and puts them in `mkxp.json` `preloadScript`. `kgl2_wrap.rb` is left off until a game needs it.

**What was added.** `WindowsShim.env(userDataDir)` and `rubyPrelude(env)`: `USERNAME`, `COMPUTERNAME` and `USERDOMAIN` set to a fixed name, `APPDATA`, `TEMP` and `TMP` pointed into a `UserData` folder owned by the engine host. JoiPlay does the same for the first three (observed in `joiplay-rpgm-plugin.md` section 5: "Windows-flavoured scripts do not crash") and gives the game `UserData/AppData` and `UserData/Temp` (section 4). That `APPDATA` and `TEMP` are *also* needed in `ENV`, not only as engine directories, is **my assumption**; it costs nothing and is easy to drop. The generated prelude is Ruby source with single-quoted literals, so a path cannot run code (`#{}` stays text).

Checked: 3 unit tests (env paths, quoting of `'`, `\` and `#{}`, preload order). Not checked: that mkxp-z runs the prelude on Android (no mkxp-z build yet, see `PHASE5_SPIKE_MKXP.md`).

Not covered: other Win32 calls Pokémon-style games may make (none could be listed from evidence: the only RPG Maker material on this machine is a save file, no scripts). Unknown calls return 0 and log once; what that breaks is found by running real games.

## 3. Path-case index: not built

**The plan** was a lowercase index so that Windows-cased asset names resolve on Android's case-sensitive storage (JoiPlay keeps `.online_path_cache` for this).

**The evidence against building it:**

- mkxp-z indexes every accessible asset by lowercase path by default (`mkxp.json` option `pathCache`, "emulates windows case insensitivity", default enabled; `src/filesystem/filesystem.cpp`: `pathCache` maps lowercase to mixed case, `havePathCache`).
- Ren'Py's loader keeps `lower_map`, a lowercase to real-case map of the game's files, and looks names up through it (`research/sources/renpy/renpy/loader.py`).

A Kotlin index would duplicate both and could disagree with them. If a real game shows a case problem the engines do not handle, the fix belongs where that lookup happens.

**Open, not tested on Android:** whether mkxp-z's cache also covers plain Ruby file calls a game's own scripts make (`File.exist?`, `Dir.glob`, as opposed to asset loading), and games that write files with a different case than they read.

## Not in this module

- The engine-side patch hooks (P5-4, P5-5) and the `mkxp.json` writer (P5-4).
- An input-method override (JoiPlay's `j*` input functions): separate from data, belongs with the controls (P5-6).
- Importing JoiPlay's `patches.json` (format known only for the `renpy` array, `{key, value}` pairs; the RPG Maker part was not seen). Easy to add if the owner has such a file.
