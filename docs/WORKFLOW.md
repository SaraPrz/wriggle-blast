# Workflow

## Set up

Needs JDK 17, Android SDK platform 35 and build-tools 35.0.0, Gradle 8.9 (there is no wrapper), Kotlin compiler 2.1.0, ffmpeg, Python 3 with Pillow, and `gh` for CI.

```bash
git clone https://github.com/SaraPrz/wriggle-blast && cd wriggle-blast
git fetch --all --tags
git switch feat/arcade-foundation         # newest work; see docs/STATUS.md
git switch -c feat/<short-name>
```

Audio is generated, not committed. Run once per clone or worktree, in this order (downloads public sources):

```bash
python3 tools/import-audio-pack.py && python3 tools/import-revised-audio.py && python3 tools/package-audio.py
```

## Test

```bash
bash tests/run-core-tests.sh                        # 137 tests, about 1 minute
python3 tools/validate-art.py
python3 tools/recovery031/test_foreground.py
python3 tools/ci/test_gradle_cache.py && python3 tools/ci/test_gradle_release.py
```

## Build and look at it locally

Set `ANDROID_HOME` and put `adb`, `emulator`, `gradle`, `zipalign` and `apksigner` on `PATH`.

```bash
bash tools/local/build.sh .local/test.apk           # signed with a throwaway key
bash tools/local/emulator.sh start <avd-name>       # 2 cores, low priority
python3 tools/local/capture.py .local/test.apk .local/shots
bash tools/local/emulator.sh stop
```

Do not build while the emulator runs: together they overload a normal computer. A throwaway-signed APK cannot update a real install; use an emulator, or uninstall first and lose settings. An emulator shows relative speed only.

## Branches

- `feat/v2-redesign`: accepted releases. A push starts signed CI. Approval needed.
- `main`: stale. Never merge into it without approval.
- `feat/*`, `fix/*`, `review/*`: work. One topic each. No force-push once shared.
- Recovery points: Build 121 `a763ca2`, Build 134 `cc6865f`.

## Signed test APK without publishing

Batch changes and verify locally first; a run takes about an hour, one at a time.

```bash
git push -u origin <branch>
gh workflow run android.yml --ref <branch> -f publish_release=false
gh run list --workflow android.yml -L 3
gh run watch <run-id>
gh run download <run-id> -D .local/run          # APK artifact expires after 7 days
```

Verify before sharing:

```bash
apksigner verify --print-certs <apk> | grep SHA-256
# must be 6f41997e62083629881341b34db097dc89dd4fb7c7100f7950ab09acff544555
aapt2 dump badging <apk> | head -1             # app ID, version code 45, 0.31.1-rollback
```

CI signs with the repository secret `WRIGGLE_SIGNING_BUNDLE`. Never print, copy or replace it. Details: [android-release-signing.md](android-release-signing.md).

## Release

1. Sara play-tests the signed test APK on a phone.
2. Sara approves the release, and the new version code and name, in writing.
3. Change the version in its own commit; run all tests.
4. Merge to `feat/v2-redesign` only as approved. Run CI with `-f publish_release=true`.
5. Check the published APK's certificate and that it updates an existing install.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| Missing `raw` resources, or a silent game | Audio not generated in this worktree. Run the three audio scripts |
| CI capture step fails with missing log lines, screenshots fine | Android dropped a log line. The scripts now check the live screen for menu and arena states; other lines can still go missing. Rerun once on the same commit, if Sara agrees |
| CI emulator step times out | CI machines vary: the same commit took 38 and over 50 minutes. Check `status.txt` files to see what had passed; no APK is uploaded |
| CI run waits | Another signed run is active; they queue |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Different signing key. Use the CI APK or uninstall |
| New art does not appear | Wrong size or path. `adb logcat -s HarborAssets`, then `validate-art.py` |
| Stutter | Read the phase split in `adb logcat -s WrigglePerf` first |
| Memory totals jump between runs | Uncollected Java garbage. Compare Native Heap and Dalvik "Heap Alloc", not the total |
| Out of memory after building | `gradle --stop` |
