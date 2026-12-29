---
id: B-280
title: "The bench's blank page does not wake the browser's collector"
status: done
priority: P0
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-280 — The bench's blank page does not wake the browser's collector

[B-219](B-219-the-baseline-on-every-platform.md)'s sixteen runs in the Pixel 6a's Chrome are void by the floor: the blank page itself stops for 50 to 170 ms, 2 to
5 s after it opens, in most visits. Traced, two of the stalls are V8's `GCFinalizeMCReduceMemory`, about 40 ms of the main thread: a full collection V8 starts once a
page has gone quiet. The blank page comes after the keyframe loss, the scene's heaviest, and is the only quiet one, so it calls up a stall no gesture meets and
charges it to the host. One more, at 299 s, was V8 throwing away compiled wasm code, 69 ms.

**Read again first**, now that [B-276](B-276-the-bench-lets-go-of-a-played-page.md) is in: these runs held every page ever played, which gives V8 more to collect.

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

## 2026-12-29: the page waits for thirty seconds, and the phone's Chrome has its column

The bench lets go of its pages (B-276) and a body throws away far less (B-287), and the blank page still stopped for 40 to 105 ms in most visits: read again at `2b925e61`, its floor failed in two runs of three. The stalls are not the page's: its
own thread has 1 to 5 ms of work in them.

- **How long to wait was measured, not chosen.** With 8 s before the first touch the stall came inside the gestures in 4 visits of 11; with 15 s, over three runs, in 11 of 33, the last of them 18 s after the page opened: V8 collects more than once. Left quiet for a minute, five
  visits had none after 10.3 s. So the blank page waits for **30 s**, and nothing else in the scene has changed.
- After the first run with 15 s it was called mended here, and the two after it were void. One run is no answer.

**Three runs of 11 visits in the Pixel 6a's Chrome: the floor holds in each, and all twenty kinds are held**, the late frame called missed in every visit. It is the first column of this host. A change of screen is held by a hair, 1.88 % where the bar is 2, and a drawer dragged at
1.45 %. The logs are in `logs/b-280/`, and those of every wait tried before.

- **What the column does not say.** In two of the three runs of the evening before, with the same scene but for the wait and nearly the same kit, the page's thread had a third more work to twice as much, and a press, a carousel and a panel under a finger were far over the bar; in the third
  they were not. It is [B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)'s two levels: these three runs were all on the lower one. [B-290](B-290-a-pressed-card-in-the-phones-chrome.md),
  [B-291](B-291-the-carousels-next-card-in-the-phones-chrome.md) and [B-292](B-292-a-panel-under-a-finger-in-the-phones-chrome.md) are about the upper one, and stay.

- [x] on the Pixel 6a in Chrome, three runs of the changed scene: the floor holds
- [x] the late frame is still called missed in every visit on every host: Chrome on the phone and the JVM; the wait is the same code on the others
- [ ] on the M1 in Chrome the verdicts of B-219's round stand: not run again, as the wait changes the blank page alone
