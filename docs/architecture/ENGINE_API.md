# Engine API

How the app talks to anything that runs a game. Code: `engine/engine-api`, package `com.pocketverse.engine.api.api`. Pure Kotlin; no Android types.

## Why a contract at all

`CLAUDE.md` section 6: features talk to engines only through `engine-api`, so adding Godot or Ruffle later touches no library, cheat or storage code. The contract is shaped by what differs between engines (`docs/architecture/MODULE_MAP.md`, changes 1 and 2): libretro cores can save states and take memory-write cheats; script engines (mkxp, Ren'Py) cannot. Features read `EngineCapabilities` and hide what is missing rather than assume.

## Pieces

| Type | Role |
| --- | --- |
| `EngineProvider` | One per engine family, registered by `app`. `supports(ref)`, `capabilities(ref)` (so the UI can decide before creating anything), `create(ref)`. |
| `EngineRuntime` | One running game. `load`, `start`, `pause`, `resume`, `reset`, `flushSave`, `saveState`, `loadState`, `setButton`, `setTouch`, `stop`, `close`. |
| `EngineLaunchRequest` | The `GameRecord` plus `GamePaths`. |
| `GamePaths` | Plain `File`s: `game` (read only), `save`, `state`, `autostate`, `cheats`, `engine`. Built by the app from `GameFolder`, so the folder layout stays known in one place (`core-storage`). |
| `EngineResult` | `ExitReason` (user quit, game ended, crashed) and play time. The library uses it for play stats and crash recovery. |
| `EngineLifecycle` | The legal order NEW → LOADED → RUNNING ⇄ PAUSED → STOPPED → CLOSED, enforced the same way in every engine. `close` is allowed from any state so cleanup after a crash cannot throw. |

## Decisions

- **State files are chosen by the host, not the engine.** `saveState(target)` and `loadState(source)` take a `File`. `feature-player` decides the names (`state/slot1.state`, `autostate/resume.state`), so slot UI, autostate and portability live in one place. Engines write atomically.
- **Battery saves are the engine's job.** The engine reads and writes `paths.save` itself (libretro cores do this through their SRAM interface); the host only calls `flushSave()` on pause and quit.
- **Drawing surface is `view: Any`.** `engine-api` must stay plain Kotlin because `cheats-*` modules (pure JVM) depend on it. An Android `View` type would break that. The player casts to `android.view.View` once. If this proves too loose, the alternative is a small Android-only `engine-ui` module that holds the view factory; revisit then.
- **Input is buttons plus one touch point.** Covers GBA and DS. Keyboard and mouse for the PC engines get added in Phase 5, when a script engine needs them.
- **Cheat hook (P4-7): `setCheatCodes(codes: List<String>)`.** Replaces the cheats the engine keeps applied, one core-ready string per cheat (built by `GbaCorePlanner` / `NdsCorePlanner`, which also say which enabled cheats the core cannot run). Default no-op; ignored unless `EngineCapabilities.memoryCheats`. Codes set before the game is ready are kept and applied on the first frame. How the libretro engine applies them: `docs/architecture/CHEAT_ENGINE.md`, "Applying".
- **No `reset()` in the contract.** A core's own reset is not reliable under a host: melonDS's `retro_reset` reloads the ROM from a pointer the frontend no longer owns, and hung the process (found on the device in P3-6). Starting over is a new engine (`PlayerController.reset`), which also reloads the game's save from disk.
- **`setTouch` is in picture coordinates.** 0..1 across the engine's whole picture, whatever the screen layout; the core decides which screen was touched. `setScreenLayout(STACKED | SIDE_BY_SIDE)` arranges a dual-screen game; single-screen engines ignore it.
- **`GamePaths.system`** is the shared folder for console BIOS and firmware, `<library>/.system`. Engines only read it. A hidden name keeps it out of the game list.
- **`readyListener` fires once on the first frame.** The player uses it to load the automatic state: before that the engine refuses state calls.
- **State files have a header.** `StateContainer` writes `"PVST"`, a format byte, the engine id, an engine build tag and the game's SHA-256, then the engine's own data. Loading checks all three and refuses with a message ("belongs to a different game", "saved with an older emulator version"). The tag (`mgba-662dada`) must change whenever the core is updated to a build whose states are not compatible. Thumbnails are written by the engine next to the state (same base name, `.png`). A paused game cannot be copied from the screen (PixelCopy returns "no data"), so the libretro runtime takes a picture as `pause()` begins and reuses it for states saved from the menu.
- **Failures after `load` come through `failureListener`.** A libretro core opens the game only once its view is on screen, so a bad ROM is noticed late. The listener gets a plain-language message from any thread; `stop()` then reports `CRASHED`.
- **Calls before the game has started are refused, not forwarded.** LibretroDroid crashes the whole process if state, save or input reach the native core before it exists (found on the device in P3-3). `saveState` and `loadState` return `Failed("... not finished starting yet")`; `setButton`, `reset` and `flushSave` do nothing until then. The player should attach the view, then use the engine.
- **The libretro runtime owns a private `LifecycleRegistry`.** LibretroDroid is driven by lifecycle events; `load` moves it to CREATED, `start` and `resume` to RESUMED, `pause` to STARTED (after flushing the save), `stop` to DESTROYED. The player never passes its own lifecycle.
- **No flows or coroutines in the contract.** Methods return quickly and engines own their threads. Progress and state changes for the UI are read from `lifecycle`; richer events can be added when the player needs them.

## Phase 3 plan

Hosting (LibretroDroid versus a thin host of our own) is settled by a spike on the owner's phone, not on paper (`docs/research/OPEN_SOURCE_ALTERNATIVES.md`). Facts so far:

- LibretroDroid 0.14.0 is what Lemuroid 1.17.0 uses; it is GPL-3.0 and published through JitPack as `com.github.Swordfish90:LibretroDroid`. This is compatible with our GPL-3.0-only licence.
- Lemuroid's prebuilt cores live in a submodule (`LemuroidCores`) that has no licence, so we build mGBA (MPL-2.0) and melonDS (GPL-3.0) ourselves with the NDK. NDK 27.1.12297006 and CMake are installed on the dev machine.
- P3-2 confirmed the JitPack artifact and the GPL-3.0 licence file, built both cores and ran them on the owner's phone. Decision: LibretroDroid host plus our own core builds. Results and limits: `docs/research/PHASE3_SPIKE.md`.
