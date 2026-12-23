---
id: B-252
title: "Safari on an iPhone holds the display's pace"
status: open
priority: P0
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-252 — Safari on an iPhone holds the display's pace

[B-218](B-218-the-browser-bench-in-safari-and-on-windows.md) found it on an iPhone 17, iOS 27.2: the blank page runs at 60 frames a
second, and every page with components at about 18, a frame each 54 ms at the median. No gesture holds; 90 to 99 % of the intervals are
missed. The same build on the same day held 17 of 20 gestures in Safari 27.0 on the M1, and the native sample draws the
Components page at 112 of 120 on that very phone.

- **What is seen.** A message posted as a frame leaves (`BrowserMotionHost.afterFrame`) came back after the *next* frame had begun in
  2 930 of 4 491 frames; on the Mac in Safari, in next to none. Something keeps the task queue full. A screenshot shows a card still
  in its plain first shape in a list whose neighbours have their bodies, so builds arrive late too.
- **The first suspect, not shown yet**: Safari has no `scheduler.postTask`, so `AheadDispatcher` posts every build through a
  `MessageChannel`, at the same priority as everything else, and a phone's slower builds take the frame's time. The second: a frame
  itself is dear there, by the 3x texture or by `webkit-tail-call-fix.js`, which is on every call from Kotlin into Skia.
- **The decision.** Tell them apart first, by two builds on the phone: builds ahead turned off, and builds ahead given a budget
  a frame. Then the fix for the one that is shown. If it is the queue: where there is no scheduler, builds run in what is left
  of a frame, a few at a time, and yield.
- Rejected: turning the kit's motion down on iOS; it would hide the cause in the one browser and leave it for the next.

- AC:
  - the cause is shown by an A/B on the phone, not by reading
  - `scripts/motion-browser.mjs <frames.csv> 3 iphone`: the median interval inside gestures is one T, and every gesture not held is named
  - Chrome's and the Mac's Safari's runs do not get worse
- Anchors: `mutant-core/src/wasmJsMain/kotlin/io/github/youndie/mutant/surface/AheadDispatcher.wasmJs.kt`,
  `sample/src/wasmJsMain/resources/webkit-tail-call-fix.js`
