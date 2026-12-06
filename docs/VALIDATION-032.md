# v0.32 validation

## Gate

The locally reproduced rendering discrepancy is a time mismatch. A shot interpolated from an earlier snapshot can appear inside the aperture drawn for a later tick. The production renderer now uses the authoritative shot pose near the divider in local and guest play, and trail samples stop at that boundary. The shutter also returns a resting Dynamite charge to its last entry side, including after a charge has traversed to the other arena and returned. Shot ownership and original launch X remain the same.

The original physical report of a CPU projectile passing while an equivalent player shot was blocked remains unreproduced. [The authoritative trace](evidence032/gate-trace.txt) includes real CPU and drag-produced release parameters. Both shots crossed the aperture at 10.048 s from a 9.94 s release (mirrored Y within 0.001 units). From a 10.36 s release, both hit the closed shutter at 10.438 s, at X 486 and X 514. Additional drag releases at 9.94, 10.03, 10.12, 10.26, 10.40 and 10.43 s exercised fixed water and a 30-unit pending water surge. Existing tests retain coverage of straight weapons, rebound, moving shutter, high arcs, immutable punishment ownership, water rules and 4,320 actual launch commands.

## Core and pacing

- 142 JVM regression tests passed locally, including 840 trajectory scenarios with maximum reported error 0.0 game units. Ten Android foreground parser tests passed.
- Compared 12 fixed seeds per difficulty, with a 1,800-second observation cap. Build 117 and v0.32 completed 36/36. The retained Meteor pattern puts a flank first so the marked center lane has a longer escape window. The bot checks whether Meteor has a water landing lane. Easy stops pressing low-HP opponents with direct shots and avoids spending Tide when the rival is close to the flooding threshold. Hard keeps its quicker turn and gives the aimed shot more variation. The longer Easy and Hard medians and lower Hard win count need physical follow-up.

| Difficulty | Median seconds, 117 → 032 | P90 seconds, 117 → 032 | Scripted player wins |
| --- | ---: | ---: | ---: |
| Easy | 763.85 → 796.88 | 1161.63 → 1061.33 | 8 → 9 |
| Normal | 547.26 → 511.03 | 785.60 → 689.28 | 1 → 1 |
| Hard | 407.94 → 443.50 | 515.22 → 537.03 | 2 → 1 |

[Benchmark output](evidence032/pacing-summary.txt)

## Android and release

Local APK checks use the same release Gradle tasks and the Build 117 audio resources for controlled comparisons. The local emulator uses a temporary test signer. The integrated GitHub workflow remains responsible for recreating the audio inputs, enforcing the permanent signer, running the Build 117 signed upgrade check and publishing the prerelease only after all steps pass.

Physical artwork, sound, touch, enjoyment, LAN and device performance ratings are pending.

### Local Android captures

Both Practice screenshots are 1280 × 720, with the same Practice board and software-rendered Android emulator. Both captures use Pip and Boo in the same starting positions.

- [Build 117 Practice](evidence032/build117-practice.png) and [v0.32 Practice](evidence032/v032-practice.png)
- [v0.32 Meteor warning](evidence032/v032-meteor-warning.png), [Piranha swim](evidence032/v032-piranha.png) and [Gate trace dialog](evidence032/v032-gate-trace.png)

In an eight-second Practice window on the same Android 35 software renderer, Android reported 121 → 155 frames, median frame duration 129 → 101 ms and P95 150 → 150 ms. Android marked 100% → 94.2% of frames janky on this host. These measurements describe the emulator. Native-device frame pacing, per-frame allocations and touch latency remain unmeasured. The renderer avoids copying up to two projectile objects every simulation tick.

The assembled local APK's 697 named raw audio resources matched Build 117 by SHA-256. Emulator interactions verified an in-place upgrade using a temporary local signer, Foley preview and explicit save, persistent choices and software dispatch, plus music preview, pause and persistence. Separate gameplay replay verified ordinary CPU/Practice launch, Dynamite, Meteor, point-blank rebound, Gate cycle, closure trace and copy, Guitar, Piranha and sinking. Physical speaker output and sound quality are pending.
