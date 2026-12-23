---
id: B-242
title: "The old screen leaves through a mosaic"
status: open
priority: P1
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-242 — The old screen leaves through a mosaic

The owner, 2026-12-23, on [B-229](B-229-which-steps-of-the-design-stay.md): the old screen goes through the 8 dp mosaic for 80 ms, as any body leaves, not in one
frame ([B-180](B-180-a-screen-tunes-in.md), the designer's answer 2).

- **The decision.** `MutantScreen` keeps the slots and paints its bodies registered for their tune-in, takes the old
  content out of the composition at once as now, and draws those slots' 8 dp mosaic for 80 ms. Words and icons go in the
  first frame. Nothing old stays composed, so nothing of it takes a press or is read out.
- **The new screen's steps start when the mosaic ends**, so no frame mixes the two screens (B-180's rule stays). The whole
  change is then 400 ms where it was 320, and the new words come about 80 ms later. That is designed here (D15) and shown
  to the owner before it merges. The pill, the bar and the chip start in the pick's frame as now.
- The new content is composed in the pick's frame, under the mosaic, so its bodies are built by the time they show.
- A pick during a change: the mosaic is of what is drawn at that moment; a screen still at its own mosaic hands over to
  the next with no second leaving.
- Under reduce motion and on a standing clock the new screen stands at once.
- Rejected: both mosaics together, two patterns over each other in one place; keeping the old content composed for 80 ms
  (`MutantAppear`'s way), which doubles what is composed in the dearest frame.

- AC:
  - for the navigation bar, the tabs and a chip: the 8 dp mosaic of the old slots from the pick's frame to 80 ms, then the
    new screen's own steps; no frame with both, and none empty
  - three picks within 200 ms leave no old slot behind and end on the last
  - the pick's frame costs no more than before, within the bench's noise
  - `ScreenTunesInTest` and the demo's test are rewritten to the new times, with this item named
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantScreen.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyTransitions.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/ScreenTunesInTest.kt`
