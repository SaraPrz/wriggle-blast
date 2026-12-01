# Wriggle Blast V2 — Harbor alpha

First playable redesign iteration. The V1 release and main branch remain unchanged.

## What's in this preview
- Original layered harbor vector scenery, animated waves, distinct Coco and Finley boat characters, cached beveled gems, projectile trails, burst particles and themed HUD/menu.
- Full-width touch controls on one-player/one-device-per-player modes, independent halves in local 2P, quicker initial charge, local aiming preview, smooth boat acceleration.
- Ceiling pressure, ammo selected from available colors, three shared-inventory special powers: bomb, rival tide, repair/drain.
- Optional basic synthesized tone feedback. No finished music or professional sound assets.
- Host/join still uses manual IP. Both devices must use this V2 version because the wire format changed.

The approved concept artwork is a visual target, not a shipped screenshot. This preview uses independently drawn live vector assets and is not yet a match for the concept's illustration detail. No character selection, discovery/lobby, multi-round tournament, or advanced weapons in this iteration. Device performance, touch comfort and two-phone LAN must still be tested.

## Build
The alpha workflow runs JVM core checks and compiles a separate Android debug APK (application ID com.wriggleblast.game.v2preview), then verifies its signature and publishes a prerelease. It can coexist with V1. Debug signing keys may vary between CI builds; uninstall a previous V2 alpha if Android reports a conflicting signature.

