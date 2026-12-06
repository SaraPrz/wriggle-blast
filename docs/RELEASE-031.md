# Wriggle Blast v0.31.0 — integrated playtest

This is a technical playtest build, not a claim of player approval. Upgrade in place from v0.30.0 using the same application ID and permanent signing identity; versionCode 43, LAN protocol 28 (both LAN peers need the same protocol).

- New original arcade harbor visuals, four recommended captains including Boo, hulls, blocks, weapon illustrations, falling Guitar, sinking stages, and readable current/opponent weapon HUD.
- Point-blank and moving Gate collision correction shared by actual launches and forecast; real Practice Gate close-up/cycle drills. Dynamite delayed fuse, Meteor warning and avoidable impacts; 13 active consumables, unlimited Bazooka, retired Snatch/Turbo, existing physical hidden reward and event-only water rules.
- Sound Studio category browsing, optional recorded Foley previews, explicit selection and persistence, feedback export, simpler music preview/pause/use, eight tracks and dedicated Practice Harbor. Approved duck, piano, safe and tire sounds retained. New Foley candidates unreviewed and optional; no automatic replacement.
- Measured Easy/Hard tuning: all 36 scripted matches complete, Easy median 763.85s vs 1219.20s, Normal 547.26s vs 568.77s, Hard 407.94s vs 370.74s with shorter upper tail. Easy still has long matches; real-player pacing needs review.

Build 114 locked validation: 137 core tests, 4,320 production Gate launch cases, signing continuity, Android compile and actual runtime upgrade/interaction pass. See [runtime evidence](https://github.com/SaraPrz/wriggle-blast/actions/runs/47654395375/artifacts/15989749369), [pacing evidence](https://github.com/SaraPrz/wriggle-blast/actions/runs/47654395371/artifacts/15990116266), [Foley evidence](https://github.com/SaraPrz/wriggle-blast/actions/runs/47654395375/artifacts/15989403321), and docs/VALIDATION-031.md. The publishing workflow must repeat all integrated gates before release.

Physical speaker playback, multitouch, physical LAN, real-device performance, visual quality and original human/CPU Gate observation still require player review. See docs/PLAYTEST-031.md.
