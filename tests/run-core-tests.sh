#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
JAR=${WRIGGLE_CORE_JAR:-$(mktemp --suffix=.jar)}
trap 'if [[ -z "${WRIGGLE_CORE_JAR:-}" ]]; then rm -f "$JAR"; fi' EXIT
kotlinc app/src/main/java/com/wriggleblast/game/{Engine,Lan,TacticalBot,HarborDiscovery,FlightPhysics,TouchRoles,LanMotion,DragShot,ArcadeMotion,StudioRules}.kt tests/CoreTest.kt tests/TacticalBot025.kt tests/TacticalBot027.kt tests/Difficulty028.kt tests/StudioCatalogAudit.kt tools/recovery031/Pacing031.kt -include-runtime -d "$JAR"
java -cp "$JAR" com.wriggleblast.game.CoreTestKt
