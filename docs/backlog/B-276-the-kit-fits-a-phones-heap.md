---
id: B-276
title: "The kit fits a phone's heap"
status: open
priority: P0
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-276 — The kit fits a phone's heap

[B-219](B-219-the-baseline-on-every-platform.md)'s native run on the Pixel 6a stopped in its fourth visit of eleven, 4 min 21 s in: `OutOfMemoryError` at the
runtime's limit of 256 MB, 254 MB of it live after a full collection. [B-216](B-216-one-motion-bench-for-every-host.md)'s runs were three visits long and ended
before it. An app that a user walks through for four minutes dies, and in the minute before that the collector stops it again and again.

- **To find first**, by a heap dump: what holds the memory, and whether it grows with every visit or fills a pool of a fixed size. Read in the code, not
  measured: `BodyPool` keeps 48 bodies that left the screen, each with its instance and up to three earlier ones (B-162, B-266), and its KDoc puts a body at
  0.3 to 1 MB of field and frame.
- **The decision.** What is kept is bounded by its bytes, not by a count of bodies, or let go where it grows without end; which of the two the dump says.
- Rejected: `largeHeap` in the bench, which hides it there and leaves every consumer's app with it.

- AC:
  - eleven visits of the motion bench end under a limit of 256 MB on Android; the emulator will do, as the limit is the runtime's and not the device's
  - the live heap after the last visit is no higher than after the third, within 10 %
  - a test on the JVM holds the bound
  - a screen come back to still draws from what was kept (B-156's test stays green)
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`,
  `bench-android/src/main/kotlin/io/github/youndie/mutant/bench/android/BenchActivity.kt`
