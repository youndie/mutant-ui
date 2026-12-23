---
id: B-226
title: "A screen composed for the first time holds the bar"
status: open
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
