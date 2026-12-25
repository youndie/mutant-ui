---
id: B-253
title: "The continuity gate does not pass or fail by a body's seed"
status: done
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

## Done, 2026-12-25

**Neither the boil nor a fault, but two things that are wide and do not go far.** Every movement was filmed with 24 seeds, and the frames that leapt
furthest were looked at.

- **A drop.** Let go by its drip it falls for a tick or two and is gone, up to 16 px of it in one frame, 20 with what is left of its fill. It is the
  design's (`dripState`). A seed failed or passed by whether a drop fell while it was filmed. «A button loses its signal» and the clones of it were this.
- **A mosaic that goes with its edge.** Past a block's width, 8 px, a step changes all of it, up to 27 px, however short the step.

So the gate reads both for what they are, and the allowance does not cover them. A pattern found again within the movement's own step has gone that
far; a flat colour tells no way, so a body gone at once is still a leap. A drop is a body of ink by itself, 20 px at most, gone on a tick; a movement
whose bodies let none go says so (`drops = false`).

| What an edge moves by, beside its pace | Before | Now | From |
|---|---|---|---|
| a frame with a tick in it, or the one after it (a window draws a tick a frame late) | 7 | 12 | the most of 24 seeds of each body standing still |
| any other frame | 7 | 7 | |
| scroll, carousel, snackbar, a width that is animated | 12–16 | as the others | it was the mosaic |
| hot bodies, at any time | 20 | 23 | the most of 24 seeds |
| ink off any other | 24 | 28 | the most of 24 seeds |
| the waist of a neck as its bodies part, a ms | – | .1 | the most of 24 seeds |

- **«Only 21 of 73 frames changed».** The strand draws back for 168 of the 600 ms it is watched, and the gate asked for a share of them all, ticks
  among them. A movement says how long it goes (`goes`), and only frames with no tick in them count.
- **Two cuts were missing** of a decision taken: a body's mosaic changes over whole half the way to another (B-236). The default seed's was small
  enough to pass without.
- **Every body has a key.** `ContinuityPlaceTest` films each movement again from another place, and the frames are the same to a pixel.
- **24 seeds**: all 52 movements pass, by paths and as the browser draws. Not part of `check`, as it takes 22 minutes:
  `./gradlew :mutant-core:desktopContinuityTest -Pcontinuity.cassettes=1,2,3`. The seeds are cassettes: a key stays, every shape changes.
- **One thing does not roll**: the keyframe loss is one and the same, with the bodies under it another each time. Its cuts are timed for that loss, and the
  owner's 84 px (B-250) is of it. Of 23 other losses 21 drag ink further than its cuts let, 101 px at most, and nothing holds them.
- **B-228's faults are caught still**, each on the movement it breaks: B-220 (steps back), B-221 (18–72 px), B-93 (29 px, 19 allowed), B-105 (40 px, 16 to
  24 allowed), B-166 (18 px, 12 allowed), beside a green control. A body without its key, and a cocoon without, are caught too. `EyeTest` holds what the
  gate passes over and what beside it is a leap.
- Found by that test: the first version took a body gone at once for the page moved over it, up to twice its step wide.
