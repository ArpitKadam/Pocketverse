# RPG Maker MV and MZ: deferred (P5-10)

**Decision: not built in Phase 5.** MV and MZ games are detected and imported (`FolderGames`, platform `rpgmaker-mv`) and stay in the library, but launching one shows "RPG Maker MV and MZ games are not supported yet" instead of an emulator error. `engine-rpgmv` stays an empty module. This page gives the reasons and what building it would take, so the decision can be reopened with facts.

On the phone, a synthetic folder with platform `rpgmaker-mv` showed in the library as "RPG Maker MV/MZ", and tapping it showed the message and stayed in the library (checked once; the first wording was cut short by Android's toast, so it was shortened).

## Why defer

- **No game to test with.** Nothing in the repository or on the phone is an MV or MZ game, and `DemoGames/` is off limits. Every other engine in Phase 5 was verified with at least a synthetic game on the phone. A WebView host built without even that would be code that looks like support and is not proven.
- **It is not what the owner plays.** The target is Pokémon and Pokémon Essentials fan games, which are RPG Maker XP, VX and VX Ace. The research already ranked MV/MZ behind XP and Ren'Py (`docs/research/OPEN_SOURCE_ALTERNATIVES.md`, "Deferred behind XP/Ren'Py").
- **No mature base to reuse.** The only open-source Android wrapper found is `cellicom/rpgmaker-to-android` (MIT, new, unproven). Unlike mkxp-z and Ren'Py, there is no engine to build or runtime to embed: the engine is the game's own JavaScript, run by Chromium.
- **The three script engines already share the hard parts.** The pad, pause menu and cheat protocol exist; MV/MZ would need its own versions of each (below), not a reuse.

## What it would take (not done, not tested)

A host activity in its own process (`:rpgmv`, like the others) around a `WebView`:
- **Files.** Serve the game folder through `WebViewAssetLoader` (a path handler on `https://appassets.androidplatform.net/`), because `file://` access is restricted and MV/MZ load scripts, JSON and audio by relative URL. `package.json` and `www/` (MV) or the root (MZ) decide the start page. Case and path quirks need checking.
- **Saves.** MV/MZ save to `localStorage` (browser builds) or `save/` (NW.js builds, through Node's `fs`). Neither exists in a plain WebView, so saves need a bridge (`addJavascriptInterface`) that maps `StorageManager` to files in the game's `save/`.
- **Input.** The pad can reuse `ScriptHost` with key events dispatched into the page (`dispatchKeyEvent` on the WebView) or through `Input._onKeyDown` calls.
- **Cheats.** A JavaScript pack that reads the same command file through the bridge and sets `$gameSwitches`, `$gameVariables`, `$gameParty.gainGold` and so on; the kinds and protocol would be new rows in `SCRIPT_CHEATS.md`.
- **Risks to measure first:** audio formats (OGG on older WebViews), WebGL performance on the moto g34 for MZ, games that need NW.js APIs (`require('nw.gui')`, `fs`), plugin compatibility, and the Chromium version on the user's phone.

## Reopen when

The owner supplies an MV or MZ game they want to play, or a project need makes it a priority. The first step would be a one-day spike: a `WebView` that loads that game's `index.html` through `WebViewAssetLoader`, with a measurement of what fails.
