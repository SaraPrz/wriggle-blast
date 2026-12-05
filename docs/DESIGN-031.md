# Wriggle Blast 0.31 — reference-based design specification (before implementation)
Status: approved direction; implementation and product acceptance NOT complete. Baseline: v0.30.0-playtest-build-96. Scope is the player's full 0.31 brief, not merely the Gate fix.

## Reference evidence
- Team17 Steam listing: https://store.steampowered.com/app/70650/Worms_Blast/ (2002; puzzle combat, 60 missions).
- Nintendo World Report, Dec 8 2002: https://www.nintendoworldreport.com/review/4012/worms-blast-gamecube (paint bazooka, wrong-color recolor, water miss, falling penalty; instantaneous shotgun, penetrating laser, lobbed timed dynamite, piranha and meteor shower; weapon switch and multiplayer; cel-shaded characters, sprites, colorful presentation, steel-drum/pop-style soundtrack and comic reactions).
- GameSpot hands-on: https://www.gamespot.com/articles/hands-onworms-blast-gamecube/1100-2865295/ (charge-dependent standard weapon and matching).
- Contemporary Mac coverage: https://www.insidemacgames.com/historical/news/story.php%3FArticleID%3D4729.html (recolor including surrounding blocks, head-to-head play).
- Longplay listing and tutorial chapter index: https://steamcommunity.com/sharedfiles/filedetails/?id=3151086166 (movement/fire, block types, stars/crates, weapon tutorials). Video descriptions accessible; actual frames/audio and the complete printed manual not independently inspected. Do not infer exact original weapon parameters or animation timings. Other Worms series manuals do not establish Blast rules.

## Design comparison
| Feature | Original evidence | v0.30 | Intended 0.31 adaptation / rationale |
|---|---|---|---|
| Bazooka | Charged colored arc, matching and recolor | Shared ballistic forecast, same-color connected removal, rival mismatch grays | Keep mobile drag, colors and accepted speeds; original cartoon bazooka/recoil/paint, preserve rival gray adaptation for existing tactics |
| Bomb | Not verified exact Blast equivalent | Immediate area blast | Retain distinct instant clear |
| Shotgun, laser | Direct fire, laser cuts through blocks | StraightAttack, charged range, capped cuts | Same Gate geometry, clear physical weapon feedback; no needless charge |
| Dynamite | Lobbed, timed large clear | Absent | Original artwork, delayed physical projectile, bounded explosion |
| Meteor/Piranha | Both documented; exact parameters not verified | Piranha exists, meteor absent | Seeded staggered avoidable meteors; expressive original fish |
| Mine/utilities | Precise original effects unverified | Floating delayed mine, Freeze, Reverse, Tide, Heal, Pump, Shield; Snatch rated 1/5 | Retain useful tactical roles, retire Snatch and Turbo; thirteen active consumables proposed plus Bazooka, stable IDs/migration and LAN bump |
| Rewards | Crate/star tutorials, special weapons | Hidden physical crates | Keep hidden rewards; fair distribution and readable surprise |
| Gate | Opposing arenas and cross-fire documented; exact barrier schedule unverified | Moving aperture, 35-unit muzzle, 30-unit boat clearance | Shared swept launch and crossing collision; no impossible crossing; retain high arcs and independent dry aperture |
| Water/falling | Miss raises water, escape causes random falling penalty; Tide Trial has continuous rise | Event-only water, launch-owner/X penalty, seven hazards | Preserve accepted event-only rules, duck Quack, piano/safe/tire and musical objects; no increased punishment frequency |
| Art | Bright, small expressive cel-shaded characters with 2D assets | Vector captains/boats/icons repeatedly rated poorly | Small original cast (Boo remains), cohesive illustrated weapons, blocks, boats, expressive action; no borrowed proprietary assets |
| Audio | Review describes comic effects and rhythmic steel-drum/pop music | Large catalog, player rates SFX/music 1/5 | Fewer meaningful default cues, optional muted voices, preserve accepted sounds and eight stable tracks; no claim of audible output without device |
| UX | Simple weapon switch, movement, fire, tutorials | Dense Studio and Item Lab rated 1/5 | Single audition, obvious Play/Stop/Next/Like/Dislike/Copy Feedback, advanced library separate; simple music player and real Practice Harbor |
| AI/match | Head-to-head and varied challenge modes documented; exact CPU algorithm unknown | Shared physics, rhythm 4/5, difficulty 3/5 | No hidden knowledge or collision privileges; compare complete seeded matches, preserve responsiveness/pacing |

Original 0.30 user feedback: enjoyment 3, similarity 3, Snatch 1, Gate 1, character art 2, SFX and Studio/music 1, controls/performance/rhythm 4. Hard mode, no diagnostic export. Both Gate observations persist, including point-blank solid-divider crossing. No physical success inferred for untested checks.

Release remains locked. Required evidence includes real rendered art, runtime UI/audio where available, new weapon integration, gameplay and Gate traces, comparative matches and final signed automatic publication. A successful CI alone is not product acceptance.
