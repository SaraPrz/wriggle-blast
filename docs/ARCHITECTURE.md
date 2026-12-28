# Architecture

One activity, custom Views, no engine or third-party libraries. Sources: `app/src/main/java/com/wriggleblast/game/`.

| File | Job |
|---|---|
| `Engine.kt` | Rules, state, events, items, wire snapshots. Frozen |
| `FlightPhysics.kt`, `ArcadeMotion.kt` | Trajectories; gate, ceiling, falling objects, `CaptainMotion`. Frozen |
| `TacticalBot.kt` | CPU opponent. Frozen |
| `TouchRoles.kt`, `DragShot.kt` | Touch zones and drag aiming. Frozen |
| `Lan.kt`, `LanMotion.kt`, `HarborDiscovery.kt` | Host-authoritative LAN play. Frozen |
| `MainActivity.kt` | Activity, `HarborMenu` (home, captain select), `GameView` (loop, input, arena, HUD, panels) |
| `HarborArt.kt` | All drawing |
| `HarborAssets.kt` | Loads and caches `assets/art/` PNGs |
| `GameGuide.kt`, `SoundStudio.kt` | Guide and board gallery; sound review tool |
| `DuelAudio.kt`, `OriginalAudioPack.kt` | Which sound plays when |
| `GameSoundPool.kt` | Runs sound calls on a background thread |
| `StudioRules.kt` | Sound keys and choices. Frozen because tests cover it |
| `FrameMonitor.kt` | Frame timing log |

## Frame order

`GameView.advanceFrame` runs on the UI thread every vsync: `tick` (fixed-step simulation, including the bot), `updateVisuals` (cosmetic timers), `impactSound` (events to sounds), then `onDraw` calls `drawArena`. Modal screens redraw every 80 ms.

`drawArena` layers, back to front: arena, water, blocks, gate, boats and captains, shots, falling things, effects, HUD, trajectory, controls, panels. All drawing is in DU; one scale and offset letterboxes it to the screen.

## Threads

- UI thread: simulation, input, drawing. Never decode, rasterise, read files or call `SoundPool` here.
- `harbor-art-preload`: decodes the art pack after the first frame, then `HarborArt.warmUp` prepares icons and block shards.
- `wriggle-audio`: every `SoundPool` play, stop and pause, in order. `GameSoundPool.play` returns a ticket, not a stream ID.
- LAN threads: sockets only.

## Art loading

`HarborAssets.getSized(path, w, h)` returns a shared bitmap, or null if the file is missing or the wrong size. Each caller then uses its older vector drawing, so an incomplete pack never crashes. The cache is process-wide, 28 MB; the full pack takes about 22 MB. Adding art beyond that means raising `CACHE_BYTES` or it will reload mid-match.

## Captain animation today

`CaptainMotion` supplies pose, recoil, tilt, lean and reaction. Poses: 0 idle, 1 move, 2 aim, 3 fire, 4 hurt, 5 heal, 6 cheer, 7 sinking, 8 lost, 9 shocked. `HarborArt.character` turns pose into a face, `captainFrame` maps that to one of four sheet frames, and `captainLayer` draws it with breathing, squash, a 90 ms dissolve between frames, a wind-up (`brace`) and a flood panic. The right-hand captain is mirrored. The launcher is drawn separately at its exact pivot and never moves with the body.

Four flat frames limit this: eyes, mouth and arms cannot move on their own. The planned replacement is a part-based rig, specified in [ART-GUIDE.md](ART-GUIDE.md) and demonstrated in `docs/concepts/harbour-junk/captains.js`. It is not in the app yet.

## Effects

`HarborArt.effect` switches on `Burst.kind`. Main kinds: 0 hit (wood splinters on a boat, block-coloured otherwise), 1 recolour, 2 bomb, 3/4/10/26 water, 7 block break, 8 gate bounce, 14/21/22 shield, 27 dynamite, 28 meteor. `blastTint` recolours one painted explosion sheet per block colour.

## Performance log

`adb logcat -s WrigglePerf` prints every 5 s: frames, mean and worst time, and how the worst frame split into `worstTickMs`, `worstAudioMs` and `worstDrawMs`. Read that split before optimising anything.
