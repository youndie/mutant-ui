---
id: B-226
title: "A screen composed for the first time holds the bar"
status: wip
priority: P1
size: M
stage: stage-7-smooth
blocked_by: [B-219]
---

# B-226 — A screen composed for the first time holds the bar

What [B-151](B-151-a-real-screen-under-a-finger.md) left: on the Pixel 6a in Chrome every return to a tab is within one
lost frame, and a tab's first visit is a frame of 66–100 ms, Compose composing, laying out and drawing a whole screen at
once. The owner chose the kit's own means over a Demo that composes itself across frames. Since then the kit has a means
of its own: `MutantScreen` (B-180) shows mosaics for the first 213 ms and the content only on the third step.

- **The decision to test.** The content is composed under the mosaics it is hidden by, not all in the first frame. The
  steps' 213 ms hold 12 frames at 60 Hz. The mosaics are laid over the bodies' slots, which are not known before layout, so
  the first frames need a picture without them: the page's ground, or the slots of the visit before.
- To read first: whether the runtime this Compose ships gives a composition that can be paused and applied later, as lazy
  lists use for prefetch, as a public API.
- Rejected: composing every screen ahead at the start, which moves the same 100 ms to the page's load and holds every
  screen in memory.

- AC: on the Pixel 6a in Chrome a tab's first visit has no interval over 3 T and a return is no worse than today; the
  content is whole at the third step; the Demo's code is not changed.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantAppear.kt`,
  `scripts/demo-touch-bench.mjs`

## Iteration 1, 2026-12-29: what a first visit is made of

**What was to be read first: yes.** This Compose (1.13) composes in pieces by a public way, `SubcomposeLayoutState.createPausedPrecomposition`: `resume` until a deadline, a frame at a time, then `apply`, then `premeasure`.

**The frame**, the demo's tabs in headless Chrome on the M1, each visited for the first time, then again (`logs/b-226/`). A first visit's longest interval is 50 to 86 ms, a return's 19. A visit's two long frames are 36 ms of work:

| | ms |
|---|---|
| composing | some 16 |
| words set, in the measuring | 10 |
| the changes applied | 5 |
| the rest of the layout | 3 |

- **So pausing takes away less than half.** Composing is cut in pieces by it; the words are set where the screen is measured, in one piece, and with the rest of the layout and the applying they stay in one frame, some 18 ms here and three to four times that on the phone. To hold 3 T there the words have to
  be set ahead too.
- **What it would cost to be taken**: a `SubcomposeLayout` cannot be asked for its intrinsic size, so a `MutantScreen` in a row of `IntrinsicSize` would throw where it does not now. And what the first frames show, before the bodies' places are known, is still to be settled: the page's ground, or the places of the visit before.

**GPU programs in a first visit.** Once, the settings' first frame took 252 ms, all of it Skia's flush: the programs for a rectangle and a path under a circular clip, a radio's and a switch's, on a Mac that had not compiled them before. They are linked as the page loads now. On a Mac that has, there is nothing to tell between the two builds,
and in three rounds in turn nothing is told. The demo's gestures still link seven more, all small: an image under a box round at one corner and under one of unequal corners, a path under two and three clips at once, an image under a mask, a circle under a box round at two corners and a circle alone.

- [ ] on the Pixel 6a in Chrome a tab's first visit has no interval over 3 T
