# Script cheats: conformance

What was run and what it showed, for the cheat kinds in `docs/architecture/SCRIPT_CHEATS.md`. "Harness" means `tools/cheats/script_pack_check.rb` (RPG Maker) or `tools/cheats/script_pack_check.py` (Ren'Py), which load the real pack source against stand-ins for the game's data. "Phone" means the moto g34 with the synthetic game. Nothing here was run on a real game.

## RPG Maker (mkxp-z): `rgss_pack.rb`

Harness: 18 cases each for RGSS1 and RGSS3 mode, all pass (`ruby tools/cheats/script_pack_check.rb`, Ruby from WSL Ubuntu).

| Kind | Mode | Case | Harness | Phone |
| --- | --- | --- | --- | --- |
| switch | once | waits (`wait`) while `$game_switches` is nil, applies when it exists | pass | not run |
| switch | once | sets the switch; not applied again until the cheat is switched off and on | pass | set at launch |
| switch | freeze | sets it again after the game cleared it | pass | not run |
| variable | once | sets the value | pass | |
| variable | freeze | value held | | held at 250 (not tested against a change) |
| gold | once | adds the amount | pass | 10 to 510 |
| gold | freeze | tops up to the amount; again after spending | pass | not run |
| item | once | adds the count (RGSS1 by id, RGSS3 through `$data_items`) | pass | 5 added |
| item | freeze | keeps at least the count | pass | not run |
| item | once | unknown id reports `error`, no crash (RGSS3) | pass | not run |
| heal | once | restores HP and SP (RGSS1 `actors`, RGSS3 `members`) | pass | not run (the test party is empty) |
| ruby | once | runs the code | pass | ran |
| ruby | once | an exception is reported with its class and message; syntax errors too | pass | not run |
| any | | unknown kind reports `error` | pass | not run |
| status | | `status.txt` carries the revision and `ok`, `wait`, `error` per cheat | pass | not read (adb cannot read the app's folder) |
| disabled cheat | | not published, not applied | by `ScriptCheatsTest` | stayed off |

On the phone the list was seeded in the game's `cheats/script-cheats.json`; the logged game state changed from `sw7=false var3=0 gold=10 item2=0 ran=nil` to `sw7=true var3=250 gold=510 item2=5 ran=true` about half a second after the game's first frame.

## Ren'Py: `renpy_pack.rpy`

Harness: 18 cases, all pass (`python -I tools/cheats/script_pack_check.py`; the pack's `init python` block is run against stand-ins for `renpy` and `config`).

| Kind | Mode | Case | Harness | Phone |
| --- | --- | --- | --- | --- |
| set | once | sets a store variable; the interaction is restarted; status `ok` | pass | gold 10 to 999 (shown in the next line) |
| set | once | not applied again; switching off and on applies again | pass | not run |
| set | freeze | applies again after the game changed the value | pass | not run |
| set | once | dotted name sets a field (`player.money`) | pass | not run |
| set | once | a missing object reports `wait`, is not marked done, and applies once it exists | pass | not run |
| set | once | string and list literals; an expression that is not a literal is an `error` and runs nothing; a bad name is an `error` | pass | not run |
| python | once | runs the code in the store | pass | `note = 'ran'` ran |
| python | once | exception and syntax error reported, game goes on | pass | not run |
| any | | unknown kind is an `error`; a file that is not a command file is ignored | pass | not run |
| disabled cheat | | not published | `ScriptCheatsTest` | stayed off |

On the phone the first line of the synthetic game (shown before the first poll) read "Gold 10, note none"; after pressing A the next line read "gold 999, note ran". The pack loaded as a script in the generated pack folder, outside the game.

## Cheat screen on the phone (RPG Maker synthetic game)

- Library long-press shows Cheats… above Delete… for a script game; it opened the list with the six seeded cheats and "Applied by the game" for the five enabled ones (the game's answer from the earlier run, matching the current revision).
- Pause menu, Cheats: the screen opened over the running game. The game was paused while it was open (see `SCRIPT_CHEATS.md`).
- Gold off, back to the game, wait, pause menu, Cheats, Gold on, back: the logged gold went from 510 to 1010 within about a second of returning.
- Toggling off and on in one visit did nothing visible, as designed (the game never saw the off state).
- Not run on the phone: the Add dialog (text entry), delete, the Ren'Py game's screen, an error or wait status. The controller behind them is covered by `ScriptCheatsControllerTest` (6 tests).

## Not covered

- Real Ren'Py games: rollback after a cheat changed a variable between statements, `config.developer` interplay, games that replace `config.periodic_callbacks`, screens bound to variables the cheat sets.
- Real RPG Maker XP, VX and VX Ace games, and Pokémon Essentials (its money, bag and party are not `$game_party`; use the `ruby` kind).
- `Game_Party` variants in scripts that replace the default classes.
- Several cheats that touch the same value, ordering of cheats inside one poll (list order is kept).
- Timing under load: the poll is counted in frames, so a game running slowly polls slowly.
