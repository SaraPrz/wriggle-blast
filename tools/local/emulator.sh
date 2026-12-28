#!/usr/bin/env bash
# emulator.sh start <avd-name> | stop: headless, 2 cores, low priority, on port 5554.
set -euo pipefail
if [ "${1:-}" = stop ]; then adb -s emulator-5554 emu kill; exit; fi
avd=${2:?usage: emulator.sh start <avd-name>}; mkdir -p "$(dirname "$0")/../../.local"
nohup nice -n 15 emulator -avd "$avd" -port 5554 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot -memory 2048 -cores 2 >"$(dirname "$0")/../../.local/emulator.log" 2>&1 &
adb -s emulator-5554 wait-for-device
until [ "$(adb -s emulator-5554 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done; echo ready
