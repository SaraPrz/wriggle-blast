#!/usr/bin/env bash
set -euo pipefail
# migration, smoke: published fixtures. gate: mandatory upgrade + smoke on the candidate.
# visual: screenshots and recording of the candidate. integrated: gate then visual in one go.
mode="${1:?specify migration, smoke, gate, visual or integrated}"
visual=0
case "$mode" in
  migration|smoke|visual) ;;
  gate) mode=integrated ;;
  integrated) visual=1 ;;
  *) exit 1 ;;
esac
python3 tools/ci/rollback-runtime.py --selftest
set -euo pipefail
mkdir -p evidence
if [ ! -e /dev/kvm ]; then
  echo "RUNTIME031 blocked: runner exposes no /dev/kvm" | tee evidence/status.txt
  exit 1
fi
sudo chmod 666 /dev/kvm
test -r /dev/kvm && test -w /dev/kvm
export ANDROID_USER_HOME="$RUNNER_TEMP/wriggle-android-user"
export ANDROID_AVD_HOME="$RUNNER_TEMP/wriggle-android-avds"
mkdir -p "$ANDROID_USER_HOME" "$ANDROID_AVD_HOME"
image="system-images;android-30;google_apis;x86_64"
timeout 360s sdkmanager "emulator" "$image"
emulator="$ANDROID_HOME/emulator/emulator"
"$emulator" -accel-check | tee evidence/accel.txt
avd="$ANDROID_AVD_HOME/wriggle031.avd"
printf 'no\n' | avdmanager create avd --force -n wriggle031 -k "$image" -p "$avd" 2>&1 | tee evidence/avd-create.log
# Never start an emulator using an assumed, missing AVD.
test -s "$avd/config.ini"
if [ ! -s "$ANDROID_AVD_HOME/wriggle031.ini" ]; then
  printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-30\n' "$avd" > "$ANDROID_AVD_HOME/wriggle031.ini"
fi
"$emulator" -list-avds | tee evidence/avds.txt
grep -Fxq wriggle031 evidence/avds.txt
adb start-server
"$emulator" -avd wriggle031 -port 5554 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot -accel on -memory 2048 > evidence/emulator.log 2>&1 &
pid=$!
export ANDROID_SERIAL=emulator-5554
trap 'adb -s emulator-5554 emu kill >/dev/null 2>&1 || true; kill "$pid" >/dev/null 2>&1 || true' EXIT
booted=0
for i in $(seq 1 150); do
  if ! kill -0 "$pid" 2>/dev/null; then cat evidence/emulator.log; exit 1; fi
  if [ "$(adb -s emulator-5554 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" = 1 ]; then booted=1; break; fi
  sleep 2
done
adb devices -l | tee evidence/adb-devices.txt
if [ "$booted" != 1 ]; then tail -n 100 evidence/emulator.log; exit 1; fi
# Boot completion can precede credential-encrypted storage/user unlock.
adb shell input keyevent KEYCODE_WAKEUP
adb shell input keyevent 82
adb shell wm dismiss-keyguard || true
adb shell settings put global device_provisioned 1
adb shell settings put secure user_setup_complete 1
unlocked=0
for i in $(seq 1 60); do
  state="$(adb shell am get-started-user-state 0 2>/dev/null | tr -d '\r' || true)"
  if echo "$state" | grep -q RUNNING_UNLOCKED || [ "$(adb shell getprop sys.user.0.ce_available | tr -d '\r')" = true ]; then unlocked=1; break; fi
  adb shell input keyevent 82
  sleep 2
done
adb shell dumpsys user > evidence/android-users.txt
test "$unlocked" = 1
adb shell wm size 720x1280
adb shell wm density 160
mkdir -p "$RUNNER_TEMP/baseline" "$RUNNER_TEMP/published117"
baseline="$RUNNER_TEMP/baseline/wriggle-blast-v2.apk"
candidate="$PWD/wriggle-blast-v2.apk"
case "$mode" in
  migration|integrated)
    # The rejected release is retired; use the exact signed CI-only archive.
    git fetch --no-tags --depth=1 origin refs/heads/archive/ci-upgrade-fixture-44
    git show FETCH_HEAD:ci-fixtures/build-118-signed.apk > "$baseline"
    printf '%s  %s\n' fb6fa4c4627fcc054574e495988172cad54346a050ca24a5bab190a1cb2e5674 "$baseline" | sha256sum --check
    ;;
  smoke)
    gh release download v0.31.0-playtest-build-117 --pattern wriggle-blast-v2.apk --dir "$RUNNER_TEMP/published117"
    candidate="$RUNNER_TEMP/published117/wriggle-blast-v2.apk"
    printf '%s  %s\n' 49be5dfcb7ecd98c606b0f790cb626d5ad0b9bb579028a48f44895cccfa9ebea "$candidate" | sha256sum --check
    ;;
  visual) ;;
  *) exit 1 ;;
esac
verify_runtime_apk() {
  local apk="$1" code="$2"
  local tools="$ANDROID_HOME/build-tools/35.0.0"
  "$tools/apksigner" verify --verbose --print-certs "$apk" > "evidence/signer-$code.txt"
  grep -Fxq 'Signer #1 certificate SHA-256 digest: 6f41997e62083629881341b34db097dc89dd4fb7c7100f7950ab09acff544555' "evidence/signer-$code.txt"
  "$tools/aapt" dump badging "$apk" > "evidence/badging-$code.txt"
  grep -Fq "package: name='com.wriggleblast.game.v2preview' versionCode='$code'" "evidence/badging-$code.txt"
}
if [[ "$mode" == migration || "$mode" == integrated ]]; then verify_runtime_apk "$baseline" 44; fi
if [[ "$mode" == smoke ]]; then verify_runtime_apk "$candidate" 43; fi
if [[ "$mode" == integrated || "$mode" == visual ]]; then verify_runtime_apk "$candidate" 45; fi
if [[ "$mode" == visual ]]; then
  adb install -g "$candidate"
  adb shell am start -W -n com.wriggleblast.game.v2preview/com.wriggleblast.game.MainActivity
  python3 tools/ci/visual-evidence.py
  exit 0
fi
python3 tools/ci/rollback-runtime.py "$mode" "$baseline" "$candidate"
grep -Fxq "PASS: $mode validation completed" evidence/status.txt
if [[ "$visual" == 1 ]]; then
  python3 tools/ci/visual-evidence.py
fi
