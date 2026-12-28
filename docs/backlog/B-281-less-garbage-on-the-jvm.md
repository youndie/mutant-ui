---
id: B-281
title: "The collector does not stop a gesture on the JVM"
status: open
priority: P2
size: M
stage: stage-7-smooth
blocked_by: [B-276, B-277, B-278]
---

# B-281 — The collector does not stop a gesture on the JVM

Of the 162 intervals over 2.5 T in [B-219](B-219-the-baseline-on-every-platform.md)'s round on the JVM, 111 are the event thread's work, nearly all of it
B-277's and B-278's, and 43 hold a collector's pause of over 15 ms. Those are spread over seventeen kinds, the blank page included, one to six each: in a
tooltip, a carousel and a keyframe loss they are most of what breaks the bar. [B-06](B-06-frame-cost.md) estimated 0.9 MB of garbage for a card's frame.

**Read again on 2026-12-28**, with the bench mended: 20 such intervals, from 43, and the longest pause of a visit 30 to 42 ms from the first to the last. A keyframe loss has four of
them; no other gesture has more than two. What is left is worth a look after the items above it.

- **To find first**: which collector ran and what fills its young space, by a flight recording of one run. A consumer's app chooses its collector; the kit
  chooses only how much it throws away.
- AC: `:sample:motionBench` on the M1, three runs with the JVM's default collector: no more than a quarter of the pauses over 15 ms, and no golden moved.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Field.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Frame.kt`
