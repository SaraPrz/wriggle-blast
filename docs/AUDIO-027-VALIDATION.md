# v0.27 packaged audio validation

Build 68 (CI 47143570857) compiled and verified the signed candidate without publishing it. All 41 new cues and both pinned supplied archives passed package verification. These are decoded digital measurements, not subjective audition or speaker output. The mapping below is exact from POLISH_027 in tools/package-audio.py. Layer tuples are source recording, delay ms, relative gain, resampling rate. Source recordings are existing licensed CC0 recordings; see audio-credits.md for sources and licenses. No supplied archive or included generator was modified/run. The nominal digital RMS uses default SFX volume 70% times gate gain .95 or item gain .84; secondary mix cues actually have per-event gains, and panning/ducking alter gain. No Android device delivery logs captured. 

| Event | Recording layers | Duration s | RMS | Peak | Nominal digital RMS |
|---|---|---:|---:|---:|---:|
| gate_open | fx_10, 0, 0.65, 1.08; fx_14, 135, 0.45, 0.96 | 0.337 | 0.05264 | 0.82672 | 0.03500 |
| gate_close | fx_7, 0, 0.7, 0.88; fx_1, 65, 0.55, 0.88 | 0.437 | 0.08159 | 0.82797 | 0.05426 |
| gate_relocate | fx_14, 0, 0.58, 0.9; fx_10, 75, 0.65, 1.1; fx_14, 170, 0.35, 1.07 | 0.351 | 0.04694 | 0.83105 | 0.03121 |
| laser_fire | fx_14, 0, 0.45, 1.08; fx_17, 22, 0.78, 1.13 | 0.271 | 0.05787 | 0.83939 | 0.03403 |
| laser_cut | fx_11, 0, 0.78, 1.12; fx_17, 40, 0.4, 0.92 | 0.423 | 0.07016 | 0.81662 | 0.04125 |
| shotgun_fire | fx_0, 0, 0.9, 0.91; fx_19, 22, 0.45, 1.12 | 0.338 | 0.10049 | 0.84158 | 0.05909 |
| shotgun_hit | fx_22, 0, 0.8, 1.08; fx_11, 40, 0.4, 0.96 | 0.534 | 0.13082 | 0.80353 | 0.07692 |
| piranha_activate | fx_2, 0, 0.65, 1.1; fx_24, 85, 0.55, 1.14 | 0.722 | 0.12896 | 0.82883 | 0.07583 |
| fish_armed | fx_24, 0, 0.8, 1.08; fx_2, 75, 0.35, 1.12 | 0.808 | 0.09754 | 0.84821 | 0.05735 |
| fish_contact | fx_22, 0, 0.7, 1.12; fx_2, 45, 0.55, 0.9 | 0.928 | 0.12326 | 0.83737 | 0.07248 |
| fish_expire | fx_24, 0, 1, 0.92 | 0.272 | 0.12930 | 0.64877 | 0.07603 |
| mine_activate | fx_10, 0, 0.9, 0.95; fx_2, 100, 0.34, 1.08 | 0.861 | 0.04947 | 0.82944 | 0.02909 |
| mine_armed | fx_14, 0, 0.9, 1; fx_14, 100, 0.36, 0.95 | 0.305 | 0.04838 | 0.76120 | 0.02845 |
| mine_contact | fx_0, 0, 0.8, 0.86; fx_22, 12, 0.75, 0.9; fx_2, 95, 0.65, 1.04 | 0.859 | 0.11949 | 0.84390 | 0.07026 |
| mine_expire | fx_10, 0, 0.5, 0.9; fx_24, 120, 0.7, 0.91 | 0.395 | 0.12911 | 0.76797 | 0.07592 |
| reverse_activate | fx_20, 0, 0.58, 0.96; fx_14, 80, 0.4, 1.12 | 0.567 | 0.13072 | 0.38635 | 0.07686 |
| reverse_expire | fx_14, 0, 0.65, 0.95; fx_10, 60, 0.36, 1.12 | 0.288 | 0.06360 | 0.84155 | 0.03740 |
| freeze_activate | fx_11, 0, 0.54, 1.12; fx_14, 60, 0.42, 1.08; fx_11, 128, 0.36, 0.93 | 0.639 | 0.06695 | 0.82318 | 0.03937 |
| freeze_expire | fx_11, 0, 0.67, 0.91; fx_24, 95, 0.38, 1.1 | 0.522 | 0.09033 | 0.82935 | 0.05311 |
| turbo_activate | fx_2, 0, 0.72, 1.1; fx_15, 80, 0.62, 1.04 | 1.250 | 0.12818 | 0.73181 | 0.07537 |
| turbo_expire | fx_2, 0, 0.55, 0.9; fx_24, 90, 0.4, 0.92 | 0.883 | 0.11535 | 0.83228 | 0.06782 |
| shield_activate | fx_16, 0, 0.57, 0.97; fx_11, 100, 0.43, 1.1 | 0.531 | 0.06181 | 0.80600 | 0.03635 |
| shield_absorb | fx_22, 0, 0.8, 0.92; fx_11, 35, 0.35, 0.86 | 0.587 | 0.13112 | 0.76669 | 0.07710 |
| shield_break | fx_11, 0, 0.8, 1.08; fx_11, 90, 0.35, 0.94 | 0.595 | 0.06141 | 0.83109 | 0.03611 |
| shield_expire | fx_24, 0, 0.65, 0.94 | 0.266 | 0.13012 | 0.67883 | 0.07651 |
| item_protected | fx_13, 0, 0.67, 0.88 | 0.309 | 0.12418 | 0.66110 | 0.07302 |
| heal_activate | fx_16, 0, 0.7, 1.1; fx_14, 95, 0.4, 1.12 | 0.428 | 0.03295 | 0.83441 | 0.01937 |
| pump_activate | fx_24, 0, 0.7, 0.86; fx_2, 90, 0.35, 0.92 | 0.954 | 0.10179 | 0.86099 | 0.05985 |
| tide_activate | fx_15, 0, 0.8, 0.9; fx_2, 150, 0.52, 0.9 | 1.250 | 0.12818 | 0.69763 | 0.07537 |
| bomb_launch | fx_18, 0, 1, 0.96 | 0.671 | 0.13082 | 0.40659 | 0.07692 |
| bomb_explosion | fx_4, 0, 0.85, 0.86; fx_19, 26, 0.4, 0.94 | 0.552 | 0.13098 | 0.74637 | 0.07701 |
| block_match_small | fx_11, 0, 1, 1.02 | 0.465 | 0.06497 | 0.84601 | 0.03820 |
| block_match_medium | fx_11, 0, 0.8, 1.04; fx_11, 65, 0.4, 0.91 | 0.587 | 0.06499 | 0.83844 | 0.03822 |
| block_match_large | fx_11, 0, 0.8, 0.91; fx_11, 40, 0.48, 1.11; fx_11, 108, 0.35, 0.98 | 0.592 | 0.07387 | 0.83740 | 0.04343 |
| sink_creak | fx_19, 0, 0.52, 0.88; fx_22, 72, 0.34, 0.92 | 0.588 | 0.12210 | 0.84351 | 0.07179 |
| sink_splash | fx_2, 0, 0.78, 0.92; fx_24, 140, 0.4, 1 | 0.864 | 0.12841 | 0.74149 | 0.07550 |
| sink_bubbles | fx_24, 0, 0.68, 0.92; fx_24, 140, 0.36, 1.12 | 0.363 | 0.13063 | 0.67953 | 0.07681 |
| button_tap | fx_6, 0, 1, 0.94 | 0.053 | 0.13230 | 0.67941 | 0.07779 |
| falling_warning | fx_14, 0, 0.55, 0.92 | 0.211 | 0.05926 | 0.82797 | 0.03484 |
| anvil_impact | fx_22, 0, 0.8, 0.87; fx_1, 40, 0.3, 0.93 | 0.546 | 0.13116 | 0.72354 | 0.07712 |
| safe_impact | fx_19, 0, 0.75, 0.93; fx_22, 35, 0.35, 0.92 | 0.551 | 0.10598 | 0.84042 | 0.06231 |

Gate preview and live phase events share gateEvent; separate pool priority 10, readiness retry once at 120 ms, three distinct samples at rate 1. Critical item events use a five-stream pool priority 8 and authoritative event IDs. Missing/failed samples fall back to existing licensed clips; intentional mute/throttle does not retry. Logs report actual SoundPool API delivery status when run on Android; CI does not simulate physical playback. Repeated lifecycle cues are stopped on pause, focus loss and round transitions. Remaining acceptance: physical audibility and quality, simultaneous SFX load, item clarity, clipping and small-screen interaction.
