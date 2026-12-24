---
id: B-263
title: "A neighbour the layout moves goes to its place in one frame"
status: open
priority: P2
size: M
stage: stage-8-morph
blocked_by: [B-256]
---

# B-263 — A neighbour the layout moves goes to its place in one frame

Two bodies stand joined in a row, and the first takes a longer word. Its shape runs to the new width over 330 ms
([B-236](B-236-one-body-becomes-another.md)), but the row lays the second out at its new place at once: it leaps there, and the gap to the
picture of the first is wider than a neck reaches. With buttons of 70 to 130 dp and 90, 4 dp apart, they are two pieces for the first 14
frames of the way at 60 Hz and one after; on the way back they stay one.

- **Why.** A turn is of the body that changes. One that only moves has no change to run: B-225 runs a size, B-236 a key.
- **The decision.** In a `MutantMorphGroup` a body whose place in the group changes in the frame in which a neighbour it is joined to
  starts a turn takes the difference as a leap of its own, by the same 330 ms curve, so that the gap between the two stays what the layout
  gives. Its content goes with it; its touch target is at the new place at once, as a key's is.
- To settle when it is taken: whether a body two away, joined through the second, goes along (it must, or the cut only moves down the row).
- Rejected: asking the application to animate the layout, which would lay the row out in every frame; `animateItem`-like modifiers of the
  toolkit, which move the slot and not the picture by the group's clock.

- AC:
  - in a row of three joined bodies the first becomes wider and narrower, and no body leaps or parts, both ways and turned half-way
  - a body moved with nobody turning goes to its place as now: a scroll or a drag is not run after
  - the row is in the continuity gate with no cut
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MorphTurn.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantMorphGroup.kt`
