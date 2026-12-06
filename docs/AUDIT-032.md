# v0.32 quality audit and task ledger

## Baseline and priorities

Build 117 source is `ea3e33e`. Release documentation is at `59e3335`. The workspace was clean on `main` before fetching and switching to the existing `feat/v2-redesign` branch. The baseline APK SHA-256 matched the published digest. Reviewed actual Build 117 CPU arena, Practice, Gate, Meteor and menu captures alongside the Kotlin simulation, Canvas renderer, bot, generated audio catalog and release workflow.

- **P0 board and cast.** In gameplay the repeating square bevels flatten the board into a UI panel. White rectangles surround every match and question-mark discs cover adjacent tiles. Captain faces, arms and launchers can compete for the same space. Treat the board as the playfield, make identifiers readable on each tile and give the captains separate silhouettes and silhouettes that read at HUD size.
- **P0 Gate.** Existing tests check many true launches but did not cover equal touch-produced and bot-produced commands followed by visible snapshot blending. Current Gate geometry is displayed beside older interpolated projectile poses. Resting Dynamite originally fell back to owner when the shutter caught a charge with no horizontal velocity. Those paths invite confusing results. The exact phone report remains unconfirmed. Keep explicit coverage of point-blank and moving shutter cases, plus true release and diagnostic evidence.
- **P0 arsenal.** Build 117 Meteor targeted broad preassigned columns and drew the warning at water even under roof cover. Interceptions could hide the actual decision. Anchor the strike pattern to the rival at activation, show the true interception surface, and keep a way to sidestep or shelter. Draw the settled Dynamite fuse and radius. Retain the choice between flexible color clearing (Bomb), linear cutting (Laser), short spread (Shotgun), zoning (Mine, Piranha, Meteor), disruption (Reverse, Freeze), pressure (Tide), and recovery (Heal, Pump, Shield).
- **P1 pacing and movement.** The 4/5 ratings for trajectory and rhythm make them baselines. Improve presentation near the Gate and update CPU response to visible Meteor danger. Keep fixed-step integration, drag gesture, physical crates, finite inventory and water event rules. Match comparisons use the existing 36 seeded scripted match benchmark.
- **Audio.** Build 117's pack and choices remain the reference. Preserve exact archives, sound routes, preferences, approved falling sounds, optional Foley and explicit Sound Studio selection. Listening quality stays with the physical playtest.

In the reference game, ammo decides which cluster is worth clearing, support determines where it falls, and physical crates make the player leave a good firing position. The consequence is readable enough to set up a second decision. Use that rhythm, with original visuals and audio. [Worms Blast product overview](https://store.steampowered.com/app/70650/Worms_Blast/) · [Gameplay longplay](https://www.youtube.com/watch?v=vXDKsXzK0Cw) · [Contemporary review](https://www.gamespot.com/reviews/worms-blast-review/1900-2901864/)

## Working ledger

| Work | Main files | Evidence and remaining work |
| --- | --- | --- |
| Visual direction | `HarborArt.kt`, `harbor032_*.xml`, `docs/art032/` | Tile treatments compared at 36 px with 32 px row pitch. Ceramic floats have the tightest grouping with readable symbols. Pennants leave diagonal gaps. Beach glass clusters look looser. Confirm the whole art set on a physical display. |
| Gate | `FlightPhysics.kt`, `Engine.kt`, `ArcadeMotion.kt`, `LanMotion.kt`, `MainActivity.kt`, `CoreTest.kt` | Traces contain authoritative launch parameters, muzzle, initial prediction, water, aperture and decisions. Export from Practice or any authoritative match. |
| Arsenal and rewards | `Engine.kt`, `ArcadeMotion.kt`, `HarborArt.kt`, `TacticalBot.kt` | Meteor lanes, cover, descent and dodge logic. Fuse, blast area, reward tags and crate readability. Physical hidden reward loop remains intact. |
| Version and validation | `app/build.gradle.kts`, `Lan.kt`, `HarborDiscovery.kt`, `android.yml`, `runtime-031.py` | 0.32.0-playtest, code 44, protocol 29. Integrated Android job upgrades from the exact published Build 117 APK and retains signing, audio and runtime assertions. |
| Handover | `PROJECT-HANDOVER.md`, `PLAYTEST-032.md`, `RELEASE-032.md` | Capture equivalent gameplay and assess performance. Run the signed workflow only for the integrated candidate. Record release metadata after verification. |

## Arsenal review

| Item | Decision in a duel | Counterplay and feedback |
| --- | --- | --- |
| Bazooka | Clear the highlighted group or take a risk on an opponent shot | Dodge the arc or use the Gate. The active ammo indicator sits inside matching floats. |
| Bomb | Trade a charge for area clearing independent of ammo color | Physical arc, cover and Gate rebound still apply. The large barrel and shell separate it visually from Bazooka. |
| Tide | Raise the rival's water when clearance is already tight | Pump recovers clearance. A water change names its cause and shows the new target level. |
| Heal | Spend a slot to regain up to 30 HP before another damaging exchange | Opportunity cost is a charge, inventory slot and utility cooldown. HP feedback reports the applied amount. |
| Pump | Lower your own water when the board is close | Gives up an offensive item window. The water display follows the applied change. |
| Shield | Save it for a hazard or direct attack | Two protected hits and a visible expiry give the rival a timing decision. Flooding still applies. |
| Laser | Cut a useful line rather than spend several colored shells | Cover direction and the Gate constrain the result. The preview identifies individual targeted blocks. |
| Shotgun | Pick up to three nearby targets with a shorter reach than Laser | Distance and Gate geometry limit a direct hit. Twin barrels distinguish it on the boat. |
| Piranha | Send an advancing waterline threat and force the rival to change course | Warning, tailbeat, wake and leap show direction and contact. Time or Shield allows an escape. |
| Mine | Make a route costly and contest a supply pickup | The persistent obstacle, early warning and fuse show when to stop or move away. |
| Reverse | Break a committed aim or movement plan | Visible timer, brief duration and immunity leave a recovery window. |
| Freeze | Delay an opponent's prepared shot or keep them in a dangerous lane | Visible thaw time and immunity let the rival plan recovery. |
| Dynamite | Put a timed blast into a future clearing or denial position | Dodge the marked radius before the fuse burns out. A physical pack tumbles, settles and flashes. |
| Meteor Shower | Mark lanes around the rival with a staged strike pattern | Locked lanes, visible board cover and staggered timings create places to shelter or move through. Separate strike and splash cues already exist in Sound Studio. |
