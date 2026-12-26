#!/usr/bin/env bash
# Full assembleRelease (including release lint). Never refresh the entire cache
# or retry deterministic compilation, lint or verification failures.
set -euo pipefail
evidence="${RUNNER_TEMP:?}/wriggle-gradle-evidence"
mkdir -p "$evidence"
cache_home="${GRADLE_USER_HOME:-$HOME/.gradle}"
check_cache() {
  python3 tools/ci/verify-gradle-cache.py "$cache_home" | tee "$evidence/cache-$1.txt"
}
run_gradle() {
  local name="$1"; shift
  timeout --kill-after=15s 210s gradle :app:assembleRelease --no-daemon --max-workers=2 "$@" 2>&1 | tee "$evidence/$name.log"
}
check_cache before
cache_files=$(sed -n 's/^Gradle cache SHA-1 content-address checks: \([0-9][0-9]*\) files OK$/\1/p' "$evidence/cache-before.txt")
test -n "$cache_files"
if [ "$cache_files" = "0" ]; then
  echo "Gradle dependency cache is empty; using bounded online dependency resolution."
else
  if run_gradle offline --offline; then
    check_cache after
    echo "PASS: full release assembly from checked cache" | tee "$evidence/status.txt"
    exit 0
  fi
  # Only a genuinely missing offline dependency justifies using the network.
  if ! grep -Eiq 'No cached (version|resource|listing|artifact).*offline mode|not available for offline mode|available for offline mode|Plugin \[id:[^]]+\] was not found|could not resolve plugin artifact' "$evidence/offline.log"; then
    echo "::error::Offline build failed for a reason other than missing cached dependencies."
    exit 1
  fi
  echo "Offline dependency cache incomplete; using bounded online dependency resolution."
fi
# No --refresh-dependencies: preserve existing repository metadata and artifacts.
# Retry only demonstrated transient dependency transport failures, at most 3 times.
for attempt in 1 2 3; do
  if run_gradle "online-$attempt"; then
    check_cache after
    echo "PASS: full release assembly after bounded dependency resolution (attempt $attempt)" | tee "$evidence/status.txt"
    exit 0
  fi
  log="$evidence/online-$attempt.log"
  if ! grep -Eiq 'Could not (resolve|GET|HEAD|get resource|download|transfer)' "$log" ||
     ! grep -Eiq 'status code (429|500|502|503|504)|Too Many Requests|Read timed out|Connect timed out|Connection reset|Connection timed out|Temporary failure in name resolution' "$log"; then
    echo "::error::Non-transient Gradle failure; not retrying."
    exit 1
  fi
  if [ "$attempt" -eq 3 ]; then
    echo "::error::Dependency transport retry budget exhausted."
    exit 1
  fi
  delay=20
  if [ "$attempt" -eq 2 ]; then delay=60; fi
  echo "Transient dependency transport failure; backoff ${delay}s"
  sleep "$delay"
done
exit 1
