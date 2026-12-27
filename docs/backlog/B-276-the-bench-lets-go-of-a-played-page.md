---
id: B-276
title: "The motion bench lets go of a page it has played"
status: done
priority: P0
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-276 — The motion bench lets go of a page it has played

[B-219](B-219-the-baseline-on-every-platform.md)'s native run on the Pixel 6a stopped in its fourth visit of eleven with an `OutOfMemoryError` at the runtime's
limit of 256 MB. On the Android emulator under the same limit the live heap goes 80, 154, 227 MB over the first three visits. A dump after the third holds 255
`BodyKeep`s, the bodies of every page of every visit, and the chain to them is the bench's own: `MotionRun` keeps the log of what was played, each `Played` its
`MotionPart`, whose script holds the `MotionTarget`s it aims at, and these the layout of their page. The kit's pool of 48 bodies, the first guess, holds nothing of it.

Every host ran with this. On the M1's JVM the longest pause of the collector grew with the visits, 31 ms in the first and 63 in the last, and in Safari 34 of the 35 long
intervals that were not the page's own work fell in the last three visits of eleven.

- **The decision.** The log keeps a gesture's kind and name, not its script. A page is made as its turn comes and nothing of it is kept after.
- Rejected: `largeHeap`, or fewer visits: both leave the collector more to walk with every visit, so the last gestures are measured on another machine than the first.

- AC:
  - eleven visits end on Android under a limit of 256 MB; the emulator will do, as the limit is the runtime's
  - the live heap after the last visit is within 10 % of that after the third
  - a test on the JVM fails if a played page is still held
- Anchors: `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/motion/MotionLog.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/motion/MotionScene.kt`

## Result, 2026-12-27

`Played` keeps the kind and the name, and `motionPages` hands out what makes a page rather than the pages. On the emulator under a limit of 256 MB
([log](../../logs/README.md)):

| Visit | 1 | 2 | 3 | 4 to 10 | 11 |
|---|---|---|---|---|---|
| Before, live heap, MB | 81 | 155 | 228 | out of memory in the fourth, as on the Pixel | |
| After | 13 | 6 | 6 | 6 to 13 | 4 |

What is counted is the heap as it stands, garbage included, so it swings by where the last collection fell and does not grow. The last reading is taken with the last page gone.

- `MotionSceneTest` holds it: once a visit is over, nothing holds any of the 28 things its gestures aimed at. With the script back in the log it fails, 28 of 28 held.
- The runs before this one, B-216's to B-219's, carried it. What B-219 has of them is marked there.
- The emulator says nothing of the pace: the Pixel's native row is still to be measured.
