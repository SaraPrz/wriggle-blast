# Gameplay invariants

Baseline: Build 121, commit `a763ca2`, accepted by the owner after play-testing.

## Frozen files

`Engine.kt`, `FlightPhysics.kt`, `ArcadeMotion.kt`, `TacticalBot.kt`, `TouchRoles.kt`, `DragShot.kt`, `Lan.kt`, `LanMotion.kt`, `HarborDiscovery.kt`, `StudioRules.kt`, and the assertions in `tests/`. Must be byte-identical to `a763ca2`.

`MainActivity.kt` mixes drawing with input and match flow. Only drawing may change there. Leave `tick`, `onTouchEvent`, `updatePointer`, `handleModal`, `itemAt`, `runLabDemo` and every number they compare against alone.

## Numbers the art must respect

Units are DU on a fixed 1000 x 560 stage.

| Thing | Value |
|---|---|
| Boat hit area | within 28 of the boat centre sideways, within 23 of (water - 17) vertically |
| Launcher | pivot 24 above the waterline, muzzle 35 from the pivot |
| Captain body | at most 38 either side of the boat centre, so a visible hit is a real hit |
| Block | circle radius 19, columns 37 apart, rows 32 apart |
| Gate | x 500, half-width 8, y 43 to 474, opening half-height 58 |
| Bomb / dynamite radius | 78 / 96 |
| Water surface | y 112 to 455 |

## Also fixed

- Captain IDs 0 to 9 in order: Pip, Boo, Mochi, Dizzy, Puck, Luna, Inky, Puddle, Tenta, Pebble. Saved in preferences and sent over LAN.
- Item IDs 0 to 13; 11 is retired. Damage, odds, durations and cooldowns.
- LAN handshake `WRIGGLE/28`. Preference keys in the `harbor` store.
- App ID `com.wriggleblast.game.v2preview`, version code 45, version name `0.31.1-rollback`, signing certificate.
- Drawing code only reads game state. It never writes it, uses its random generators or waits.

## Proving it

1. The frozen-file diff in [AGENTS.md](../AGENTS.md) prints nothing.
2. `bash tests/run-core-tests.sh` passes.
3. Simulated matches match the baseline exactly:

```bash
WRIGGLE_CORE_JAR=/tmp/new.jar bash tests/run-core-tests.sh
java -cp /tmp/new.jar com.wriggleblast.game.Pacing031Kt > /tmp/new.txt
# repeat in a worktree of a763ca2 to get /tmp/base.txt, then
cmp /tmp/base.txt /tmp/new.txt && echo identical
```
