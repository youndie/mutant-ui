---
id: B-252
title: "Safari on an iPhone holds the display's pace"
status: done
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
- Anchors: `scripts/motion-browser.mjs`, `scripts/motion-summary.py`,
  `sample/src/wasmJsMain/kotlin/io/github/youndie/mutant/sample/BrowserMotionHost.kt`

## Findings, 2026-12-23: the bench, not the kit

**Safari runs a page of plain `http` without its JIT**, unless the page is its own machine's: WebKit's Enhanced Security
(`EnhancedSecurityTracking.cpp`, `isURLCandidateForEnhancedSecurity`; reported from outside as
[WebKit 324968](https://bugs.webkit.org/show_bug.cgi?id=324968)). B-218's `iphone` opened the page at the Mac's address on the LAN,
so what it measured was an interpreter. The other places open `127.0.0.1`, by a tunnel where need be. Numbers in
[`logs/b-252/`](../../logs/README.md).

- **Both suspects were tried on the phone.** With builds ahead turned off the median interval was 17 ms; with a budget of 4 ms a frame,
  19 ms, and 79 at the 95th percentile; as they are, 51. So the queue is what filled the frame. But every part of a build was slower
  than on the M1 by the same twenty times, a plain loop over an array as much as a call into Skia: not a matter of how they are queued.
- **The A/B is the address alone.** One loop in JavaScript and in WebAssembly, in Safari on the M1: 11 and 7 ms from `127.0.0.1`, 79
  and 70 from the same Mac's LAN address, where the page got the process `WebContent.EnhancedSecurity`. On the iPhone from the LAN: 45 and 64,
  from the first turn to the last, so nothing was ever compiled.
- **The bench is what changes.** `iphone` opens the published site, by `https`, and the page brings its frames to the Mac in an address,
  after the `#`; `motion-summary.py` calls Safari's run from plain `http` void. Rejected: a certificate of our own on the phone, which would
  have it trust this Mac for every site; a budget a frame in `AheadDispatcher`, a cure for an illness the kit does not have.
- **The way back goes by the Mac's `.local` name.** By its address two runs of three visits lost their frames: the phone has an HTTP
  proxy, which was handed the whole address, the frames in it, and hung. iOS asks a proxy for no `.local` name; 500 KB came through.
- **A trap in the build**: after a change to a `@JsFun` alone, `:sample:wasmJsBrowserDistribution` left the old JavaScript in place, its
  optimising task being up to date by the wasm; `:sample:compileProductionExecutableKotlinWasmJsOptimize --rerun` brings it in.

## Result, 2026-12-23

The published site on the iPhone 17, iOS 27.2, by `https`, three visits in one process, so no cell of D27's matrix. The blank page
holds, the late frame is called missed in 3 of 3.

- **The median interval inside gestures is 17 ms, one T**, 22 at the 95th percentile; it was 54 without the JIT. The main thread works 4 ms a
  frame, 9 at the 95th percentile.
- **13 gestures of 20 held.** Not held:

| Gesture | Longest | Missed |
|---|---|---|
| Melt | 97 ms, once | 0.59 % |
| DrawerDragged | 42 ms | 4.76 % |
| SheetDragged | 29 ms | 4.24 % |
| ScrollAndFling | 32 ms | 3.75 % |
| KeyframeLossUnderAScroll | 36 ms | 3.52 % |
| Sheet | 40 ms | 3.12 % |
| Drawer | 31 ms | 2.21 % |

Sheets fail on the M1 in Safari too, sheets and drawers on the Pixel in Chrome ([B-218](B-218-the-browser-bench-in-safari-and-on-windows.md)).
[B-219](B-219-the-baseline-on-every-platform.md) says which of these stand over three processes. No component changed here, so Chrome and Safari
on the Mac were not measured again.
