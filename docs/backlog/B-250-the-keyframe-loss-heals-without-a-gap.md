---
id: B-250
title: "The keyframe loss heals without a frame of empty rows"
status: open
priority: P1
size: S
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-250 — The keyframe loss heals without a frame of empty rows

[B-228](B-228-the-continuity-gate.md)'s gate found it: as the loss recovers from the top, the rows it gives up stand empty for one
frame before the bodies show in them. `MoshScene.drawUnder` moves the band's edge while it draws; the band's picture is cut
at the new edge in that very frame, while the bodies, already recorded, still cut themselves at the old one.

- **The decision.** The band's step is taken before anything draws, from the clock's frame, and its picture and the bodies read the
  same edge. The start of the loss goes the same way.
- Rejected: drawing the band a frame behind: it hides the gap and keeps two sources of one edge.

- AC:
  - no frame of the recovery shows ground where the frame before had the band and the frame after has a body; the gate's
    `B-250` line is gone; fails on the code before
  - `restTimeMs` steps, the plan and the goldens do not move; no body is drawn more often than now
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantKeyframeLoss.kt`
