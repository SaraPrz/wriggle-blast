# Harbor Showdown — v0.3.0
- Four original layered vector artwork assets (harbor scene, two captains/boats, independent rotating cannon), rendered into cached bitmaps. Illustrated menu and player portraits, power-up symbols. These are native art assets, not the generated concept screenshot.
- Best-of-three match flow, score, round transitions and synced countdowns for CPU, local and LAN games.
- Tactical AI from 0.2.1, three difficulties.
- Two-thumb aim/power control with optional vertical drag; touch aiming accounts for projectile gravity.
- Local UDP discovery on port 28572 and TCP match on 28571; manual IP remains available if broadcast is blocked.
- Wire protocol 3; both phones must run this release. No external servers.
- JVM tests cover discovery and best-of-three in addition to prior AI, physics and networking tests.

This is still a preview. Device gameplay, rendering and multiplayer latency have not been independently playtested. The visual assets are custom vector illustrations rather than the AI-generated concept painting. More characters, music, weapons and animation frames remain out of scope. Debug signing may vary between releases. V1 and main branch remain unchanged.
