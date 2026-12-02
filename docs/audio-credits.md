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
