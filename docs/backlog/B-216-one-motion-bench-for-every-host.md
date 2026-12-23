---
id: B-216
title: "One motion bench that runs every gesture on every host"
status: question
priority: P0
size: L
stage: stage-7-smooth
blocked_by: [B-245]
---

# B-216 — One motion bench that runs every gesture on every host

Each host has a recorder of its own and none of them drives the kit's motion: the benches open a page and let it rest,
and `scripts/demo-touch-bench.mjs` knows taps on a tab bar and swipes, over CDP, in Chrome alone.

- **The decision.** The gestures are a script in the sample's common code: a scene that composes each component as the
  sample does, plays the list of [B-245](B-245-the-bar-for-smooth-motion.md) in rotation by injecting pointer events
  into its own root, and marks each gesture's start and end. Every host runs the same scene; only the frame recorder is
  the host's. One summary script reads every host's `frames.csv` and prints B-245's verdicts.
- **What it records per frame**: the interval, the main thread's work, the gesture and its phase. Where the host gives it,
  the collector's pauses: B-06 estimated 0.9 MB of garbage for one frame of a card and nobody has measured it.
- **How it is read** is research D27: T from the blank page, intervals as whole numbers of T, the window, the counting. For each
  host the log says what its interval is taken from.
- **Controls, in every run**: a blank scene under the same events (the floor), and a gesture with 1.5 T of busy-waiting in
  one frame, which the reader must call missed.
- **What injected events cannot show**: the operating system's own delivery of touch and its latency. B-151's bench stays
  for that on Android's Chrome.
- Rejected: a driver per host (CDP, `adb input`, XCUITest, WebDriver): five scripts, five timings, and Safari on an iPhone
  has no protocol that sends a fling.

- AC:
  - `?scene=Motion` in the browser, and the same scene on the JVM, Android and the iOS host, each run through with one
    command and one log
  - the summary prints a row per gesture with the longest interval's p50, p95 and maximum and the share missed, and the
    first run of each gesture apart
  - both controls read as they must on every host the item runs on
  - a run takes at most 10 minutes for 60 counted gestures a kind, or says why not
- Anchors: `sample/src/wasmJsMain/kotlin/io/github/youndie/mutant/sample/BenchScene.kt`,
  `sample/src/iosMain/kotlin/io/github/youndie/mutant/sample/IosBench.kt`,
  `sample/src/desktopTest/kotlin/io/github/youndie/mutant/sample/bench/FrameBench.kt`,
  `bench-android/src/main/kotlin/io/github/youndie/mutant/bench/android/BenchActivity.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/motion/MotionScene.kt`,
  `sample/src/desktopTest/kotlin/io/github/youndie/mutant/sample/MotionSceneTest.kt`, `scripts/motion-summary.py`,
  `scripts/motion-browser.mjs`

## Result, 2026-12-23

The scene is `sample/.../motion/`: eight pages a visit, 49 gestures, the kit's own components on the sample's ground under the
Tape. The host gives it a clock, a way to run once the frame has left the main thread, a door for touches and a place for the
log. `scripts/motion-summary.py` reads every host's file. Commands: `CLAUDE.md`, "The motion bench".

- **How a touch goes in.** On the JVM, iOS and in the browser through the root's `PlatformRootForTest`, reached from a modifier
  by Compose's internal `requireOwner`: a popup has a root of its own, and no public way leads to it. The compiler's warning
  about that is off for the sample alone. On Android, `dispatchTouchEvent` on the view that holds the target.
- **Android compiles the scene a second time**, from the sample's directory: the sample has no Android target.
- **What an interval is taken from**, printed in every log: one frame callback to the next, on the main thread (the JVM's event
  thread, `requestAnimationFrame`, the display link, Choreographer). No host sees a frame that its render thread, GPU or
  compositor shows late.
- **What the app does, not a finger**: the snackbar, a card tuning in and out and the end of a refresh. The log says of these,
  the tooltip, and the two settling drags, that it cannot tell whether they landed; of every other touch it says, and one that changed
  nothing makes its row void. `MotionSceneTest` plays a visit on the test's clock and fails on one; aimed past the drawer's
  third row, it failed.
- **A reader's mistake, found on the first runs**: the interval the first event falls in was charged whole, so a page still
  loading gave a press 3.2 s. What came before the event is now left out, and a page settles from the end of its first frames.
- **The reader is tried** on 13 made-up runs in `make check`, one for each verdict and each edge.

**The runs**, on the M1 with nothing building, [`logs/b-216/`](../../logs/README.md). All three are short of D27's three processes
and 60 gestures, so they say that the bench works and fill no cell:

| Host | Visits | Blank page | Late frame called missed | Not held |
|---|---|---|---|---|
| JVM, a window | 3 | 16.67 ms, holds | 3 of 3 | venom, pull to refresh, sheet, drawer |
| Headless Chrome | 11 | 16.66 ms, holds | 11 of 11 | the first press alone, 334 ms |
| iOS simulator | 3 | 16.67 ms, holds | 3 of 3 | venom, scroll, menu, screen change, sheet, drawer, keyframe loss |

- **Runs beside another project's tests are worthless**: the same scene read 510 ms for the first venom on the JVM then, and 57 ms
  with the machine quiet. The blank page did not always show it: in Chrome it held while the first venom read 1.3 s.
- **The collector**: 1 to 9 ms stopped a gesture on the JVM and under 3 ms on the simulator, over a window of a second or more.
- **Time.** A visit is 74 s; 11 of them, 21 to 32 counted gestures a kind, 13.5 min. 60 a kind in 10 minutes cannot be: the windows
  alone, 1 s after each gesture's last event, are 20 minutes for twenty kinds. A baseline is three runs, 41 minutes a host.

## Question

**The Android host has not run**: no phone is attached and this Mac has no emulator. It builds, minified as it would be
installed. With the Pixel 6a on the cable, `scripts/device-bench.sh install`, then `scripts/device-bench.sh motion
logs/b-216/<date>-pixel-6a-frames.csv 3`; if the blank page holds, the late frame is called missed and no gesture reads void, this is
done. What is asked of the owner is the phone. [B-218](B-218-the-browser-bench-in-safari-and-on-windows.md) needs only the
browser's half and no longer waits for this.
