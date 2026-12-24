---
id: B-255
title: "A body moved far by an offset goes on living"
status: open
priority: P1
size: S
stage: stage-7-smooth
blocked_by: [B-87]
---

# B-255 — A body moved far by an offset goes on living

A body whose layout modifiers move it, all of them together, further than its own size and 64 dp stops: no tick of the boil, its last
picture for good, in full view. Read in [B-232](B-232-the-life-of-a-neck.md)'s tests, on `main` and without a group: a body
of 90 dp under `absoluteOffset(120.dp)` and `offset { 98 }` boils, and at 99 it draws nothing in 3 s. A plain drag gets there.
[B-168](B-168-look-and-motion-pass.md) saw it and left it to no item.

- **Why.** [B-87](B-87-ticks-on-the-one-thread.md)'s `standing` asks whether a body meets every box it is laid out in, and each
  layout modifier is such a box, of the body's own size. One that misses a box is taken for scrolled out of it, whether
  that box clips or not.
- **The decision.** A box counts only if it clips. What of a body its clips leave is `localBoundingBoxOf(clipBounds = true)`,
  which `MutantMorphGroup` asks already to tell two bodies parted by a clip. A body in the window that nothing clips is shown.
- Rejected: a wider reach than 64 dp: it moves the distance and keeps the fault.
- In a group it shows worse: a neck torn as the finger passes that distance leaves its half of the strand standing on the
  body that stopped.

- AC:
  - a body moved by `Modifier.offset`, by two of them and by a layer, 100 to 1 000 dp inside the window, ticks as one at rest
  - a body scrolled out of a column, a pager or a lazy list still builds no tick (B-87's tests as they are)
  - a pair in a group torn by a drag of 300 dp has no strand left 300 ms later
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyView.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`
