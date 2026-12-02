# Wriggle Blast project handover

Development branch: `feat/v2-redesign` only. Do not merge to main.
Last approved baseline for development: b9438db0391e776c2aa2093575f5e8f51607b0f7; published v0.18.0-playtest-build-42, CI run 46806724980. APK application ID com.wriggleblast.game.v2preview; versionCode 28 and versionName 0.19.0-playtest. User explicitly superseded concept approval and intermediate-preview workflow.

## Architecture and assets
Native Kotlin Android, Canvas rendering. Engine.kt owns state, combat, events, items, lifecycle and Wire snapshots. FlightPhysics.kt owns projectile integration/forecast; ArcadeMotion.kt owns gate, falling objects, ceiling and cosmetic motion; TacticalBot.kt owns CPU. MainActivity.kt/HarborArt.kt handle input and art, Lan.kt/HarborDiscovery.kt/LanMotion.kt handle host authority and guest rendering. DuelAudio.kt and tools/package-audio.py manage audio; see docs/audio-credits.md, drawable resources and art/. Tests: tests/CoreTest.kt and tests/run-core-tests.sh.

## Accepted / rejected
Keep drag-to-aim release, touch zones, launch power, trajectory accuracy, readable ammo, Easy balance, stationary open gate and closed relocation, original shooter and launch X punishment, nonreflecting outer exit, own-water penalty only, independent Heal/Pump, death/scoring/respawn, modes and LAN, performance. Five items: Bomb, Tide, Heal, Pump, Shield. Color Swap rejected. Lagoon Pals characters/boats rejected as art direction, user superseded preapproval; evaluate integrated iterations by physical playtest.

## Physical v0.18 playtest
Characters 2/5, boats 2/5, blocks 3/5, board composition 3/5, background 3/5, inventory 3/5, Heal/Pump 4/5, Shield untested, Easy 4/5, CPU items 3/5, ceiling/water 3/5, rhythm 3/5, falling logic 3/5, sinking 3/5, motion 3/5, ammo 4/5, performance 4/5, SFX 2/5, music 3/5, Worms Blast similarity 3/5, enjoyment 3/5. Unexpected falling objects and water changes; dislikes characters, boats, music, menu.

## Latest technical iteration
- CI push still tests/builds/signs/uploads artifacts; automatic release after successful push CI, version derived from signed APK. Preserve permanent signing identity; never expose or change secrets.
- Competitive scheduler no longer creates ambient visitors. Explicit test injection remains available internally; Practice retains visitors.
- Falling objects assigned IDs at creation; bounded host-side trace records cause, responsible shooter (when relevant), source block/shot, X, creation/activation/impact, damage and water displacement. Practice TRACE shows recent events. History clears on round reset. Existing shot ownership and immutable launch X retained.
- Water displacement for heavy hazards only on transition to settled water; tire bounce harmless. Debris and crates retain existing rules. Surge target clamped before application. Localized cause/amount notices travel in existing burst snapshots. A bounded water ledger links discrete changes to cause, affected side, responsible player, source shot/fall ID when applicable, requested/accepted rise and before/after target. Environmental pressure remains aggregated in waterTotals; respawn resets the water target and queue. LAN handshake/discovery protocol 17 due to changed semantics.
- Tests added for no competitive visitors, trace identity and water accounting. CI run 46813901329 on 9e190002ba1ac5b28ab62b2cde8b9fd25faf37e5 succeeded: 82 JVM tests, 840 controlled trajectories (maximum error 0.0), 12 board layouts, Android compile and pinned certificate verification. Signed APK artifact 15571754846 uploaded; release step skipped. Physical-device testing remains pending.

## Pending
Additional stale-event, round/respawn, queue and device-specific tests; physical verification of direct inventory, character/hull art, animations, sound/music, menu navigation, performance and LAN. No new weapons. Integrated prereleases authorized for physical testing. Increment versionCode and versionName for each iteration; use signed automatic release workflow and verify release and certificate. Update this document each iteration.

## Creative review
Three generated offline concept sheets (hand-drawn cartoon, classic arcade cartoon, pixel art) presented for aesthetic approval only. These are not gameplay screenshots or production assets; illustrative board shapes, HUD, species, and menu options are not binding. Preserve actual hanging hex grid, two arenas, gate, HP/lives and accepted touch controls. Original synthesized audio prototypes presented separately; no existing assets replaced. Historical concepts only; integrated Little Captains direction now implemented and subject to physical playtest, not separate approval.


## Integrated v0.19.0 playtest
Pip (fox) and Boo (ghost), cached original flat-color heads with eight expression indices, drawn hulls, improved layered sinking and bomb particles, updated block palette, direct five-slot supply dock, separate ammo and unchanged move/aim zones, home screen with prominent Play and Settings grouping, original procedural audio set and soundtrack (previous options retained). Existing background/cannon and core physics retained. No preview approval gate: user will judge on physical device. No device or audio audition performed by developer environment. Integrated commit 8d4c735c613a97bc5865d56231bb80dbd751b964: CI run 46818173618 passed Core JVM tests; audio packaging, Android compilation, signing and automatic prerelease publication in progress at time of writing. Do not claim release exists until verified. New audio selection preferences default to the new original choices while preserving independent existing volume settings and older choices.

## Permanent iterative release workflow
Implement requested gameplay, visual, UI, animation and audio changes together; run complete regression suite; increment versionName/versionCode; commit and push to feat/v2-redesign; CI tests, compiles, signs with permanent identity, checks certificate and app ID, automatically publishes a GitHub prerelease derived from actual APK version; verify release, provide direct APK URL and questionnaire; use physical feedback to plan next version. No manual dispatch, ZIP extraction or intermediate preview requested. Never merge to main. Update this document each iteration.
