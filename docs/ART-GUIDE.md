# Art guide

## Direction

A sunny harbour toy box gone slightly wrong. Painted scenery, chunky readable props, rude little captains. Funny first, pretty second.

- Play reads first: blocks, shots, gate and captains must stand out from the background at arm's length.
- Warm low sun from the upper left, cool light from the sea.
- One idea per prop. If a detail vanishes at 100 px, leave it out.
- Avoid: portrait rendering, baby animals, huge glossy eyes, flat clip-art, gradients for their own sake, decoration behind blocks.
- Worms Blast is a reference for energy and humour only. Copy nothing from it.

## Captains

Three directions are waiting for Sara's choice. Open `docs/concepts/index.html` in a browser, or see `docs/concepts/exports/`: one reaction sheet (PNG) and one outline drawing (SVG) per captain, and one mock scene per direction. All are concept sketches, not screenshots or final art. After editing `rig.js`, run `node docs/concepts/export.js <chromium-path>`.

- Harbour junk (recommended): a soft creature living in a lost object. Pip kettle, Boo lantern, Mochi dumpling steamer, Dizzy compass, Puck ice bucket, Luna fishbowl, Inky ink bottle, Puddle boot, Tenta umbrella, Pebble rock
- Tide-pool softies: boneless sea creatures
- Disreputable seabirds

Rules for any direction:

- Recognisable as a solid black shape at 80 px tall. No two outlines alike.
- Two or three flat colours, one shadow, one highlight, dark outline about 2.3 DU.
- Uneven eyes with heavy lids and small pupils. Expression comes from lids, brows and mouth.
- Face sits above and behind the barrel; it must stay visible from 12 to 88 degrees of aim.
- Real hands, claws, fins or tentacles hold the weapon.
- Body within 38 DU of the boat centre and 88 DU above the water. Thin loose parts may pop above that.
- Every captain needs one physical gag (lid blows off, cork pops, umbrella inverts).

### Part-based rig to commission

Per captain, in `characters/rig_0N/`. PNG-32, straight alpha, sRGB, 3 px per DU, drawn facing right, same origin for all parts: canvas 384 x 384, boat centre at the waterline = pixel (192, 324).

| File | Content |
|---|---|
| `back.png` | Parts behind the body: handle, tail, far fin |
| `body.png` | Creature with blank eye sockets and no mouth |
| `shell.png` | The object in front of the body (junk direction) |
| `pop.png` | Lid, cork or hat that flies off |
| `eyes.png` | Eye whites only |
| `pupil_l.png`, `pupil_r.png` | One pupil each |
| `lid_l.png`, `lid_r.png` | Upper lids in skin colour, fully closed |
| `brow_l.png`, `brow_r.png` | Optional |
| `mouth_sheet.png` | 8 frames of 96 x 96: smirk, tongue out, gritted, yell, ow, wobble, grin, flat |
| `arm.png`, `hand_grip.png`, `hand_open.png` | 128 x 128, shoulder or wrist at the centre |

Also `captain_0N_portrait.png`, 128 x 128. Ten captains come to about 14 files each. Pack each rig into one atlas before shipping: ten loose rigs would not fit in memory. Commission one captain first, prove it in the game, then order the other nine.

States to support, all from existing game state: idle, blink, aim, wind-up, fire, hurt, water rising, item used, victory, defeat, sinking. Timing never changes.

## Items and weapons

The backing shape says who is affected, as well as the colour: amber diamond = you aim it, green disc = helps you, plum spiked badge = hits the rival (`HarborArt.token`). Icons must read at 20 px.

| Item | Must show |
|---|---|
| Bomb | Round, black, lit fuse |
| Tide | Wave with an up arrow |
| Heal | Red cross or plaster |
| Pump | Pump with a down arrow, so it is never confused with Tide |
| Shield | Shield or bubble |
| Laser | Emitter with a straight beam |
| Shotgun | Short double barrel, spread of pellets |
| Piranha | Jaws first |
| Mine | Spiked ball, warning lamp |
| Reverse | Two opposing arrows |
| Freeze | Ice block or snowflake |
| Dynamite | Red bundle, clearly not the bomb |
| Meteor | Flaming rock falling |

## Export rules for the current pack

- Files live in `app/src/main/assets/art/<folder>/`. 2 px per DU. PNG-32, straight alpha, sRGB, no text.
- Exact sizes, frame counts and the missing-file list are in `tools/validate-art.py`, which is the single source of truth.
- Sheets run left to right with equal frames and no gaps. Keep 2 px of clear margin except on tiles.
- Weapons point right, pivot at pixel (48, 40).

```bash
python3 -m pip install Pillow
python3 tools/validate-art.py             # shipped files: must pass
python3 tools/validate-art.py --missing   # what still has to be drawn, most visible first
```

A new file also needs code to draw it: only paths already used in `HarborArt.kt` appear in the game. Then check it on a device or emulator at 1280 x 720 and one tall phone size.

## Art still needed, by visible impact

1. Captains in the chosen direction (one prototype rig first)
2. 13 item icons
3. Shells, bomb and dynamite in flight
4. Six block-break sheets
5. Painted falling objects: piano, drum kit, tyre, anvil, safe, duck, guitar
6. Title sign for the home screen; mystery crate
7. Splash and wake; bomb and dynamite explosion sheets
8. The remaining effects, ammo cores and flags

Ammo cores must be 18 px wide art centred 6.5 right and 1.5 below the launcher pivot; the older spec's position is wrong.
