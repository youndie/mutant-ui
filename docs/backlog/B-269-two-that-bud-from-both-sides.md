---
id: B-269
title: "Two that bud at once from both sides part the row until they meet"
status: open
priority: P3
size: S
stage: stage-8-morph
blocked_by: [B-268]
---

# B-269 — Two that bud at once from both sides part the row until they meet

Found while doing [B-268](B-268-a-neighbour-pushed-by-one-that-comes.md), 2026-12-25. In a joined row of a body of 50 dp and one of 80 two more, of 40 dp each, come between them in one
frame by a `MutantAppear`. One comes out of the left body and one out of the right, as each takes the nearest. Nothing leaps, but the row is two pieces in frames 4 to 16 at 60 Hz, and
again for a few frames as they go back.

- **Why.** B-268 has the neighbour's own neck hold the next body until the new one does. Here neither of the two new ones reaches the other's side, and the gap between them is wider
  than a neck reaches until they are nearly home.
- **The decision.** What a budding body has let go of its hold is lent along the whole chain between the two bodies that were joined before, not only to the pair around one new body.
- Rejected: having both come out of the same neighbour, which moves the parting to the other side of the row.

- AC:
  - two that bud at once between two joined bodies never part them, both ways and one by one
  - the partings `PushedByBudTest` leaves out for these two are held by it
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantMorphGroup.kt`
