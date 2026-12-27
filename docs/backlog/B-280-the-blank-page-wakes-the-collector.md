---
id: B-280
title: "The bench's blank page does not wake the browser's collector"
status: open
priority: P0
size: S
stage: stage-7-smooth
blocked_by: [B-276]
---

# B-280 — The bench's blank page does not wake the browser's collector

[B-219](B-219-the-baseline-on-every-platform.md)'s sixteen runs in the Pixel 6a's Chrome are void by the floor: the blank page itself stops for 50 to 170 ms, 2 to
5 s after it opens, in most visits. Traced, two of the stalls are V8's `GCFinalizeMCReduceMemory`, about 40 ms of the main thread: a full collection V8 starts once a
page has gone quiet. The blank page comes after the keyframe loss, the scene's heaviest, and is the only quiet one, so it calls up a stall no gesture meets and
charges it to the host. One more, at 299 s, was V8 throwing away compiled wasm code, 69 ms.

**Read again first**, once [B-276](B-276-the-bench-lets-go-of-a-played-page.md) is in: these runs held every page ever played, which gives V8 more to collect.

- **The decision.** The floor is what the host gives a page that does nothing *of its own*: the blank page is played where no garbage of another page is left to
  collect, first in the process or after a wait for the collection to pass. A stall there still voids the run. The bars and the reader's arithmetic stay (D27).
- Rejected: reading the floor without its worst frames, or by its median: that is a tolerance raised to get green. Shorter runs: tried in B-219, twelve of three
  visits, void as well.

- AC:
  - on the Pixel 6a in Chrome, three runs of the changed scene: the floor holds
  - the late frame is still called missed in every visit on every host
  - on the M1 in Chrome the verdicts of B-219's round stand
- Anchors: `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/motion/MotionPages.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/motion/MotionScene.kt`
