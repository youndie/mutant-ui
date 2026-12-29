---
id: B-290
title: "A pressed card in the phone's Chrome"
status: dropped
priority: P2
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-290 — A pressed card in the phone's Chrome

Read in the first run of the Pixel 6a's Chrome whose blank page holds ([B-280](B-280-the-blank-page-wakes-the-collector.md)), 11 visits, 2026-12-28; two more runs follow it, and the numbers here are to be
set right by all three. The bar is 2 % of intervals missed. **A press and its release miss 7 %**, more than any other kind.

| | missed | the page's thread, ms a frame, p50 / p95 |
|---|---|---|
| a card | 152 of 667 | 16.4 / 29.0 |
| a button | 9 of 751 | 10.7 / 22.2 |
| a list item | 0 of 781 | 4.3 / 14.3 |

- **It is a card's, and it is work**: in each of the 152 the page's own thread took more than a frame. They lie evenly over the first 400 ms, the press and the cooling, and stop there.
- **The first press of a page** has a frame of 66 ms, where 3 T is 50.
- **What is expected to help**: [B-223](B-223-a-hot-and-a-pouring-body-by-the-shader.md). A hot body is built and stroked by paths on that thread at every hot tick, and a card is the largest body pressed. That item asks a press
  only to be no worse than it was; this one asks it to hold.
- **To find first**: a profile of a card's press on the phone: how much is the field, how much the contour and Skia's stroke, and what the frames between two hot ticks do. And, apart from it, what the first press
  waits for.
- Rejected: a smaller tremble or fewer hot ticks for a large body: that is a simpler picture.

- AC: in the Pixel 6a's Chrome, three runs, `PressAndRelease` held, the first press within 3 T; no golden moved.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyShader.kt`

**By all the runs**, 2026-12-29: a card 12.8 % and a button 1.5 over the evening's three, in two of which the page's thread was a third to twice as slow as in the other. Then a press and its release missed 1.19 % over the three runs that count, so the kind is **held** in the matrix ([B-280](B-280-the-blank-page-wakes-the-collector.md)). What is
left here is the slower level the phone is at for whole runs ([B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)): the item is done when the kind is held there too.

**Dropped**, 2026-12-29: the slower level is a hot phone, its clocks at a third ([B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)), and on a cool one the kind is held in three runs. What would make it cheaper on both is
asked by [B-223](B-223-a-hot-and-a-pouring-body-by-the-shader.md) and [B-234](B-234-the-joined-body-by-the-shader.md).
