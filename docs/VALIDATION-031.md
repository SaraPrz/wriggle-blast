# v0.31 — locked development validation checkpoint

Date: 2026-12-05. Not a release or a request for player testing.

## Source and CI

- Publication lock: 3d9b77126b57e0d9fc245283c034a5ff3c664c21.
- Reference specification and baseline diagnostic: c706e4153a91cd99ddcf6b27bfc1272593f69495.
- Gate correction: 1bf8f4907b4bafe26f343d7777cc870092dc99a5.
- Corrected diagnostic fixture, Sound Studio and music UI/audio changes: 34c556454ab19366c059e06178d55db33ba27455; Build 100 successful.
- Practice Harbor: 5ad979a863d78aec74d219533f1a7ebd2c286221; Build 101, https://github.com/SaraPrz/wriggle-blast/actions/runs/47557291726, success, release step skipped. 133 core regression tests. Internal signed APK only; no v0.31 publication.
- Current executable version remains 0.30.0-playtest, versionCode 42, LAN 27. Latest public release remains Build 96.
- Signer SHA-256 unchanged: 6f41997e62083629881341b34db097dc89dd4fb7c7100f7950ab09acff544555.

## Gate production evidence

Baseline Build 98 (https://github.com/SaraPrz/wriggle-blast/actions/runs/47555833579): Cannon and Bomb reproduced point-blank defect before test fixture stopped on full inventory. Left boat x470, pivot (470,416), nominal muzzle (504.23517,408.72308), time10.6, closed aperture top=bottom249.67998. First tick x524.1728, y406.12354, vx+610.36414, vy-152.87614, dividerHits1, incorrectly across divider.

Build 101: same left boat and nominal muzzle. Actual contact x486, y412.5991; safe spawn x485.98044, y412.60324. First tick x475.80774, y410.0037, vx-610.36414, vy-152.87614, dividerHits1. Mirrored right boat x530, safe spawn x514.0196, first tick x524.1924, vx+610.36414. Laser and Shotgun terminate at safe boundary x485.98044 or x514.0196. Shared launch and swept aperture collision with water interpolation and forecast integration. Tests cover 3456 production launch cases, 840 controlled trajectories (max error 0), 340 mirrored ballistic pairs and 72 straight-weapon pairs. Practice close-up resets both launch positions, tests real weapon commands. The point-blank cause is reproduced and corrected in tested cases; older near-closure human/CPU physical observation is not fully explained or physically verified. No claim of complete Gate fairness.

Water regression: 7.9998779 + 7.9998779 +35 +0 rebound = 50.999756 applied; no extra rebound displacement.

## Studio/music and practice

Android screens implemented, compiled: category buttons, readable sound titles, Play/Stop, candidate comparison, rating/like/dislike, optional comments, preferred vs committed choice, Previous/Next, Copy Feedback, advanced technical library; existing preferences retained. Async preview player lifecycle, descriptor/cache fallback, cancellation/focus guards. Music list of eight tracks with Play/Pause/Use, status, volume and restore gameplay selection. Practice Harbor uses existing actual renderer icons; one-tap drill selection, short explanations, repeat/reset and Gate close-up. No new cohesive original art asset set; no actual screenshot, device/emulator interaction, audio-output capture or subjective acceptance.

Build 101 shared catalog: 291 rows, 105 declared active events, 96 available character reaction entries, 605 individual assets, 244 alternatives, eight music tracks, four unavailable references; missing/absent/unmapped lists empty. 52 lifecycle keys; packaged metadata 605, 29 candidate groups, Carefree absent, exact duck and 11 separate A/B pairs verified. Original archives retained. Android compilation/signing/packaged audio checks passed. Catalog counts do not measure usability or audibility.

## Comparative pacing — unresolved regression

Same seeded match benchmark Build 96 vs Build 101: completed 3/3 both; sorted durations 468.53333/493.16666/508.58334 -> 444.71667/511.05/609.18335 sec. CPU shots/min 15.956108 -> 15.105914. Separate DIFFICULTY028 current policy=1: Easy 0/3 -> 0/3, Normal 2/3 -> 2/3, Hard 3/3 -> 1/3 within 600-second cap. Hard aggregate player HP loss 1620 -> 1850, direct HP loss 286 -> 338, aggregate simulated seconds 1280.8 -> 1786.5833. These are not physical ratings. Corrected collision changes play; pacing/difficulty not yet tuned.

## Release blockers

Active roster remains the prior twelve items including Snatch. Dynamite/Meteor and retirement migration NOT implemented. Atomic integration attempt exhausted tooling call limit before any GitHub write. No LAN schema change or version increment yet. New unified visual direction (characters/boats/weapons/blocks/arena/animations), curated sound design, HUD, full practice coverage for new items, fair rewards, pacing tuning, real runtime evidence and final complete integrated validation remain outstanding. Keep publication disabled. No partial APK link; no claim that player satisfaction or full redesign is achieved. Finish new weapons and state migration, original artwork and actual renderer integration, audio and usability improvements; revalidate before publishing single complete signed v0.31. Do not discard completed Gate/Studio/practice work or replace existing accepted controls.
## Build 110/111 recovery

Build 110 (47562062242) passed 137 JVM tests, 4320 actual Gate launches, 39 packaged Foley candidates, signing continuity; emulator failed AVD lookup. Build 111 (47563212788) passed 137 tests, 4320 Gate launches, 40 packaged Foley candidates, 697 catalog assets with zero missing/absent/unmapped, signing continuity. KVM and emulator-5554 boot successful, but baseline launch was attempted before user unlock and with package-relative class not the actual Kotlin namespace. Artifact 15951286864 contains emulator and logcat evidence, no screenshots. Correct launcher resolution and post-boot unlock checks committed for next candidate. Easy experiment failed comparative pacing: full matches 458.81668/484.75/1066.45 sec vs Build 110 474.7/480.35/499.7; restore the prior Easy policy, common scripted benchmark and measure again. Hard 3/3, Normal 2/3, Easy 0/3 within 600s on Build 111; new benchmark player used Dynamite, so these numbers cannot be attributed solely to AI changes. No release approval. Source-art sheet audit: 43 native vector resources, 393 exact path geometries in the three committed SVG sheets; this is source verification, not runtime screenshots.


## 2026-12-06 — recovery and measured pacing selection (publication still locked)

- Build 112 failed before candidate install because narrow window dump omitted focus fields; baseline was resumed, visible, unlocked and running (PID 3748). Actual artifact 15951705781. Standalone preflight run 47651171007 passed baseline install/launch, foreground negative HOME and positive re-entry, Practice dialog. Seven captured-dump parser regression cases passed.
- Common exact-baseline/current simulation: 12 identical seeds per difficulty, 1800-second observation cutoff, not an in-game limit. Easy baseline 11/12, median 1219.20 s, P90 1696.13; current 10/12, median 1278.52, P90 1545.08. Normal 12/12 both 568.77→547.26; Hard 12/12 both 370.74→436.32. See paired telemetry artifact 15987474453. Current Easy 4044 launches, 41 boat impacts; 1671 matches, 1698 recolors. Stationary percentage is not inactivity; aiming/charging counts as stationary. Tide dominates water changes, no environmental rise.
- Isolated trial runs 47651661250, 47651936711, 47652420533. Selected combined Easy: all 12 complete, median 763.85, P90 1161.63, max 1310.12, player wins 8/12. Moderate shared ceiling, forecasted real offensive openings, less premature heal/pump; no hidden resources, arbitrary damage or time limit. Hard softened aiming: all 12 complete, median 407.94, P90 515.22, max 546.48; player wins 2/12. Normal unchanged. Final integrated run must repeat comparison and regression tests; Easy remains lengthy in some seeds and physical difficulty remains unreviewed.
- Runtime harness now asserts foreground and actual state/event transitions, signed upgrade identity and preference continuity, rendered captain/arena, native category filter, optional Foley audition/select/persist/live dispatch, music preview/pause/resume and selection, practice, real weapon interactions, Guitar and Gate. Real screenshots are not source artwork. Emulator has no physical audio output; user listening and device multitouch/performance remain distinct. All 43 vectors and 40 candidate resource identities preserved. Source checksums pinned against Foley evidence #3. No change to app ID, versionCode 43, LAN28 or signing key.

Historical statements above about absent art, Snatch or versionCode 42 describe earlier checkpoints, not current source. Current source has 13 active consumables, unlimited Bazooka, retired Snatch, 43 implemented vectors and 40 technically verified optional Foley resources. All remaining candidate runtime assertions must pass before publication.

## Build 113 — integrated AI/audio/signing pass, cold-launch recovery

Run 47653380198 (18ff33e): core regression, complete 36 seeded matches, original archive, 27 verified Foley source digests and 40 candidate identities, catalog, Android compilation, permanent signer and packaged resource checks all passed. Integrated Easy median 763.85 s/P90 1161.63/max 1310.12, all 12 complete, 8 player wins; Normal unchanged 547.26/P90 785.60/max 809.55; Hard 407.94/P90 515.22/max 546.48, 2 player wins. Runtime artifact 15989094224: baseline cold start returned ActivityManager internal timeout WaitTime 10193 ms, then ActivityTaskManager Displayed the exact app at +16s350ms. Screenshot was blank at premature assertion, not a proven crash. Correct runtime launch check now accepts an asynchronous request only if exact component is confirmed drawn by a new Displayed event and actual live/resumed/unlocked foreground state, with negative parser tests. No candidate install/screenshot yet. Keep publication locked.
