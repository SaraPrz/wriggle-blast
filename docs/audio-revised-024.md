# Arcade Revised v0.24

Recommended preset index 5. One-time `revised024` migration selects it and disables reactions; all volume and stable music preferences remain. Later preset selections are respected. Older indices 0–4 remain available.

The separate user-supplied revised ZIP is pinned to SHA-256 `670f4063c974675ee74cade4c3161cd993f4ad104d6a1cc7ab163bf8bd1cbbfb`. Original ZIP bytes remain pinned and unchanged. Manifest/README are copied verbatim to assets/revised_audio; exact source references, processing and licensing remain there. Review preview is excluded. Importer checks every byte hash, APK verification decodes and hashes every selected runtime file. No listening audition or Android playback validation is claimed.

## Routing

One-shot priority 3, non-repeating variants, no pitch randomization for revised samples. SFX event gain is supplied by the existing authoritative event renderer (typically 0.6); pan identifies the arena. Gate events are shared. Navigation is local. Arena events are rendered on both peers from host state. Successful suppression does not trigger fallback; absent/not-ready/failed samples do. Block effects share a 230ms category cooldown; rewards share 240ms. No fragment sound events are added.

Primary revised samples below fall back to the existing Original pack event when that event belongs to the curated mapping, then the existing Harbor/Cartoon effect kind. Events without a revised sample retain those routes. Cannon, Bomb and water ambience retain their existing original pack sources; music identifiers and playback lifecycle are unchanged. This is a conservative signal-informed selection, not an auditioned artistic judgment.

| Event | Primary raw resource(s) | Gain | Cooldown |
|---|---|---|---|
| button_tap | patch024_button_tap_01, patch024_button_tap_02 | 0.8 × event gain × SFX volume | 65 ms |
| button_back | patch024_button_back_01 | 0.8 × event gain × SFX volume | 65 ms |
| item_pickup | patch024_item_pickup_01, patch024_item_pickup_02 | 0.8 × event gain × SFX volume | 240 ms |
| item_select | patch024_item_select_01 | 0.8 × event gain × SFX volume | 65 ms |
| block_hit | patch024_block_hit_01, patch024_block_hit_02 | 0.8 × event gain × SFX volume | 230 ms |
| block_recolor | patch024_block_recolor_01 | 0.8 × event gain × SFX volume | 230 ms |
| block_match_small | patch024_block_match_small_01, patch024_block_match_small_02 | 0.8 × event gain × SFX volume | 230 ms |
| block_match_medium | patch024_block_match_medium_01 | 0.8 × event gain × SFX volume | 230 ms |
| block_match_large | patch024_block_match_large_01 | 0.8 × event gain × SFX volume | 230 ms |
| gate_open | patch024_gate_open_01 | 0.8 × event gain × SFX volume | 65 ms |
| gate_close | patch024_gate_close_01 | 0.8 × event gain × SFX volume | 65 ms |
| gate_relocate | patch024_gate_relocate_01 | 0.8 × event gain × SFX volume | 65 ms |
| shield_absorb | patch024_shield_absorb_01 | 0.8 × event gain × SFX volume | 65 ms |
| shield_break | patch024_shield_break_01 | 0.8 × event gain × SFX volume | 65 ms |
| anvil_impact | patch024_anvil_impact_01 | 0.8 × event gain × SFX volume | 180 ms |
| safe_impact | patch024_safe_impact_01 | 0.8 × event gain × SFX volume | 180 ms |
| sink_creak | patch024_sink_creak_01 | 0.8 × event gain × SFX volume | 65 ms |
| sink_splash | patch024_sink_splash_01 | 0.8 × event gain × SFX volume | 180 ms |
| sink_bubbles | patch024_sink_bubbles_01 | 0.8 × event gain × SFX volume | 65 ms |
| reward_pickup | patch024_reward_pickup_01 | 0.8 × event gain × SFX volume | 240 ms |
| reward_complete | patch024_reward_complete_01 | 0.8 × event gain × SFX volume | 240 ms |

Sinking uses the same `revisedSinkLayer` routing for preview and live: creak at 0.25s (event gain .32), splash at SUBMERGE (gain .60), bubbles at 2.10s (.22), with no voices. Gate preview calls the same event routing as live gate transitions at gain .50. Review mix is never played.
