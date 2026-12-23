---
id: B-228
title: "A gate that fails when anything drawn jumps, flicks or comes from nowhere"
status: open
priority: P0
size: M
stage: stage-7-smooth
blocked_by: [B-220, B-221]
---

# B-228 — A gate that fails when anything drawn jumps, flicks or comes from nowhere

Every jump so far was found by the owner's eye or by B-168's agents reading frame strips: the chip's old fill (B-166), the
calendar's drop (B-93), the tongue's cut (B-105), and now the released card (B-220). Each has a test of its own; nothing
looks for the next one. `MotionEveryFrameTest` holds that a move advances on every frame, not that it moves evenly.

- **The decision.** One sweep in `desktopTest` over every component and every transition of B-245's list, frame by frame,
  in both ways of drawing (paths, and the browser's through `TestSeams.kt`), at 60 and 120 Hz, holding:
  1. **time only goes on**: the frame a body draws is never of an earlier time than its last;
  2. **no flick**: no frame whose neighbours are alike and which differs from both;
  3. **no leap**: the ink's edge moves in one frame no further than the transition's own curve allows, plus the boil;
  4. **nothing from nowhere**: ink appears where there was none only by a tune-in, from an edge it slides from, or out of
     a body beside it;
  5. **no jump at a turn**: a transition reversed or re-aimed at any frame goes on from the picture shown.
- What the design cuts on purpose is a list in the test, each line with the answer or decision it comes from
  ([B-229](B-229-which-steps-of-the-design-stay.md)); the list never grows without an item.
  It starts with the five kept there: a body's mosaics as it appears and leaves, the loss of signal, the badge, the cocoon
  giving way, and the boil on its ticks. The four that change (B-241 to B-244) are in it with their item until that lands.
- To read in it: the first frames of a body back on the window, out of the pool or back at a recent instance, which are the
  old picture and then the present one (B-220's result).
- Rejected: goldens of whole animations: hundreds of pictures that say something changed, not that it jumped.

- AC:
  - the sweep fails on the code before B-220 and before B-221, and on mutants bringing back B-93's, B-105's and B-166's
    defects
  - every transition of the list is in it, and a component missing from it fails a test
  - it runs in at most 60 s, split in classes that run side by side
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/TestSeams.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/BodyReversalTest.kt`
