---
id: B-255
title: "A body moved far by an offset goes on living"
status: done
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

## Result (2026-12-24)

- **Most of it had gone with [B-237](B-237-bodies-bud-and-return.md).** It gave the check its clip: a body that missed a box counts as
  hidden only if some clip leaves nothing of it. Bodies moved 100, 300 and 960 dp by an `offset`, by two and by a layer tick as one at rest on `main`
  too; with B-87's own rule put back three tests here fail and so does B-237's.
- **What was left: the clip and the missed box were not asked to be the same.** A body moved out of its own boxes and standing just past a
  clip's edge, its drips in reach of it, drew no tick: 0 in 2 s, 10 dp over the edge. Its box misses the `offset`'s, which clips nothing, and the clip it only
  stands near leaves nothing of the box. Now a missed box counts if it is the one that clips the body away: something is left inside it, nothing past it.
- A pair in a group, torn by a drag of 300 dp, is 320 ms later what it is outside a group, and both bodies tick on.
- **Not covered:** a body that one clip barely cuts off and another box, further out, hides for good ticks unseen. It costs a tick's work and shows nothing.
- **Found on the way, not taken:** the window's root is as large as what is laid out in it, so a small root moved by its own offset counts as off the
  window and draws nothing. → [B-262](B-262-a-small-root-moved-in-its-window.md)
- Tests: `OffScreenTicksTest`, `MorphGroupTest`. Faults put in by hand: B-87's rule, B-237's rule, no box hiding anything, the missed box not asked what is
  left inside it; all four caught.
