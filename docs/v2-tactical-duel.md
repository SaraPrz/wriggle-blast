# Tactical Duel preview — 0.2.1

This iteration focuses on gameplay feel and a non-cheating AI opponent. The CPU forecasts candidate shots with the same discrete ballistic rules as the live engine, scores matching clusters and attacks, reacts to hazards and crates, uses special inventory, and telegraphs its shots by rotating and charging. Easy, Normal and Hard differ in reaction intervals and aim error. AI planning uses current observations and does not guarantee future collisions.

The human player can hold FIRE and slide horizontally to aim while moving with the other thumb. An actual collision-aware forecast replaces the illustrative trajectory. The new sound system synthesizes distinct WAV effects locally and uses SoundPool. More impact feedback and harbor details are included.

Four additional core tests cover trajectory agreement, shot selection, dodging/collecting and charging/repair. CI runs all checks before building and publishing a preview APK.

Limitations: no device playtest or subjective balance validation yet. Existing vector art is still not at the approved illustrated concept's detail level. No finished music, new character artwork/selection, tournament flow or automatic LAN discovery. No protocol change from Harbor Alpha. The main branch and V1 release are unchanged. V2 debug signing can differ between GitHub runs, so uninstall the old V2 if installation reports signature mismatch.
