# Audio credits

- **Battle at sea**, Thimras, CC0 1.0, https://opengameart.org/content/battle-at-sea — cannon_fire, cannon_hit_ship_short and cannon_miss. Source files selected from the author's page.
- **Kenney**, CC0 1.0, Impact Sounds (https://kenney.nl/assets/impact-sounds), RPG Audio (https://kenney.nl/assets/rpg-audio), UI Audio (https://kenney.nl/assets/ui-audio), Music Jingles (https://kenney.nl/assets/music-jingles). Source copies pinned to Mcamento8/open-game-sfx-index commit 34bbe8b525b5ceff3804915ea745532af11f6055. CC0: https://creativecommons.org/publicdomain/zero/1.0/.
- **Pirate Ship Theme Loop** — beardalaxy, CC0, https://opengameart.org/content/pirate-ship-theme-loop
- **Faster Does It** and **Carefree** — Kevin MacLeod (incompetech.com), CC BY 4.0, https://creativecommons.org/licenses/by/4.0/. Original tracks https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1100794 and https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1400037. Source mirror pinned to Prixeree/docuforge-assets af1ecb7a85c0b5d4dfd1af3ebe80bd75cca800b1.
- **BOING!** — Aeva, CC0, https://opengameart.org/content/boing. **Silly Sound Effects** — EZduzziteh, CC0, https://opengameart.org/content/silly-sound-effects.

Effects are shortened, filtered, normalized and transcoded; selected Tide/bomb cues are pitch-shifted. Music is normalized and transcoded. The exact mapping and hashes printed at build time are in tools/package-audio.py and the workflow log. Run `python3 tools/package-audio.py` before local Gradle builds (curl and ffmpeg required). Downloads occur only at build time. APK contains all audio files, no runtime Internet requirement. This is a new licensed-asset mix, not a claim of professional subjective audio quality; the environment cannot audition recordings.

0.15: removed Sneaky Snitch. Two presets share common effects and have alternative recordings or softer edits for selected categories. Music selection previews immediately, no restart. All three are candidates selected from descriptions, not auditioned here.

0.17: alternate CC0 Kenney wood/soft/glass impacts, pickup cues and creak, plus existing CC0 bloop for sinking. Same three music tracks. No listening validation available.

0.18: Pump uses the existing CC0 bloop recording; Shield uses Kenney CC0 PIZZI03. Existing licensed music and audio settings retained. Not auditioned here.

## v0.19 Little Captains
Original procedural music composition and 27 synthesized event effects generated from tools/original-audio.py; no external samples or third-party composition. Previous licensed choices remain. Physical audition required.

## v0.20
Faster Does It retained unchanged and default for new installations. Original sinking cue revised into reaction, loss of buoyancy, splash, bubbles and final note; original generator, no new third-party samples. Audio not auditioned in this environment.

No Good Layabout (USUAN1100131) and Hot Swing (USUAN1100202) — Kevin MacLeod (incompetech.com), CC BY 3.0, https://creativecommons.org/licenses/by/3.0/. Original recording normalized and converted to Ogg Vorbis. Source/license: https://commons.wikimedia.org/wiki/File:No_Good_Layabout_(ISRC_USUAN1100131).mp3 and https://commons.wikimedia.org/wiki/File:Hot_Swing_(ISRC_USUAN1100202).mp3. Primary source incompetech, archive fallback Wikimedia. Existing Faster Does It file and settings preserved. Tracks restart at their natural endings; seamless musical loop not verified. No personal audition.

## v0.21 selective SFX
Existing Kenney CC0 soft wood, soft impact and pizzicato jingle samples and EZduzziteh CC0 bloop reused with revised bandwidth and duration. No new music recordings added. Optional external audio pack uses stable pack_fx_<eventId> raw resources, existing event IDs unchanged; only install appropriately licensed files and document them. Android playback not auditioned.

### External asset pack contract (v0.21)
Optional Android raw assets `pack_fx_<id>.ogg` override the existing SFX preset only when SoundPool reports the sample ready. Keep these event IDs stable: 0 cannon, 1 hit, 2 splash, 3 pickup, 4 blast, 5 victory, 6 tap, 7 count, 8 go, 9 defeat, 10 power, 11 gem match, 12 gate, 13 hurt, 14 charge, 15 surge, 16 repair, 17 recolor, 18 bomb launch, 19 drop, 20 boing, 21 surprise, 22 thud, 23 sink start, 24 sink end, 25 pump, 26 shield. Legacy resources remain fallback. Keep samples short (SoundPool decoded-memory limits), normalized without clipping, and provide attribution/source/license for each. Music stable preference IDs map to existing raw resource entries: pirate→harbor_theme_0, faster_does_it→1, carefree→2, little_captains→3, no_good_layabout→4, hot_swing→5. A new soundtrack should add an explicit stable ID/resource/name rather than reusing a prior ID. APK resource validation follows the actual compiled resource table rather than guessing ZIP names. Physical listening, repeated track switching, pause/resume and gameplay transitions remain acceptance checks.

## v0.22 Claude audio pack
User supplied Wriggle Blast Audio Asset Pack v0.1, original code-synthesized prototype, manifest states free to use/modify/ship; no third-party audio or recordings. SOURCING.md lists potential replacements only, not bundled sources. Archive hash: 313d48ba21604d14a3379a892cc233fac3cee68a4b73f4f876f8f3449771200b. Source ZIP kept intact at audio-packs/claude/Wriggle_Blast_Audio_Pack.zip once transferred. Runtime importer includes exactly 361 OGGs; excludes 15 review previews and generator source. No regeneration or audition. Existing licensed music and effects remain unchanged. Preserve accompanying README, SOURCING and full manifest inside source archive; generated runtime catalog uses stable event IDs and SHA-256 manifest. The actual archive has not yet been transferred to GitHub.

## v0.23 original audio selection and naming
Original source ZIP preserved byte-for-byte; see pinned SHA-256. Three rejected track masters remain inside source ZIP but are not extracted into APK. All other pack assets retained exactly. Preset Original (index 3) retains prior pack behavior; Curated arcade (index 4) selectively routes gate, lightning, shield, water, cannon and large-match events to Original pack; common tap, match, pickup, recolor, thud, blast and shield fallback favor Cartoon alternate when loaded, otherwise Harbor; countdown procedural; other events Harbor fallback. Per-event priority and gain from supplied manifest, priority inverted 6-p; pack minimum gaps 230ms block, 240ms pickup, 180ms splash/impact, 65ms general, legacy 230ms match/recolor, 240ms pickup, 100ms tap, 180ms environmental, 65ms general. One primary cue; fallback only for missing/loading/failed, not throttle/mute. Curated sink wood, water splash, bubbles timed on lifeTime. Voice default off in curated, optional quiet major match/victory. Original provenance unchanged. Source generator not run. No audition or claim of improved subjective quality.
