# CI split: test APK separate from visual evidence

Status: approved by Sara on 29 December 2026. The test-script part is on the branch. The workflow part, `workflow.patch`, is not active: GitHub only accepts changes to `.github/workflows/` from a login with the `workflow` scope. Until it is pushed, the old workflow still runs everything in one step and a failed screenshot still blocks the test APK. No run has used the new structure yet.

## Problem

One emulator step does the upgrade test, the gameplay smoke test and 35 screenshots, with a 50-minute limit. The APK is uploaded only after all three, so a slow screenshot run hides an APK that has passed every runtime check.

| Build | Emulator step | Result |
|---|---|---|
| 134, first attempt | 15 min | Failed: a log line was missing |
| 134, second attempt | 47 min | Passed |
| 135 | 50 min | Timed out after 24 of 35 screenshots |
| 136, same commit as 135 | 38 min | Passed |

## What was measured

- **CI machines vary a lot.** Builds 135 and 136 are the same commit: over 50 minutes against 38. The smoke test of the already published Build 117 took 8 minutes in one run and about 23 in another. Any limit close to the normal time will fail at random.
- **Android sometimes drops an app log line when busy.** Build 134's first attempt failed waiting for `render menu roster=0`. The same failure happened locally, with the menu correctly on screen. In ten repeated launches the line was missing three times: once in five with a live log reader, twice in five without.
- **Checks are slow.** Each one re-reads Android's log, about 3 seconds locally even when the log is short. Cutting the log's size alone would not help much.

Harness, old against new, same computer and emulator:

| Part | Old | New |
|---|---|---|
| Upgrade and smoke | 585 s, passed | 518 s, passed |
| Screenshots | 378 s, passed; earlier run failed on the missing line | 305 s and 249 s, passed |

The first new screenshot run, 327 s, passed before the on-screen check below was added. These are few runs on one computer: expect a modest saving, perhaps 10 to 30%. The larger gain is reliability and running the two parts side by side.

## What changed in the test scripts

- Follows the app's log once instead of re-reading it for every check.
- When a `render ...` line is missing for 5 seconds, looks for the same state in the accessibility label the app publishes. The upgrade test already trusts that label. The expected values are unchanged, and each use is printed. It was needed three times in two local runs.
- Other missing lines (shots, impacts, items) still fail the run.

## New structure

```text
published-APK preflight (migration, smoke)      unchanged
        |
      build     tests, audio, build, sign, certificate check
        |       hands on "internal-UNVALIDATED-candidate", kept 1 day
        +--> runtime-gate      real upgrade, settings kept, gameplay smoke, no crash, art loads
        +--> visual-evidence   35 screenshots, recording, performance (own emulator, in parallel)

package-test-apk   needs preflight + build + runtime-gate
publish            needs preflight + build + runtime-gate + visual-evidence, and the same branch and approval rules
```

## Every gate, before and after

| Gate | Test APK before | Test APK after | Release after |
|---|---|---|---|
| Preflight on published APKs | Yes | Yes | Yes |
| Core tests, simulated matches, audio checks | Yes | Yes | Yes |
| Permanent certificate, app ID, version code | Yes | Yes | Yes |
| Real 44 to 45 upgrade, settings kept | Yes | Yes | Yes |
| Gameplay smoke, no crash | Yes | Yes | Yes |
| No art-loading failure | In visual step | Moved into runtime gate too | Yes |
| Same file at every step (SHA-256) | Not needed, one job | New | New |
| 35 screenshots and recording | Yes | Separate result | Yes |

The one thing a test APK loses: a failed screenshot job no longer blocks it. The run still turns red, and `artifact-info.txt` lists the passed gates and says visual evidence is separate.

Also changed: only the publish job may write to the repository. Today every step of the build can.

## Limits

| Job | Limit | Why |
|---|---|---|
| build | 30 min | 6 min today |
| runtime-gate | 50 min for the emulator step | 23 to 35 min today |
| visual-evidence | 40 min for the emulator step | About 17 min plus start-up |

No limit for existing work goes up; the two halves stop sharing one.

## Try it

1. `git apply docs/proposals/ci-split/workflow.patch`, run `python3 tools/ci/rollback-runtime.py --selftest`, commit, push.
2. When Sara asks for a build, start one run with `-f publish_release=false`.
3. Check that the test APK's SHA-256 equals the checksum recorded by the build job, and that no "UNVALIDATED" file is shared with anyone.
4. Later, on a throwaway branch, force the visual job to fail and confirm that the run is red and the publish job is skipped.
