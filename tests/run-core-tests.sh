#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
JAR=$(mktemp --suffix=.jar)
trap 'rm -f "$JAR"' EXIT
kotlinc app/src/main/java/com/wriggleblast/game/{Engine,Lan,TacticalBot,HarborDiscovery,FlightPhysics,TouchRoles,LanMotion,DragShot}.kt tests/CoreTest.kt -include-runtime -d "$JAR"
java -jar "$JAR"
