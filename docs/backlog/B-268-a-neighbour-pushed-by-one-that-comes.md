---
id: B-268
title: "A neighbour pushed by one that comes or leaves goes to its place in one frame"
status: open
priority: P2
size: M
stage: stage-8-morph
blocked_by: [B-263]
---

# B-268 — A neighbour pushed by one that comes or leaves goes to its place in one frame

Found while doing [B-263](B-263-a-neighbour-the-layout-moves.md), 2026-12-25. In a joined row a body appears between two others by a `MutantAppear`, or leaves by it. The one after
it is laid out at its new place at once. In a row of 80, 70 and 80 dp, 4 dp apart, its far end goes 74 px in one frame, both ways. The row is two pieces for the
first 17 frames as the middle one comes, at 60 Hz. As it leaves, it is two pieces for its last 12 frames, then the last body leaps to the first and joins it 3 frames later.

- **Why.** B-263 carries those joined to a body that begins a turn. One that buds ([B-237](B-237-bodies-bud-and-return.md)) has no turn, and the
  layout gives its room whole in its first frame and takes it whole after its last.
- **The decision.** A body that buds in or goes back carries those joined to its neighbour as a turn does, by the curve and over the time of the bud, so that
  the room it takes opens as it grows. One that comes or goes at once, with no `MutantAppear`, carries nobody: the application asked for a cut.
- To settle when it is taken: how those after it begin to close as it goes, since the layout keeps its room until it has gone.
- Rejected: carrying in every change of the layout, which would run after a scroll and a drag.

- AC:
  - in a row of three the middle one buds in and goes back, and the last neither leaps nor parts, both ways and turned half-way
  - a body added or removed without a `MutantAppear` moves the others at once, as now
  - the row is in the continuity gate with no cut
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantMorphGroup.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MorphTurn.kt`
