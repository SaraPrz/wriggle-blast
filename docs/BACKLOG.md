# Backlog

In priority order. Take the first item that is not blocked. "Done when" is the acceptance test. All items keep Build 121 gameplay unchanged.

| # | Task | Blocked by |
|---|---|---|
| 1 | CI: separate visual evidence. Approved; harness done, workflow file not pushed yet | GitHub login with `workflow` scope |
| 2 | Phone play-test of Build 136 | A phone |
| 3 | One Harbour Junk captain as a moving rig, in the game | Sara's approval of the [four examples](concepts/harbour-junk/README.md); an illustrator |
| 4 | The other nine captains | 3 approved |
| 5 | 13 painted item icons | Illustrator |
| 6 | Sound mix pass | Sara's approval |
| 7 | Win and lose screens | Best after 3 |
| 8 | Painted shells, bomb, dynamite and block-break sheets | Illustrator |
| 9 | Recorded sound variants | 6; recordings |
| 10 | Painted falling objects, crate and title sign | Illustrator |
| 11 | Harbour look for the remaining dialogs | Nothing |
| 12 | Remaining frame spikes | Nothing |
| 13 | Tests for drawing without the art pack | Nothing |
| 14 | Share vector fallbacks, delete the unused ones | 4 |

## 1. CI

- Do: `git apply docs/proposals/ci-split/workflow.patch`, commit, push, then one run with `publish_release=false` when Sara asks for a build.
- Done when: one non-publishing run passes, its test APK comes from the exact signed file, and a failed visual job turns the run red without hiding a validated APK.

## 2. Phone play-test

- Check: stutter at match start, captain faces while aiming, fairness of near misses, small text, two-finger play, sound, a two-phone LAN match, heat after 15 minutes.
- Done when: the results and phone model are written in STATUS.md.

## 3. First captain rig

- Files: new `CaptainRig.kt`; `HarborArt.character` and `captainLayer` choose rig or sheet; `HarborAssets.kt` for the atlas.
- Spec: "Part-based rig to commission" in [ART-GUIDE.md](ART-GUIDE.md). Motion and look reference: `docs/concepts/harbour-junk/`.
- Drive it only from `CaptainMotion`, `BoatState` and the existing cosmetic timers. No new simulation state, delays or wire data.
- Done when: all eleven states show in the game; hands hold the weapon from 12 to 88 degrees; the face stays visible; the body stays within 38 DU; the other nine captains still work from sheets; `WrigglePerf` draw time is no worse; Sara has approved it on a phone.

## 5, 8, 10. Painted assets

- `python3 tools/validate-art.py --missing` lists exact names, sizes and frame counts, most visible first.
- Done when: the validator passes, `HarborArt.kt` draws the file, and a 1280 x 720 capture shows it reads at playing size.

## 6, 9. Sound

- Plan, measurements and delivery format: [AUDIO-GUIDE.md](AUDIO-GUIDE.md). Change gains only in item 6.
- Done when: Sara has compared before and after by ear.

## 7. Win and lose screens

- Large acting captain, clearer result, longer sting. Presentation only: rules and match timing stay as they are.

## 11. Dialogs

- Music, Sound Studio, multiplayer and practice picker. Settings already uses `AlertDialog.harborLook()` in `MainActivity.kt`.
- Keep every label and control: CI finds them by text.

## 12. Frame spikes

- Seen on emulators: about one frame in 50 over 16 ms, worst 152 ms in Build 136. The four worst frames there: one mostly audio (117 ms), three mostly the CPU opponent or simulation step (61 to 97 ms), which is frozen code.
- The remaining audio cost is not `SoundPool`, which already runs in the background. Check `MediaPlayer` start and pause in `DuelAudio.kt` first; not yet confirmed.
- Start from the phase split in `WrigglePerf`. Drawing candidates: new `Path` and gradient objects each frame in water, HUD and portraits.

## 13. Fallback drawing

- With `assets/art/` removed, every screen should still draw. Nothing checks this today.

## Gameplay proposals: need Sara's decision, not implemented

1. Spread the CPU opponent's planning over several simulation steps. Removes its hitch, but could change its choices, so compare simulated matches and play-test.
2. Hold the result panel for about 1.5 s so the sinking and the celebration are seen. Affects only the time after the match is decided.
