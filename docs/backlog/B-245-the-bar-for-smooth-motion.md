---
id: B-245
title: "The bar for smooth motion, and the matrix it is held on"
status: done
priority: P0
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-245 — The bar for smooth motion, and the matrix it is held on

The owner, 2026-12-23: motion is to be smooth on every platform, and nothing may jump, come from nowhere or jerk —
desktop JVM, Android, iOS, and wasm in Chrome and Safari on Windows, macOS, Android and iOS. Nothing in the repository
says what that means or where it holds. [B-151](B-151-a-real-screen-under-a-finger.md) has a rule for two gestures on one
phone; [B-138](B-138-a-round-on-every-platform.md) measured resting pages and declared no verdict. A press, a pour, the
venom, a drag, a sheet, a dialog, a menu and a pull were never measured on a device. Safari, Chrome on Windows, a real
iPhone and any screen faster than 60 Hz were never measured at all.

- **The decision: two bars, both written before the first number.**
  - **Pace**, B-151's rule stated in the display's own interval T (16.7 ms at 60 Hz, 8.3 at 120), so its 25, 33.4 and
    50 ms become 1.5 T, 2 T and 3 T. Held for a gesture: the longest frame interval at most 2 T in 95 % of the counted
    gestures and at most 3 T in all, and at most 2 % of the intervals over 1.5 T; at least 60 counted gestures. Valid only
    where a blank page under the same input holds all three. The first time a gesture runs in a process is counted apart,
    with one bar: at most 3 T.
  - **Continuity**, which no frame rate shows: [B-228](B-228-the-continuity-gate.md)'s invariants on what is drawn.
- **The matrix.**

  | Host | Where | Harness today |
  |---|---|---|
  | Desktop JVM, macOS | this Mac | `FrameBench` |
  | Desktop JVM, Windows | the owner's Windows machine | none |
  | Android | Pixel 6a, 60 Hz | `scripts/device-bench.sh` |
  | iOS | iPhone 17, 120 Hz | the simulator only ([B-217](B-217-the-sample-on-a-real-iphone.md)) |
  | Chrome, macOS | this Mac | `scripts/frame-bench-browser.mjs` |
  | Chrome, Windows | the Windows machine | none ([B-218](B-218-the-browser-bench-in-safari-and-on-windows.md)) |
  | Chrome, Android | Pixel 6a | `DEVICE=1` of the same script |
  | Safari, macOS | this Mac | none (B-218) |
  | Safari, iOS | iPhone 17 | none (B-218) |

  Chrome on iOS is WebKit, so Safari's row stands for it.
- **The gestures**, each once in the list: press and release; pour (chip); melt (checkbox); slide (switch, navigation pill,
  slider); venom (segmented, menu, drawer); tabs and a screen change; scroll and fling; sheet, drawer, dialog, menu,
  tooltip and snackbar in and out; sheet and drawer dragged; pull to refresh; carousel; a card tuning in and out; the
  keyframe loss under a scroll. The morph's gestures join in [B-240](B-240-the-morph-on-every-platform.md).
- Rejected: an average frame rate as the bar (B-151's first run read well on average and stopped for a second at the
  keyframe loss); one threshold in ms for 60 and 120 Hz screens.

- AC: a decision in the research document with both bars, the matrix and the gesture list, merged before
  [B-219](B-219-the-baseline-on-every-platform.md) runs.
- Anchors: `docs/research/research-architecture.md`, `scripts/demo-touch-bench.mjs`

## Result, 2026-12-23

Research D27 holds both bars, the matrix and the gestures; where this item and D27 differ, D27 is the later word. Settled there
and not stated above:

- **Whole intervals.** Taken literally, 2 T is decided by the recorder's jitter: 13–25 % of the JVM's intervals lie more than
  0.1 T off a whole number, and at most 3 % on the iOS simulator and in Chrome. Read to the nearest whole interval, 0 of
  B-151's 67 verdicts change and one condition does, a longest interval of 50.1 ms against 50
  ([script](../../logs/b-245/whole-intervals.py), [log](../../logs/b-245/2026-12-23-whole-intervals.log)).
- **T comes from the blank page**, never from the scene measured. One resting scene of B-138 has a median interval of 50 ms.
- **The window** is from the first event to 1000 ms after the last, for every kind, and after a keyframe loss has healed. B-151 began a tap's at its `pointerup`.
- **First runs** need at least 3 processes, and replace B-151's uncounted first round.
- **The gesture list is the gate's `Gesture`**, 20 kinds, which already held a radio button's and a table row's melt.
