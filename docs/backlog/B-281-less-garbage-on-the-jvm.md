---
id: B-281
title: "The collector does not stop a gesture on the JVM"
status: open
priority: P1
size: M
stage: stage-7-smooth
blocked_by: [B-276, B-277, B-278]
---

# B-281 — The collector does not stop a gesture on the JVM

Of the 162 intervals over 2.5 T in [B-219](B-219-the-baseline-on-every-platform.md)'s round on the JVM, 111 are the event thread's work, nearly all of it
B-277's and B-278's, and 43 hold a collector's pause of over 15 ms. Those are spread over seventeen kinds, the blank page included, one to six each: in a
tooltip, a carousel and a keyframe loss they are most of what breaks the bar. [B-06](B-06-frame-cost.md) estimated 0.9 MB of garbage for a card's frame.

**Read again first**, once [B-276](B-276-the-bench-lets-go-of-a-played-page.md) is in: the bench held every page ever played and the longest pause grew with the visits, 31 to 63 ms. The first visits' own pauses, 29 to 39 ms, are what may be left of this item; if the bar then holds it is dropped.

- **To find first**: which collector ran and what fills its young space, by a flight recording of one run. A consumer's app chooses its collector; the kit
  chooses only how much it throws away.
- AC: `:sample:motionBench` on the M1, three runs with the JVM's default collector: no more than a quarter of the pauses over 15 ms, and no golden moved.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Field.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Frame.kt`
