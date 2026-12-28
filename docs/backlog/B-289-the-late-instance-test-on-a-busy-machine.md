---
id: B-289
title: "LateInstanceTest passes on a machine with no core to spare"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-289 — LateInstanceTest passes on a machine with no core to spare

`LateInstanceTest` failed in both of the last two publications whose check ran to its end, in another case each: "focus given and taken builds two bodies" and "a size that goes and comes back" at 0 late, a body
built in the frame, one or two frames after a change. On the M1 the gate has never failed by it, but with 24 threads kept busy beside it one film in fifty does, 450 to 1000 ms in. It held up
publications until those stopped running the gate, on 2026-12-28; what is left is a gate that may fail on a busy Mac.

- **Tried, and not it**: a build is done before it has told the frame's thread, and a film waits for the first alone. Waiting for the second as well left 3 failures in 120.
- **To find first**: which frame is built in the frame: the new instance's first, which came for a tick its body had passed (`inTime`, twice at most), or the next tick's. If the first, a phone's browser can meet it
  too, and it is the kit's and not the test's.
- AC: 200 films with every core busy, none with a body built in the frame.
- Anchors: `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/Film.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`
