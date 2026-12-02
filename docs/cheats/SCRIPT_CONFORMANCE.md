# Script cheats: conformance

What was run and what it showed, for the cheat kinds in `docs/architecture/SCRIPT_CHEATS.md`. "Harness" means `tools/cheats/script_pack_check.rb`, which loads the real pack source against stand-ins for the game's data. "Phone" means the moto g34 with the synthetic game. Nothing here was run on a real game.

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

## Not covered

- Real RPG Maker XP, VX and VX Ace games, and Pokémon Essentials (its money, bag and party are not `$game_party`; use the `ruby` kind).
- `Game_Party` variants in scripts that replace the default classes.
- Several cheats that touch the same value, ordering of cheats inside one poll (list order is kept).
- Timing under load: the poll is counted in frames, so a game running slowly polls slowly.
