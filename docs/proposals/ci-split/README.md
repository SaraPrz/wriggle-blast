# Proposal: separate the test APK from the visual evidence

Status: waiting for Sara's review. Nothing here is active. `1-workflow.patch` needs a GitHub login with the `workflow` scope to push; `2-harness.patch` does not. Apply both together, after approval, with `git apply docs/proposals/ci-split/*.patch`.

## Problem

One emulator step does the upgrade test, the gameplay smoke test and 35 screenshots, with a 50-minute limit. The APK is uploaded only after all three.

| Build | Upgrade and smoke | Screenshots | Emulator step |
|---|---|---|---|
| 134, second attempt | 30 min | 17 min | 47 min, passed |
| 135 | 35 min | cut off at 24 of 35 | 50 min, timed out |

So a slow screenshot run hides an APK that has passed every runtime check.

## Why it is slow

- Every "has this happened yet?" check reads Android's whole log again. That log reaches about 250,000 lines, 34 MB. About 60% is one repeated kernel warning; most of the rest is audio-decoder chatter.
- Checks remember their place by line number. When the log is full, Android drops old lines and that place shifts. This may be what failed Build 134's first attempt; it is not proven.
- The final art check reads the same log, so an early "Art asset" warning could already have been dropped.

Measurements are at the end.

## Proposed structure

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

| Gate | Test APK today | Test APK proposed | Release proposed |
|---|---|---|---|
| Preflight on published APKs | Yes | Yes | Yes |
| Core tests, simulated matches, audio checks | Yes | Yes | Yes |
| Permanent certificate, app ID, version code | Yes | Yes | Yes |
| Real 44 to 45 upgrade, settings kept | Yes | Yes | Yes |
| Gameplay smoke, no crash | Yes | Yes | Yes |
| No art-loading failure | In visual step | Moved into runtime gate too | Yes |
| Same file at every step (SHA-256) | Not needed, one job | New | New |
| 35 screenshots and recording | Yes | Separate result | Yes |

The one thing a test APK loses: a failed screenshot job no longer blocks it. The run still turns red, and `artifact-info.txt` lists the passed gates and says visual evidence is separate. If Sara prefers it to block, add `visual-evidence` to `package-test-apk`'s `needs`.

Also changed: only the publish job may write to the repository. Today every step of the build can.

## Limits

| Job | Limit | Why |
|---|---|---|
| build | 30 min | 6 min today |
| runtime-gate | 50 min for the emulator step | 30 to 35 min today |
| visual-evidence | 40 min for the emulator step | About 17 min plus start-up |

No limit for existing work goes up.

## Try it

1. Apply both patches on a branch, run `python3 tools/ci/rollback-runtime.py --selftest`, push.
2. Start one run with `-f publish_release=false`.
3. Check that the test APK's SHA-256 equals the checksum recorded by the build job, and that no "UNVALIDATED" file is shared with anyone.
4. Later, on a throwaway branch, force the visual job to fail and confirm that the run is red and the publish job is skipped.
