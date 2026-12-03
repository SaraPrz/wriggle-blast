# v0.28 physical playtest questionnaire

Use only the verified published integrated v0.28 APK. Rate 1 (poor) to 5 (excellent); use N/T when not tested. Previous physical session selected Hard, audio style unknown, match not completed. Record exact device, Android version, mode and difficulty, saved audio style, event choices, SFX and music volume, selected captain, actual match duration and completion.

| Feature | v0.27 | v0.28 |
|---|---:|---|
| Overall enjoyment | 3 | |
| Similarity to Worms Blast | 4 | |
| Match rhythm | 4 | |
| Opponent interference | 3 | |
| Easy balance | 4 | |
| Medium balance | 4 | |
| Medium hittability | 3 | |
| Distinct difficulty levels | no numeric rating | |
| Item understanding | 2 | |
| Activation visibility | 1 | |
| Timer visibility | 2 | |
| Mine | 1 | |
| Freeze | 1 | |
| Shield | 2 | |
| Turbo | 2 | |
| Reverse | 3 | |
| Piranha | 4 | |
| Bomb / Tide | 4 each | |
| Laser | 4 | |
| Heal / Pump | 4 each | |
| Projectile feel | 2 | |
| Mine animation | 1 | |
| Piranha animation | 2 | |
| Shotgun visual effect | 2 | |
| Mystery crate appearance / reveal | 2 each | |
| Item Lab | 2 | |
| Water visibility | 5 | |
| Water rules | 4 | |
| Water appearance / transparency / fish | 3 each | |
| Inventory / controls / performance | 4 each | |
| Opponent inventory | new | |
| Board composition / variety / gallery | 3 each | |
| Block appearance / destruction / shattering / falling | 2 each | |
| Overall SFX | 2 | |
| Gate and important item sounds | 1 each | |
| Music playback | 4 | |
| Music selection | 2 | |

## Targeted checks

- Practice Item Lab Mine: activate, watch fall and splash, target contacts once, HP stays 100 during 1.75s fuse, within radius 100→74 HP on explosion; avoid radius and test Shield in local duel, untriggered expiry and water changes. Record sound candidate and whether deployment, splash, fuse and explosion are distinct.
- Freeze: rival stops movement, aim, fire and utilities for 3s; ceiling/water/projectiles continue; thaw requires fresh touch. Reverse and Freeze cannot chain during effect or 8s immunity. Test with both aim and movement held and Shield active; Shield does not prevent status, damage invulnerability does prevent Freeze activation.
- Turbo during reload, 1.6x/5.5s, visible glow and timer. Shield two hits/11s and distinct absorption, break and expiry. Piranha warning, evade by moving away. Check no spent charges for rejected commands.
- Gate above higher water; use Tide and Pump in local duel; note no passage underwater, visible and physical geometry agree. Separate block fall groups never exceed +8 each, own splash +4, Tide up to +35 rival, Pump down 22 own, heavy +2; record concurrent sources if unexpected.
- Aiming and movement together, cancel and release, cannon and Bomb smoothness, impact position, straight weapons. Watch group destruction, falling intact tiles, water entry, player/CPU inventory and armed icons. All 12 item guide entries should be readable.
- Audio Settings → Sound Lab: choose event, listen to A and B at same volume, save your preferred candidate. Test gate open/close/relocate, mine explosion, Freeze/thaw, Piranha bite, Turbo, Shield, Laser/Shotgun and small/large match. Record preferred IDs and whether they are audible during music and concurrent gameplay. TRACE shows delivery diagnostics, not acoustic quality proof.
- Music: preview, pause, save, return to menu/game, check playback after pause/resume and audio focus loss. 
- Play at least one full Easy, Medium, and Hard match where possible. Record duration, completed rounds, direct-hit opportunities, useful items and enjoyment. Both LAN devices must run protocol 25; verify inventory, item events exactly once, pause, freeze and thaw on both devices.

Open issues: physical Android render quality, actual frame pacing, multitouch, physical SFX and LAN require real device testing; CI verifies source, engine, package and signature, not enjoyment.
