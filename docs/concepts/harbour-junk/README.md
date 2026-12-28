# Harbour Junk: four captains for approval

Sara chose this direction on 29 December 2026 as an exploration. These four are examples, not the final roster, and nothing here is in the game. The other six captains wait for approval of these.

They are code-drawn concept art. They settle design, acting and size. Final in-game art is still professional illustration, using these as the brief.

Open `index.html` in a browser, or look in `previews/`:

- `*-reactions.png`: eleven reactions and the outline
- `*-acting.gif`: the same acting in motion
- `match-*.mp4` and `match-*.png`: mock matches at 1280 x 720. Composites over game art, not screenshots
- `playing-size.png`: exact size at 1280 x 720 beside today's Pip and Boo

| | Pip (ID 0) | Boo (ID 1) | Puddle (ID 7) | Tenta (ID 8) |
|---|---|---|---|---|
| Object | Dented kettle | Storm lantern | Leaky wellington | Beach umbrella |
| Temper | Boils over, never apologises | Dramatic, afraid of the dark | Loud, wrong, sure of it | Has opinions about you |
| Hands | Claws | Mitts | Fins | Tentacles |
| Gag | Lid blows off, steam | Flame shows the mood | Sole shouts along, toe squirts | Umbrella snaps open, hides, inverts |
| Colours | Orange, copper | Lavender, tin red | Yellow, rubber green | Magenta, red and cream |

## What the final art must keep

- The creature is soft and squashes. The object is hard and only tips, dents or pops open.
- The creature ducks into its object before firing and shoots out of it when firing.
- One hand holds the rear grip, the other cradles the muzzle from below. Neither covers the ammo colour.
- Uneven eyes, heavy lids, small pupils. The face slides away from a steep barrel.
- Eyes snap, bodies bounce, loose parts overshoot and settle. Values are in `SPRING` in `captains.js`.

## Fit with the game

Pivot, muzzle and weapon size match the game. Bodies measure at most 38 units from the boat centre in normal poses, with two thin exceptions at near-vertical aim: Pip's handle (43) and Tenta's tentacle (40). Hit reactions fling parts further for a moment, up to 51. Check fairness by play-testing before approving final art.

Each reaction uses state the game already has. Nothing here needs new game state, timing or network data.

## Rebuild

`node export.js <headless-chromium>` with Node 22 or later and ffmpeg on `PATH`. Add `sheets`, `acting`, `pip-boo`, `puddle-tenta` or `size` to rebuild one part.
