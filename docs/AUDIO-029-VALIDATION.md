# v0.29 audio validation and provenance

## Root-cause review
v0.28 fall-start dispatch was guarded by positive damage; the harmless duck/tire were excluded and the water/contact branch used generic effects with a 220 ms environmental burst gate. Earlier source revisions used a duck sound at contact, but the exact historical preset/variant physically heard is unknown. v0.29 dispatches host-authored fall stage events with stable hazard ID, unique event ID, side, stage and outcome; the same path runs during Practice and normal gameplay. Deduplication is by event ID, not hazard type or shared environmental throttle. Item lifecycle routing is explicit; Mine EXPLODED maps once to explosion regardless of outcome, with no second explosion for HIT/PROTECTED/SHIELDED. Critical cues have priority 12, other important cues 8, generic protection 5; separate four-stream falling-object and eight-stream important-item pools reduce contention. Gate retains dedicated pool. The report distinguishes selected resource, focus/pause, readiness, requested volume, effective gain, pan, priority, retry, stream result and fallback. No device recording was available.

## Falling-object exact mapping
All names below have prefix wb29_ in Android raw resources. Water entry on a non-contacted object uses its _water clip; post-contact settlement uses hazard_settle (heavy) or hazard_settle_light (harmless); tire/guitar water bounce uses its _water clip. Rebound block uses block_rebound then block_rebound_water.

| Type | Descent | Impact | Water/bounce | Source |
|---|---|---|---|---|
| Anvil | anvil_fall | anvil_impact | anvil_water | exact original_pack_anvil_fall_01 / anvil_impact_01; impact + heavy splash |
| Safe | safe_fall | safe_impact | safe_water | exact original_pack_safe_fall / safe_impact; impact + heavy splash |
| Tire | tire_fall | tire_impact | tire_water | exact original_pack_tire_bounce_01; bounce + small splash |
| Rubber duck | duck_fall | duck_impact | duck_water | exact original_pack_rubber_duck_squeak_01.ogg; Quack + small splash |
| Piano | piano_fall | piano_impact | piano_water | original damped harmonic piano gesture, dissonant chord + wood hit, splash |
| Guitar | guitar_fall | guitar_impact | guitar_water | original plucked-string gesture, strum + wood hit, splash |
| Drum kit | drums_fall | drums_impact | drums_water | original drum roll, drum/cymbal crash, splash |

Duck original asset SHA-256 fd163381e3966c6ef9bb3c10cab6ae66ac42098bf68f00f6f52548306d8f2df0; Build 81 decoded duration 0.367 s, RMS 0.11743. Exact archive blob hashes remain 9293c1ba898ab36b9e244551040382fdb31a214d and e19b8a2803f2b9bdc6f2d10c0f7c7a4bd653abd8. These are Git blob IDs, not SHA-256 hashes. Source families, recording URLs and licensing are in tools/package-audio.py and docs/audio-credits.md; original synthesis and layer timing are in tools/audio-029.py. No new background music or copied proprietary sounds.

## Replacement mappings
A/B use distinct source recipes; exact IDs are wb29_<event> and wb29_<event>_b. The previous A/B rejections are not approvals. Defaults are the new A mix; unchanged events retain valid saved preferences. Rejection is persisted but falls back to default so gameplay is not silently muted. Other unchanged cues include existing Cannon, Tide, Pump, destruction and music.

| Event | A material | B material |
|---|---|---|
| Gate open (0.4s) | latch/wood movement/metal stop (fx_10,19,14) | metal click/belt handle/wood stop (fx_14,16,7) |
| Gate close (0.4s) | wood movement/impact/latch (fx_19,1,10) | belt handle/wood stops (fx_16,7,0) |
| Gate relocate (1.0s) | repeated wood movement and metal stop (fx_19,7,14) | repeated handle and metal ratchet plus wood stop (fx_16,14,0) |
| Mine explosion | ship impact + soft impact + water | original bomb explosion + heavy splash |
| Laser fire | original descending energy transient + metal click | original lightning_launch |
| Laser cut | lightning_chain + glass | lightning_impact |
| Freeze activation | repeated glass + metal click | rising transient + glass |
| Freeze thaw | wood/light crack + water | glass + small splash |
| Mystery reveal | latch + original two-note piano | wood + original plucked notes |
| Piranha activate | small splash + water | water + short low rising gesture |
| Piranha contact | wood/soft impact + splash | soft/light material + water |

CI Build 81 verified compiled Android and signed packaged audio before final geometry and alternate gate refinements. Build 82 passed 125 core tests and was superseded by final separate-gate-alternative candidate Build 83. See the final release validation entry in PROJECT-HANDOVER.md for exact candidate and release results. Decoded samples and positive SoundPool stream IDs are not acoustic or concurrent device playback evidence.
