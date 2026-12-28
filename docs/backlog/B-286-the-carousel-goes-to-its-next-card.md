---
id: B-286
title: "The carousel goes to its next card within two frames"
status: open
priority: P1
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-286 — The carousel goes to its next card within two frames

The one kind the Pixel 6a does not hold natively after [B-284](B-284-new-bodies-do-not-hold-up-the-frame.md): over three runs its 95th percentile is 42.3 ms, 3 T by a hair, with 50 ms at the longest and
0.70 % missed. Its worst frame comes some 115 ms into the drag. A meter on the phone gives bodies 6 ms of the 30 it works there, so it is something else: composing the next card, or the pager's own.

- **To find first**: a trace of that frame on the phone.
- **Seen beside it, not explained**: a drag of the carousel changed nothing 4 times of 66 in one series and once in another, and never in the others. It voids the kind when it happens. The bench's touch
  or the pager's is to be told apart.
- AC: natively on the Pixel 6a, three runs, `Carousel` held and no gesture of it changes nothing.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantCarousel.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/motion/MotionPages.kt`
