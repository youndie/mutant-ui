---
id: B-263
title: "A neighbour the layout moves goes to its place in one frame"
status: done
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

## Result (2026-12-25)

When a body of a group begins a turn, all that are joined to it, each to the next, are taken together, before a neck is looked at. What the
layout moved each of them by, but for what moved them all, is a carry: the whole body, words and all, stands off its slot by it, and it runs
out by the turn's own curve. So a body two away goes along, in a row and in a column.

- **Seen.** `NeighbourMovedTest` turns a row of three at four moments, by size and by key, from the left and from the right, by paths and as the browser
  draws: 232 leaps and partings in its frames before, none now.
- **What moves them all is not run after**: a scroll or a parent that moves in the same frame moves the pictures at once. Nor is a body moved with nobody
  turning, nor one too far for a neck. Under reduce motion each is at its place at once.
- **Found on the way**: a frame draws joined bodies in an order that changes from run to run, and a body that went over to the instance of its new size
  showed its mosaic some 6 dp off if a neighbour was drawn before it. What a body is drawn from is now settled by whoever asks first in the frame, and
  all of them see the same. Before, the row differed between runs of the same code; now eight runs are the same to the pixel.
- **What a frame costs**, on the M1, three joined bodies on the way, medians of 880 frames: 4.30 and 4.32 ms, 3.94 before, by paths;
  4.27 and 4.30, 4.01 before, in the browser's way. The two that stood are now drawn on their way too.
- Numbers the design does not state: none new. The curve and its 330 ms are the turn's (B-236).
- **Left out**: bodies pushed by one that comes out of a neighbour or goes back into it still leap, 74 px in one frame in a row of three. That is
  [B-268](B-268-a-neighbour-pushed-by-one-that-comes.md).

Tests: `NeighbourMovedTest`; the row is in the continuity gate, with no cut. Fifteen faults put in by hand: ten were caught at once, four went
through and one did not compile; with the tests they asked for all fifteen are caught. No golden moved. Not looked at in a real browser or on a phone.
