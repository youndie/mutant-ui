---
id: B-268
title: "A neighbour pushed by one that comes or leaves goes to its place in one frame"
status: done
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

## Result (2026-12-25)

What the layout moves the row by to make room for a budding body is that body's room. Each body of the row stands off its slot, words and all, by what is still
to open: by its share of the room times (1 − way)², the curve the budding body's own box goes by. So it is tied to the way and not to a time, and coming,
going and turning back half-way are one formula. The layout keeps the room until the body has gone, so its going closes what its coming opened.

- **Seen.** `PushedByBudTest` films a row of three from the left, the middle and the right, turned at four moments, by paths and as the browser draws: 527 leaps
  and partings before, none now. Also with another spacing and another width, in a column, with two that come together or one by one, and under the pause.
- **The row is held all the way**: while the new body is still in its neighbour, that neighbour's own neck holds the next one, and it is handed over in the first
  tenth of the way. Going back it is the reverse.
- **What moves them all is not run after**, a scroll in the same frame included. A body added or removed without a `MutantAppear` moves the others at once. So does
  the going of one whose coming moved nobody, but there the rest is carried over 330 ms from the frame it has gone, as for a body taken out half-way.
- Numbers the design does not state: the tenth of the way in which the hold is handed over (`HANDED`), by the eye and by the test.
- **Left out**: where two come at once, one out of the body on the left and one out of the one on the right, the row parts between them until they meet:
  [B-269](B-269-two-that-bud-from-both-sides.md). A body still on its way is not pushed by another that sets out later (both done in B-269). One that tunes in, with no neighbour in reach, still
  moves the others at once. What a frame costs on the way was not measured.

Tests: `PushedByBudTest`; the row is in the continuity gate, with no cut. Twenty-one faults put in by hand: seventeen were caught at once. Of the four that went through
three were lines that did nothing, now gone, and one asked for a test, which catches it. No golden moved. Not looked at in a real browser or on a phone.
