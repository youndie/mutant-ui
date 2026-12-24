---
id: B-250
title: "The keyframe loss heals without a frame of empty rows"
status: done
priority: P1
size: S
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-250 — The keyframe loss heals without a frame of empty rows

[B-228](B-228-the-continuity-gate.md)'s gate found it: as the loss recovers from the top, the rows it gives up stand empty for one
frame before the bodies show in them. `MoshScene.drawUnder` moves the band's edge while it draws; the band's picture is cut
at the new edge in that very frame, while the bodies, already recorded, still cut themselves at the old one.

- **The decision.** The band's step is taken before anything draws, from the clock's frame, and its picture and the bodies read the
  same edge. The start of the loss goes the same way.
- Rejected: drawing the band a frame behind: it hides the gap and keeps two sources of one edge.

- AC:
  - no frame of the recovery shows ground where the frame before had the band and the frame after has a body; the gate's
    `B-250` line is gone; fails on the code before
  - `restTimeMs` steps, the plan and the goldens do not move; no body is drawn more often than now
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantKeyframeLoss.kt`

## Iteration 1 (2026-12-24)

Done on the branch `fix/b-250-the-loss-heals-without-a-gap`, not merged.

- The clock tells of each resting tick in the frame's callback, before anything is composed or drawn (`MutantClock.onRestTick`). The loss takes its step
  there: whether it starts, where its band stands, whether it is over. Its picture is made as the frame draws, by whoever draws first, the
  band or a body through a cleared block.
- **Before**, on a body of one colour over the whole scene: the ground stood bare for one frame at each of the three steps of the recovery, over 10 560,
  12 000 and 13 824 px, and the body was cut out of the band a frame after the band came. **After**: no bare pixel at 60 and 120 Hz, and the cut comes with the
  band. The body is drawn 12 times in a loss, as before.
- Tests: `KeyframeLossEdgeTest`. Seven faults put in by hand, six caught; the seventh, the picture's reads counted as its caller's, changes no
  picture. Until now nothing held a running loss's picture, only a frozen one's; it is now compared with the frozen one at every step.

## The question

The gate's `B-250` line is gone, and one of its takes is red in all five ways: at the end of the loss, 1566 ms, «ink gone at once, 83 px», where
the `B-48` line allows 70. The last third of the band goes in one step, by the design, with the blocks dragged out over the empty page; the nearest
ink left is 83 px away. Before, a strip of the band stayed on over the bodies for one frame more, by the very fault this item is about, and
the 70 was measured to that strip.

- **Say 84 there**, for the end of the loss alone, citing B-48: the picture is the design's, and the number was the fault's.
- **Or heal otherwise**: the band goes row by row over its 375 ms, not by thirds. Nothing then goes 83 px at once, and it leaves the design
  (a departure, D20).

The owner decides: the gate's allowance is not widened by the loop.

**Answered by the owner, 2026-12-24: 84, at the end of the loss alone.** Its start keeps 70, and the picture stays the design's.
