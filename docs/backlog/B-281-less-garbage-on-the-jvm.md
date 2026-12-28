---
id: B-281
title: "The collector does not stop a gesture on the JVM"
status: done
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

## 2026-12-28: they are skiko's, by the clock

- **Which collector, and what for.** G1, the default. A log of one run and a recording of who asks for a collection (`logs/b-281/`): the long pauses are full collections asked for by
  `org.jetbrains.skiko.FrameWatcher`, which calls `System.gc()` every 30 s of a window that draws, 28 to 46 ms each. In the frames they stand at 150, 180, 270, 300 s and so on in every run. That is
  why they were spread over seventeen kinds, the blank page included, and why they did not go down with the garbage.
- **What the kit throws away is no longer it.** Since B-287 a run has 470 collections, from 2 100, and still 27 pauses of over 15 ms, one for each half minute.
- **The decision.** The JVM's own flag, `-XX:+ExplicitGCInvokesConcurrent`: G1 then does what `System.gc()` asks for beside the frames. The sample's window and the bench run with it, and the README tells a
  consumer. The collector stays the default one.
- Rejected: `-XX:+DisableExplicitGC`, which would drop skiko's request, and what it frees outside the heap with it; setting skiko's `FrameWatcher` from the kit: it is the whole process's, and the app's to decide.

| Three runs of 11 visits, a run | by default | with the flag |
|---|---|---|
| pauses of over 15 ms | 27, 27, 27 | **0, 0, 0** |
| the longest, ms | 42, 46, 44 | 6, 14, 7 |
| collections | 464, 469, 473 | 297, 305, 300 |

- **The runs with the flag are no cells of D27's matrix.** The blank page had one frame of 67 ms, and there are nine more long ones in which neither the thread nor the collector was at work: this Mac was in use for other things
  meanwhile. The count of pauses is the collectors' own and does not depend on it. The JVM's column is to be read again on a quiet machine.
- They were made with the blank page of [B-280](B-280-the-blank-page-wakes-the-collector.md), which waits 8 s; the three without it, before that.

- [x] three runs on the M1 with G1, the default collector, and the flag: 0 pauses of over 15 ms, from 27
- [x] no golden moved: no code of the kit changed

**On a quiet machine**, 2026-12-29, three runs at `b8317eb3` with B-280's blank page: the floor holds, 19 kinds of 20 are held, and no pause is over 15 ms. The numbers are in [B-219](B-219-the-baseline-on-every-platform.md).
