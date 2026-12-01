# Wriggle Blast — native Android prototype v0.1

An original landscape competitive artillery/color-matching game inspired by classic boat-based puzzle duels. Kotlin, Android Canvas, no external artwork, cloud services or game engine dependencies.

## Install

Download the APK from [Releases](https://github.com/SaraPrz/wriggle-blast/releases) once the build containing the complete Kotlin source has succeeded. These are experimental debug builds; device installation and two-phone LAN testing remain pending. Older preliminary configuration-only builds, if present, are not playable.

## Build locally

JDK 17, Android SDK Platform 35, Gradle 8.9, Android Gradle Plugin 8.7.3. Run `gradle :app:assembleDebug` to produce `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds and verifies the APK signature and publishes preview releases.

## Play

- VS CPU: player one against a basic AI.
- Same device: each player controls their own half; multi-pointer input is implemented.
- Host LAN / Join LAN: connect two devices to the same Wi-Fi or hotspot. On the host, select Host LAN; note its local IPv4 address. On the other phone select Join LAN and enter that address. TCP port 28571 must be reachable; some guest networks isolate clients. No internet connection is necessary at runtime. Use trusted local networks only; this prototype does not authenticate or encrypt connections.
- Drag within your arena to aim; left/right buttons move. Hold FIRE to charge and release to shoot. Catch falling crates and tap BOMB to use them.
- Matching hits destroy connected blocks; mismatches repaint nearby blocks (enemy mismatches make gray blocks). Unsupported blocks fall. The central gate opens and closes periodically; shoot through it to hit an opposing boat. Missed shots and falling debris raise water. Each player starts with two lives. Empty boards refill.
- For a new LAN match, both players return to menu and host/join again.

## Architecture and tests

- Engine.kt: fixed-step simulation, grid adjacency, projectiles, collisions, water, damage, AI and binary snapshot codec.
- Lan.kt: authoritative host, TCP peer exchange at approximately 25 Hz; guest sends control state, host returns full game state. Manual IP only.
- MainActivity.kt: landscape Android Canvas rendering, native menu, multi-touch controls.
- tests/: nine executable JVM checks, including a real two-socket TCP loopback exchange. Run `bash tests/run-core-tests.sh` with Kotlin CLI and Java installed.

## Prototype limitations

Android device installation, actual two-phone LAN, frame rate and touch ergonomics remain untested. Loopback is not a substitute for phone testing. No automatic NSD discovery, matchmaking, reconnect, lobby, synchronized pre-round countdown, encryption, guest prediction/interpolation or full round series. Basic AI, one arena, simple procedural artwork, one special bomb weapon. No audio or vibration yet. Uses custom Android Canvas rather than Jetpack Compose. This is a prototype, not a finished commercial game.
