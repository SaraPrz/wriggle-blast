# Status

Updated 29 December 2026. Update this file in every branch that changes the state of the project.

## Where things are

| | Commit | State |
|---|---|---|
| Gameplay baseline, Build 121 | `a763ca2` | Accepted |
| Last play-tested visuals, Build 134 | `cc6865f`, `review/visual-quality-133` | Better, but captains not liked |
| Current work, Build 136 | `96df2d3`, `feat/arcade-foundation` | Same gameplay. CI passed; awaiting Sara's phone play-test |

Later commits change documents, concepts and test scripts only, not the app. Build 136 is [this run](https://github.com/SaraPrz/wriggle-blast/actions/runs/52382294556), publishing off. Its [test APK](https://github.com/SaraPrz/wriggle-blast/actions/runs/52382294556/artifacts/18090891637) (zip, GitHub login needed) expires on 4 January 2027; SHA-256 `71ea21dbac92730c4f31ea459394bc993ebd5e9b9b758054dde2539c8ae8183e`. Build 135 was the same commit and ran out of time; ignore it.

Do not start more runs unless Sara asks for a build. Sara approved separating the test APK from screenshots; the test scripts support it, and the workflow file change waits for a GitHub login allowed to push it. See [the CI split](proposals/ci-split/README.md).

Frame work on CI emulators (relative only, runs vary):

| Build | Worst frame, two parts | Average | Over 16 ms |
|---|---|---|---|
| 132 | 382 / 267 ms | 3.2 / 2.9 ms | 3.1 / 2.6% |
| 134 | 256 / 140 ms | 2.5 / 2.7 ms | 2.6 / 2.7% |
| 136 | 134 / 152 ms | 2.2 / 2.4 ms | 1.9 / 2.2% |

Next decision, Sara's: approve or change the four Harbour Junk examples in [concepts/harbour-junk](concepts/harbour-junk/README.md). The other six captains wait for that.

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

## Next

Prioritised tasks, acceptance tests and gameplay proposals: [BACKLOG.md](BACKLOG.md).

## Known issues

- CPU match: the opponent's planning can take a long frame (79 ms worst on a throttled emulator). Frozen code; see the gameplay proposals in BACKLOG.md.
- At near-vertical aim the barrel covers part of wide captains' faces.
- `GameSoundPool` drops a sound when all its streams are busy with more important ones. Before, a quieter substitute sometimes played.
- The vector fallback (no art pack) is not covered by tests.
- `applicationId` still ends in `v2preview`.

## Decisions

| Decision | Why |
|---|---|
| No game engine | The simulation, tests and controls are accepted; a rewrite risks all three |
| Gameplay frozen at Build 121 | Later redesign Build 118 was rejected in play-testing |
| Painted PNGs with vector fallback | An incomplete art pack must never break the game |
| Right-hand captain mirrored | Approved by Sara; captains face each other |
| Captain width capped at 38 DU | A 23% enlargement showed hits that missed |
| Sound on its own thread, not all of `DuelAudio` | Smallest change that removes the stall; the rest shares state with dialogs |
| Harbour Junk direction, four examples first | Chosen by Sara on 29 December 2026; full roster needs approval |
| A failed screenshot run does not block a test APK, but blocks a release | Approved by Sara; all other gates stay mandatory |
| Code-drawn captains stay out of the app | Final art must be professional illustration |
