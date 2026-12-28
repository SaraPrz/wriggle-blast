#!/usr/bin/env bash
# build.sh <out.apk>: release build signed with a throwaway key. Low priority. Stop the emulator first.
set -euo pipefail
out=$(realpath -m "${1:?usage: build.sh <out.apk>}"); cd "$(dirname "$0")/../.."
mkdir -p .local "$(dirname "$out")"; key=.local/throwaway.p12
nice -n 15 gradle --max-workers=2 :app:assembleRelease -x lintVitalRelease -x lintVitalAnalyzeRelease -x lintVitalReportRelease --console=plain -q
[ -f "$key" ] || keytool -genkeypair -keystore "$key" -storetype PKCS12 -storepass android -alias d -keyalg RSA -validity 3650 -dname CN=LocalTest
zipalign -P 16 -f 4 app/build/outputs/apk/release/app-release-unsigned.apk .local/aligned.apk
apksigner sign --ks "$key" --ks-pass pass:android --ks-key-alias d --out "$out" .local/aligned.apk
gradle --stop >/dev/null; echo "Built $out (test key: not for distribution)"
