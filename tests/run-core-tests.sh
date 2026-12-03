#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
JAR=$(mktemp --suffix=.jar)
trap 'rm -f "$JAR"' EXIT
kotlinc app/src/main/java/com/wriggleblast/game/{Engine,Lan,TacticalBot,HarborDiscovery,FlightPhysics,TouchRoles,LanMotion,DragShot,ArcadeMotion,StudioRules}.kt tests/CoreTest.kt tests/TacticalBot025.kt tests/TacticalBot027.kt tests/Difficulty028.kt -include-runtime -d "$JAR"
java -jar "$JAR"
