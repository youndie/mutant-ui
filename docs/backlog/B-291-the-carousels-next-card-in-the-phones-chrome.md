---
id: B-291
title: "The carousel's next card in the phone's Chrome"
status: dropped
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-291 — The carousel's next card in the phone's Chrome

Read in the first run of the Pixel 6a's Chrome whose blank page holds ([B-280](B-280-the-blank-page-wakes-the-collector.md)), 11 visits, 2026-12-28; two more runs follow it, and the numbers here are to be
set right by all three. The bar is 2 % of intervals missed. **A carousel misses 4.4 %.**

| | missed | the page's thread, ms a frame, p50 / p95 |
|---|---|---|
| forth | 53 of 601 | 20.3 / 25.9 |
| back | 12 of 763 | 14.3 / 21.8 |

- **One way costs more than the other.** Forth, half the frames are over a frame's time already; 29 of the 53 lie in the first 200 ms, under the finger. Going forth brings a card in that was not on the screen; going
  back, one that was.
- **Not the same as natively.** There one frame was heavy, the one the current card changes in, and [B-286](B-286-the-carousel-goes-to-its-next-card.md) is about that. Its change is to be read here first: it also spares a
  moving body a second build of its tick.
- **To find first**: a profile of a drag forth on the phone: the card being composed, the bodies built between frames taking the thread from them, or the drawing.

- AC: in the Pixel 6a's Chrome, three runs, `Carousel` held; no golden moved.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantCarousel.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`

**By all the runs**, 2026-12-29: forth 5.1 % and back 1.3 over the evening's three, in two of which the page's thread was a third to twice as slow as in the other. Then the carousel missed 0.22 %, so the kind is **held** in the matrix ([B-280](B-280-the-blank-page-wakes-the-collector.md)). What is
left here is the slower level the phone is at for whole runs ([B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)): the item is done when the kind is held there too.

**Dropped**, 2026-12-29: the slower level is a hot phone, its clocks at a third ([B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)), and on a cool one the kind is held in three runs. What would make it cheaper on both is
asked by [B-223](B-223-a-hot-and-a-pouring-body-by-the-shader.md) and [B-234](B-234-the-joined-body-by-the-shader.md).
