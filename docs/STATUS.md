# Status

Updated 28 December 2026. Update this file in every branch that changes the state of the project.

## Where things are

| | Commit | State |
|---|---|---|
| Gameplay baseline, Build 121 | `a763ca2` | Accepted |
| Last play-tested visuals, Build 134 | `cc6865f`, `review/visual-quality-133` | Better, but captains not liked |
| Current work | `feat/arcade-foundation` | Same gameplay. Awaiting signed CI build and play-test |

Next decision, Sara's: which captain direction to commission. See [ART-GUIDE.md](ART-GUIDE.md) and `docs/concepts/`.

## How good is the game today

Strong: controls, aiming, rules, the painted harbour and the blocks. Weakest first:

1. Captains read as portraits and act with four flat pictures.
2. Sound is generated, evenly loud and repetitive.
3. Item icons, falling objects, crates and the title sign are flat vector art on a painted scene.
4. Winning and losing are quiet moments: a small panel and a short jingle.
5. Music, Sound Studio and practice screens still look like a settings app.

## Done on `feat/arcade-foundation`

- Sound calls left the UI thread. They caused the worst stutters: 153 ms of a 155 ms frame on the local emulator. Afterwards a single call took 269 ms in the background while the slowest frame of that run was 36 ms.
- Icons, falling objects and block shards are prepared in the background instead of on first use.
- `WrigglePerf` names the slow phase of the worst frame.
- Explosions differ: block-coloured match bursts, splinters on boat hits, separate bomb, dynamite and meteor blasts at their real radius. Fuller splashes.
- Item backing shapes show who is affected.
- One banner per side instead of two identical ones over the blast; none for aimed weapons. Smaller water gauge.
- Captains breathe, wind up, recoil, dissolve between poses and panic when flooded.
- Captain select has a performing preview and a motto card. Settings dialog restyled. Larger status text. Gate lamps.

## Backlog

| # | Task | Blocked by |
|---|---|---|
| 1 | Commission one captain rig; add a rig renderer beside the sheet renderer, with the sheet as fallback | Sara's choice |
| 2 | Physical-phone test: stutter, heat, small text, two-finger play, two-phone LAN | A phone |
| 3 | 13 painted item icons, then shells and block-break sheets | Artist |
| 4 | Audio mix pass, then recorded variants | Sara's approval |
| 5 | Win and lose screens: large acting captain, longer sting | 1 and 4 |
| 6 | Paint falling objects, crate and title sign | Artist |
| 7 | Restyle Music, Sound Studio, multiplayer and practice dialogs with the harbour panels | Nothing |
| 8 | Reuse `Path` and gradient objects in water, HUD and portraits | Nothing; small gain |
| 9 | Share vector fallbacks and delete those the painted pack replaces | Rig shipped |

## Known issues

- CPU match: the opponent's planning can take a long frame (79 ms worst on a throttled emulator). Frozen code; see proposal 1.
- At near-vertical aim the barrel covers part of wide captains' faces.
- `GameSoundPool` drops a sound when all its streams are busy with more important ones. Before, a quieter substitute sometimes played.
- The vector fallback (no art pack) is not covered by tests.
- `applicationId` still ends in `v2preview`.

## Gameplay proposals, not implemented

1. Spread the CPU's planning over several simulation steps. Removes the CPU-match hitch. Could change the bot's choices slightly, so it needs the simulated-match comparison and a play-test.
2. Hold the result panel for about 1.5 s so the loser's sinking and the winner's celebration are seen. Changes timing only after the match is decided.

## Decisions

| Decision | Why |
|---|---|
| No game engine | The simulation, tests and controls are accepted; a rewrite risks all three |
| Gameplay frozen at Build 121 | Later redesign Build 118 was rejected in play-testing |
| Painted PNGs with vector fallback | An incomplete art pack must never break the game |
| Right-hand captain mirrored | Approved by Sara; captains face each other |
| Captain width capped at 38 DU | A 23% enlargement showed hits that missed |
| Sound on its own thread, not all of `DuelAudio` | Smallest change that removes the stall; the rest shares state with dialogs |
| Code-drawn captains stay out of the app | Final art must be professional illustration |
