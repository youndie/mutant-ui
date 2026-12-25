---
id: B-269
title: "Two that bud at once from both sides part the row until they meet"
status: done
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

## Result (2026-12-25)

A joined row stays one piece while two bodies come into it, one from each side, and while they go back.

- **The hold is lent along the chain.** What each body between the two has let go of its hold is lent to their own neck, and the least of it counts. The bodies between may be several, each
  joined to the next where they are laid out.
- **That was not enough.** The two new ones were still up to 35 dp apart half-way, and a neck tears at 25.6. The room of each opened under the other: a body on its way stood where its slot is with
  both rooms open, while the body it came out of stood where it was with both shut. Now a body that sets out is pushed by the rooms of the others on their way, as any other of the row is. B-268
  had left this out for one that sets out later; that is done with it.
- **One that comes while another is on its way** now finds its neighbour by the slots. By the pictures the neighbour lay over it, so it found none, tuned in instead, and moved the others at once.
- **Seen.** `PushedByBudTest` films the pair together, 3, 10 and 30 frames apart in either order, turned back at the 5th and the 12th frame, and with one of them turning alone, by paths and as the
  browser draws. Of the row of 50, 40, 40 and 80 dp every frame is one piece and nothing leaps; before, together alone it was in two in 14 frames.
- **Left**: in rows of other widths a strand is a pixel thin at the one frame in which the hold is handed over, and may be lost for it between two columns. It is what B-268 has with one body, and the
  test of those widths excuses one frame alone, as its test does.
- No number is new.

Tests: `PushedByBudTest`; the row is in the continuity gate, with no cut. Fifteen faults put in by hand: nine were caught at once. Of the six that went through two were lines that did nothing, now
gone, and one asked for a wider row in the test, which catches it. Three stay. Two are which of two links counts where both are handed over within two frames of each other, and the look at whether a link of the
chain has torn; both are the rule as it is meant, and no row here tells them apart. The third is the place in what the drawing is remembered by: a frame's time alone would do in these films.
No golden moved. Not looked at in a real browser or on a phone.
