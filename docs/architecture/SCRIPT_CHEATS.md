# Cheats for script games (`cheats-script`, P5-7 and P5-8)

GameShark, Action Replay and Code Breaker are cartridge formats and do not exist for RPG Maker or Ren'Py games (`CLAUDE.md` 8.1). Script games get cheats that the game's own scripting language applies: a small pack runs inside the game, and the app tells it what to do through two files. This page is the design; results are in `docs/cheats/SCRIPT_CONFORMANCE.md`.

## Shape

```
cheat list  <game>/cheats/script-cheats.json     ScriptCheatStore (the player's list, saved by the app)
   |  ScriptCheatProtocol.publish / publishSaved
   v
<game>/engine/cheats/commands.txt                 enabled, valid cheats of this engine, with a revision number
   |  read about twice a second by the pack inside the game
   v
pack: rgss_pack.rb (mkxp-z preload script)   or   renpy_pack.rpy (Ren'Py init python)
   |  applies the cheats; reports per cheat
   v
<game>/engine/cheats/status.txt                   revision read, and ok / wait / error per cheat
```

- The pack is a resource of `cheats-script`. The engine host writes it with the paths filled in (`MkxpLaunchFiles` for RGSS; `RenpyLaunchFiles` for Ren'Py, P5-8) and loads it as a preload script or as a script in the generated pack folder, so nothing is written into `game/`.
- At launch the host publishes the saved list, so cheats are active from the first frames. While the game runs, the cheat screen publishes again after each change (P5-9) and the pack picks it up on its next poll. The game process only reads the file; the app only writes it.
- Everything is plain text so Ruby and Python need no library. A broken or half-written file is ignored (`AtomicFiles` makes the write atomic; the pack also skips a file whose first line is not `pvcheats<TAB>1`).

## The cheat screen (P5-9)

`ScriptCheatsController` and `ScriptCheatsScreen` (`feature-cheats`) edit the list. After every change the controller saves `script-cheats.json` and publishes `commands.txt`. The screen shows, per cheat, a switch, its kind and mode, and the game's answer (`Applied by the game`, `Waiting: ...`, `The game reported: ...`), read from `status.txt` only when the game has read the revision now in the command file.

Two ways in, both to the same `ScriptCheatsActivity` in the main process:
- the library: long-press a script game, then Cheats (shown for RPG Maker and Ren'Py games only);
- the running game: the pause menu has a Cheats entry. The engine's activity starts the intent that `PlayerActivity` passed in its launch intent (`ScriptHost.EXTRA_CHEATS`), so the engine modules know nothing about the screen.

While the screen is on top, the game's activity is in the background and **SDL pauses the game**, so the pack does not poll. The game picks up the final list when the player comes back. Consequence for "once" cheats: switching one off and on again without returning to the game in between is invisible to the pack, which never saw the off state, so the cheat is not applied again. Off, back to the game, then on, back again applies it again (checked on the phone with gold).

## Cheat kinds

| Kind | Engine | a | b | once | freeze |
| --- | --- | --- | --- | --- | --- |
| `switch` | RGSS | switch id | 1 or 0 | set | set again each poll |
| `variable` | RGSS | variable id | integer | set | set again |
| `gold` | RGSS | amount | | add the amount | keep gold at least the amount |
| `item` | RGSS | item id | count | add the count | keep at least the count |
| `heal` | RGSS | | | restore the party | restore again |
| `ruby` | RGSS | Ruby code | | run | run each poll |
| `set` | Ren'Py | variable name, dots allowed | Python literal | set | set again |
| `python` | Ren'Py | Python code | | run | run each poll |

`ScriptCheatCheck` validates the arguments before a cheat is saved or published. The two code kinds (`ruby`, `python`) run what the player typed, in the game's own interpreter, on the player's own device: they are the way to reach Pokémon Essentials' money, bag and party (`$Trainer`, `$player`, `$PokemonBag`), which are not RPG Maker's own party objects. No Essentials-specific kind was built (see limitations).

## Semantics

- **Poll.** The pack counts frames (RGSS: every 20 `Graphics.update` calls, 0.5 s at RPG Maker XP's 40 fps) or periodic callbacks (Ren'Py: every 10, about twice a second) and re-reads `commands.txt` then.
- **Revision.** The app raises the number with every write. A higher revision replaces the pack's list. A cheat that is no longer listed is forgotten, so switching a "once" cheat off and on again applies it again. The same id is not applied twice for one revision.
- **Wait.** A cheat that needs game data that does not exist yet (the title screen has no `$game_party`) reports `wait` and is tried again, never marked done.
- **Errors.** Every failure is caught and reported as `error` with the exception text; the game keeps running. The pack never raises into the game.
- **RGSS versions.** XP (`rgss1`) uses `$game_party.actors`, `gain_item(id, n)`; VX and VX Ace use `members`, `recover_all` and `$data_items[id]`. Unknown variants use the VX Ace form.

## Where the pack hooks in

- RGSS: it wraps `Graphics.update` (alias, then call the original, then tick). mkxp-z runs its preload scripts after the RGSS classes exist and before the game's scripts. A game that replaces `Graphics.update` after that point with its own version that does not call the previous one would bypass the pack; not seen.
- Ren'Py: `config.periodic_callbacks`, called from the interaction loop. Variables are set through `renpy.store`, which Ren'Py tracks for saving; `renpy.restart_interaction()` follows a successful change so screens redraw.

## Limits

See `docs/KNOWN_LIMITATIONS.md` ("Script cheats" rows). In short: nothing was run on a real game; "once" and "freeze" are per poll, not per frame; a Ren'Py change made outside a statement is not part of rollback history; the status file is written by the game and trusted only for display.
