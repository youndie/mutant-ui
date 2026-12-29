---
id: B-292
title: "A panel under a finger in the phone's Chrome"
status: dropped
priority: P2
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-292 — A panel under a finger in the phone's Chrome

Read in the first run of the Pixel 6a's Chrome whose blank page holds ([B-280](B-280-the-blank-page-wakes-the-collector.md)), 11 visits, 2026-12-28; two more runs follow it, and the numbers here are to be
set right by all three. The bar is 2 % of intervals missed. **A drawer and a sheet miss it by a little**, dragged and, the drawer, coming in.

| | missed | of them the page's own work | when, ms from the touch |
|---|---|---|---|
| Drawer dragged | 3.3 % | 57 of 57 | 0 to 400, under the finger and on its way back |
| Sheet dragged | 2.6 % | 42 of 43 | 0 to 200, and 400 to 600, where it settles |
| Drawer in and out | 2.2 % | 28 of 31 | in: 24 of the 31, most of them 200 to 400 |

- **Half the frames are cheap**, 4 to 6 ms, and the dear ones take 21 to 24. A move of a panel is one layer moved, so something else falls into those frames: a tick of a body as large as the panel, a build between frames, or
  the shadow and the scrim drawn again.
- **To find first**: a profile of a drawer dragged on the phone, and whether the three are one cause.
- A sheet dragged in Safari on the M1 is held by a hair, 1.96 % ([B-282](B-282-what-stops-safari.md)): what helps here should show there.

- AC: in the Pixel 6a's Chrome, three runs, `SheetDragged`, `Drawer` and `DrawerDragged` held, and `Sheet` as it was; no golden moved.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantBottomSheet.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantNavigationDrawer.kt`

**By all the runs**, 2026-12-29: a drawer dragged 2.9 %, a sheet dragged 1.8 and a drawer in 2.5 over the evening's three, in two of which the page's thread was a third to twice as slow as in the other. Then a drawer dragged missed 1.45 %, a sheet dragged 0.08 and a drawer in and out 0.52, so the kind is **held** in the matrix ([B-280](B-280-the-blank-page-wakes-the-collector.md)). What is
left here is the slower level the phone is at for whole runs ([B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)): the item is done when the kind is held there too.

**Dropped**, 2026-12-29: the slower level is a hot phone, its clocks at a third ([B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)), and on a cool one the kind is held in three runs. What would make it cheaper on both is
asked by [B-223](B-223-a-hot-and-a-pouring-body-by-the-shader.md) and [B-234](B-234-the-joined-body-by-the-shader.md).
