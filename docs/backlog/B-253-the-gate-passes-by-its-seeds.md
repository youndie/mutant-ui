---
id: B-253
title: "The continuity gate does not pass or fail by a body's seed"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-253 — The continuity gate does not pass or fail by a body's seed

[B-222](B-222-moves-without-recomposition.md) moved no pixel of a rising sheet, and [B-228](B-228-the-continuity-gate.md)'s gate failed on it: "sheet, 60 Hz,
turned at frame 9: leaps 22 px, 21 allowed". The button on the sheet had no key, so its seed is its place in the composition
(B-206), and the item had changed that place. Tried with 24 seeds given by key, the code before and after answers the same: 3 of
them leap 22 px. A drip of theirs moves 8 px in a tick, where the gate allows 7 for the boil. The sheet's button keeps the seed it had.

[B-232](B-232-the-life-of-a-neck.md) met it again: a movement put in the middle of the list gave every body after it a new seed, and two failed that
had passed: «a button loses its signal», a leap of 13 px at 66 ms where 7 are allowed, and «drawer venom», 31 px where
[B-246](B-246-the-venom-takes-hold-over-frames.md)'s `Cut` allows 30. With the movement last, and nothing else changed, the gate is green. So a tick can move an edge
by 13 px, and the allowance measured here is to say whether that is the boil or a fault.

[B-239](B-239-the-morph-in-the-sample.md) a third time: a read under a condition in `MutantMorphGroup` gave the bodies in it new seeds, and two movements
failed at 120 Hz, by paths and as the browser draws: «bodies joined and parted», a leap of 11 px at 66 ms where 9 are allowed, and
«a joined button loses its signal», where only 21 of 73 frames changed. The second is no allowance but the least a gate asks to
have moved, and with another seed it is not met: that is to be explained, not only measured.

- **The decision.** Every body in `Movements.kt` has a key of its own, so a change of layout does not roll the gate's dice. The boil's
  allowance is measured, over many seeds of each body, as the most an edge moves in one tick of a body standing still, and
  written with that measurement.
- Rejected: raising the allowance to 8 for the one failure: it would say nothing about the next seed.

- AC:
  - each movement passes with 24 seeds, and the seeded faults B-228 proved the gate on are still caught
  - no body in `Movements.kt` takes its seed from its place
- Anchors: `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/Movements.kt`
