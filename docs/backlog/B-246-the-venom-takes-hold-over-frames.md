---
id: B-246
title: "The venom takes hold and lets go over frames, not in one"
status: open
priority: P1
size: M
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-246 — The venom takes hold and lets go over frames, not in one

[B-228](B-228-the-continuity-gate.md)'s gate found it: a selection flowing from one item to another (segmented button, menu,
drawer) moves smoothly but for two frames, at 60 and at 120 Hz alike. About 160 ms in, the lash that reaches the new item
becomes a neck of its full width at once, 26–27 px of ink in one frame; about 435 ms in, what is left on the old item is let go at
once, 21 px. Turned back, the first is crossed again; turned
back in that very frame, the neck shows for one frame and is gone.

- **The decision.** Both are the engine's own thresholds (`gen/Transitions.kt`: a lash becomes a neck past `pa`, and the old mass goes past `pd`), so this is a departure
  (D20) with its `asDesigned` switch: the neck swells from the lash's width, and the old mass thins to nothing, each over about 80
  ms (designed here, D15) on every frame. The times and the shapes before and after stay the engine's.
- It is next to [B-233](B-233-mutant-morph-group.md)'s group, whose bodies join and part without a threshold: if that lands first, the
  venom may take it instead.
- Rejected: moving the thresholds nearer; the step only comes at another moment.

- AC:
  - the gate's three `B-246` lines are gone and it is green, turned back at any frame too
  - a golden of the venom at rest, before the take-hold and after the let-go does not move
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/VenomRun.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Transitions.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/Movements.kt`
