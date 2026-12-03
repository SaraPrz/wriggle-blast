# Wriggle Blast v0.29 physical playtest

Use the single published v0.29 APK after the signing and publication gates pass. Previous Build 79: Hard reported, approximately 5–10 minutes, sound preset unspecified; Easy/Medium/Hard each rated 4 but no systematic difficulty comparison. Gate geometry, How to Play completeness and preference application were not physically verified. Both previous A/B candidates for gate open/close/relocate, Mine explosion and Piranha were rejected.

Record device, Android version, mode/difficulty, duration/completion, captain, active audio preset, music and SFX volumes. Rate 1–5 or N/T. A dash means not separately rated in the supplied Build 79 feedback, not zero.

## Gameplay

| Feature | v0.28 | v0.29 |
|---|---:|---|
| Overall enjoyment | 4 | |
| Similarity to Worms Blast | 4 | |
| Match rhythm | 4 | |
| Mystery crate excitement | 4 | |
| Easy balance | 4 | |
| Medium balance | 4 | |
| Hard balance | 4 | |
| Difficulty separation | — | |
| Medium hittability | 4 | |
| Natural projectile movement | 3 | |
| Controls | — | |
| Performance | — | |

## Items

| Feature | v0.28 | v0.29 |
|---|---:|---|
| Overall item enjoyment | 3 | |
| Item understanding | 3 | |
| Activation visibility | 3 | |
| Effect timer visibility | 3 | |
| Mine | 2 | |
| Mine animation | 2 | |
| Freeze | 3 | |
| Turbo | 3 | |
| Shield | 2 | |
| Piranha gameplay | 4 | |
| Piranha animation | 3 | |
| Laser effects | 4 | |
| Shotgun effects | 3 | |
| Item reveal | 3 | |
| Item Lab | 3 | |
| Opponent inventory | 4 | |

## Art

| Feature | v0.28 | v0.29 |
|---|---:|---|
| Mystery crate appearance | 2 | |
| Block colors and artwork | 2 | |
| Destruction / shattering / falling animations | 2 | |
| Character artwork | 2 | |
| Board variety | 3 | |

## Hazards

| Feature | v0.28 | v0.29 |
|---|---:|---|
| Falling-object entertainment | — | |
| Falling-object visual quality | — | |
| Falling-object descent sounds | — | |
| Falling-object impact sounds | — | |
| Rubber duck appearance | — | |
| Rubber duck Quack | — | |
| Piano appearance | — | |
| Piano descent sound | — | |
| Piano impact sound | — | |
| Guitar appearance | — | |
| Guitar descent sound | — | |
| Guitar impact sound | — | |
| Drum kit appearance | — | |
| Drum kit descent sound | — | |
| Drum kit impact sound | — | |
| Anvil sound | — | |
| Safe sound | — | |
| Tire sound | — | |
| Falling-object damage balance | — | |
| Falling-object avoidance | — | |
| Block rebound animation | — | |

## Audio

| Feature | v0.28 | v0.29 |
|---|---:|---|
| Overall SFX | 2 | |
| Falling-object sound (overall) | 1 | |
| Mystery crate pickup | 1 | |
| Gate opening | 2 | |
| Gate closing | 2 | |
| Gate relocation | 1 | |
| Mine sound | 1 | |
| Laser sound | 1 | |
| Freeze sound | 1 | |
| Piranha sound | 1 | |
| Shotgun sound | 1 | |
| Reverse sound | 1 | |
| Turbo sound | 1 | |
| Shield sound | 1 | |
| Projectile impact sound | 3 | |
| Block destruction sound | 3 | |
| Water and boat sound | 3 | |
| Sound Lab usability | 3 | |
| Music playback | — | |

## Functional checks (Yes / No / N/T)

- [ ] Mine blocks crossing from both directions but allows retreat
- [ ] Mine detonates once after contact, HP changes only on explosion
- [ ] Freeze and Reverse cannot permanently trap a boat
- [ ] Ordinary and Turbo retreat from Mine avoid blast
- [ ] Shield absorbs two hits with recognizable feedback
- [ ] Blocks rebound without disappearing or repeatedly damaging
- [ ] Shielded block still rebounds
- [ ] Rebounded blocks produce no extra water displacement
- [ ] Duck Quack is audible during actual gameplay
- [ ] Other falling objects have recognizable sounds
- [ ] Piano, Guitar and Drum Kit appear during gameplay
- [ ] Instruments have distinct sounds
- [ ] Falling-object collision and splash sounds are synchronized
- [ ] Harmless objects remain harmless
- [ ] Punishment objects fall above the correct original firing position
- [ ] Falling-object audio remains audible with music playing
- [ ] New objects do not cause unexpected excessive water rise
- [ ] Laser fire/cut and Freeze activation/thaw are audible during gameplay
- [ ] Mine explosion audible for hit, miss and shield
- [ ] Crate collection differs from selection/rejection
- [ ] Gate motion above both water surfaces remains correct
- [ ] Sound Lab chosen override plays during actual gameplay
- [ ] All 12 item guides readable
- [ ] LAN on two v0.29 devices works
- [ ] Multitouch aiming/movement and pause/resume work

## Procedure

Use Practice / Item Lab for Mine, Freeze, Laser, crate, gate, Piranha, ordinary rebound and each of the seven falling objects. Then repeat in normal gameplay with music enabled and concurrent destruction. For Mine test both sides, Turbo, retreat before the 1.75 s fuse expires and Shield. For falling blocks test protected contact and water entry. In Audio Settings → Sound Lab audition A/B/Neither; neither records a rejection but uses the default until another candidate is chosen. Compare saved choices against the live event. Copy the recent audio event history from Practice diagnostics or Sound Lab if a cue is missing; report selected asset, event stage, gain, readiness and fallback. Test a complete Hard match and compare Easy and Medium if time allows. For LAN both devices require protocol 26; use matching v0.29 installs.

Physical speaker audibility, actual Android rendering, frame pacing and landscape multitouch cannot be inferred from JVM or APK decode success.
