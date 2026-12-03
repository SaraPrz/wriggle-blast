# v0.28 audio validation — internal Build 77

Build 77 (commit 3e1ea0d, run 47168649214) passed source packaging, Android assembly, permanent signing identity and signed APK decoding. These are digital resource checks, not speaker capture or subjective acceptance. Exact recipes are in `tools/package-audio.py` (`POLISH_028`); all layer tuples are source recording / delay ms / relative gain / resampling rate. Candidate B is prior `wb27_` event except Mine explosion uses `wb28_mine_explosion`, and mystery reveal uses `fx_3`. No source archive modified. See `audio-credits.md` for licenses. Estimated RMS below uses 70% SFX, .95 gate, .62/.72/.82 match, .84 item; no pan or duck. Build 77 verifier originally printed .84 for every new cue; corrected estimate here and in the final verifier without changing encoded audio.

| Resource suffix | Layers | Duration (s) | RMS | Peak | Nominal RMS |
|---|---|---:|---:|---:|---:|
| mine_splash | fx_2, 0, 1, 1; fx_24, 100, 0.4, 1 | 0.794 | 0.12941 | 0.75604 | 0.07609 |
| mine_fuse | fx_14, 0, 0.85, 1; fx_14, 650, 0.45, 1 | 0.844 | 0.02971 | 0.78940 | 0.01747 |
| mine_explosion | fx_4, 0, 1, 0.92; fx_22, 35, 0.5, 0.95; fx_2, 120, 0.65, 0.95 | 0.956 | 0.13075 | 0.77661 | 0.07688 |
| gate_open_a | fx_10, 0, 0.85, 1; fx_7, 105, 0.5, 1 | 0.320 | 0.07078 | 0.78210 | 0.04707 |
| gate_close_a | fx_1, 0, 0.75, 1; fx_14, 85, 0.6, 1 | 0.327 | 0.07472 | 0.84811 | 0.04969 |
| gate_relocate_a | fx_7, 0, 0.55, 1; fx_19, 85, 0.6, 1; fx_14, 260, 0.7, 1 | 0.454 | 0.10658 | 0.84622 | 0.07088 |
| mine_explosion_a | fx_27, 0, 0.9, 1; fx_2, 105, 0.42, 1 | 1.097 | 0.12965 | 0.47037 | 0.07623 |
| piranha_activate_a | fx_24, 0, 0.65, 1; fx_2, 90, 0.8, 1 | 0.884 | 0.12878 | 0.77393 | 0.07572 |
| fish_contact_a | fx_22, 0, 0.9, 1; fx_24, 55, 0.5, 1 | 0.475 | 0.13096 | 0.67331 | 0.07700 |
| freeze_activate_a | fx_11, 0, 0.85, 1.1; fx_17, 90, 0.45, 1.03 | 0.431 | 0.06948 | 0.83200 | 0.04085 |
| freeze_expire_a | fx_11, 0, 0.7, 0.95; fx_24, 140, 0.4, 1 | 0.500 | 0.09413 | 0.82510 | 0.05535 |
| turbo_activate_a | fx_2, 0, 0.62, 1; fx_21, 110, 0.45, 1; fx_15, 160, 0.6, 1.04 | 1.250 | 0.12821 | 0.74838 | 0.07539 |
| turbo_expire_a | fx_15, 0, 0.6, 0.92; fx_24, 145, 0.5, 1 | 1.250 | 0.12867 | 0.75937 | 0.07566 |
| shield_activate_a | fx_10, 0, 0.6, 1; fx_11, 45, 0.8, 1 | 0.520 | 0.06056 | 0.82904 | 0.03561 |
| shield_absorb_a | fx_22, 0, 0.8, 1; fx_11, 60, 0.55, 1 | 0.535 | 0.13079 | 0.74704 | 0.07690 |
| shield_break_a | fx_11, 0, 0.95, 1; fx_19, 70, 0.55, 1 | 0.475 | 0.08318 | 0.84851 | 0.04891 |
| laser_fire_a | fx_14, 0, 0.65, 1; fx_11, 45, 0.6, 1.1 | 0.476 | 0.06530 | 0.84927 | 0.03840 |
| laser_cut_a | fx_11, 0, 0.85, 1; fx_17, 80, 0.5, 1 | 0.475 | 0.07063 | 0.84851 | 0.04153 |
| shotgun_fire_a | fx_18, 0, 0.9, 1; fx_0, 22, 0.65, 1 | 0.669 | 0.12808 | 0.51889 | 0.07531 |
| shotgun_hit_a | fx_1, 0, 0.7, 1; fx_22, 35, 0.7, 1 | 0.510 | 0.13004 | 0.74567 | 0.07646 |
| block_match_small_a | fx_11, 0, 0.7, 1.08; fx_7, 26, 0.5, 1 | 0.439 | 0.07882 | 0.83777 | 0.03421 |
| block_match_medium_a | fx_11, 0, 0.7, 1.05; fx_7, 45, 0.55, 1; fx_11, 100, 0.45, 0.95 | 0.625 | 0.07775 | 0.83084 | 0.03919 |
| block_match_large_a | fx_11, 0, 0.65, 1.05; fx_7, 50, 0.6, 1; fx_11, 100, 0.6, 0.95; fx_1, 180, 0.38, 1 | 0.600 | 0.09391 | 0.81174 | 0.05390 |
| reverse_activate_a | fx_20, 0, 0.8, 1; fx_14, 85, 0.45, 1 | 0.544 | 0.13072 | 0.32495 | 0.07686 |
| reverse_expire_a | fx_20, 0, 0.55, 0.92; fx_10, 80, 0.5, 1 | 0.592 | 0.13088 | 0.57578 | 0.07696 |
| heal_activate_a | fx_26, 0, 0.8, 1; fx_16, 90, 0.35, 1 | 0.718 | 0.13086 | 0.50662 | 0.07695 |
| mystery_reveal_a | alt_3, 0, 0.7, 1; fx_3, 90, 0.55, 1 | 0.710 | 0.07496 | 0.81223 | 0.04408 |

## Runtime route and diagnostic limitations

Authoritative item events are keyed by actor, target, ID and lifecycle stage. Mine: mine_activate, mine_splash, mine_fuse, mine_explosion, optional Shield/protected outcome and expiry. Mine HIT itself does not replay the explosion. Freeze/Reverse/Turbo activation and expiration are distinct; gate phase and dry passage transitions use dedicated gate pool. Five-stream critical item pool priority 8, three-stream gate pool priority 10; sample readiness retry once after 120ms, actual SoundPool stream result logged on Android, with fallback if unavailable. Pan-keyed item throttling, audio focus, ducking, lifecycle and cancellation retained. Candidate preferences are stable event-specific resource IDs and use production playback routes. No device logcat, actual speaker output or physical listening available in CI; inspect via Practice TRACE and Audio Settings Sound Lab on device.
