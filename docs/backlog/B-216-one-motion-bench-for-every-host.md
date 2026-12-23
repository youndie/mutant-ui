---
id: B-216
title: "One motion bench that runs every gesture on every host"
status: open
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
  `bench-android/src/main/kotlin/io/github/youndie/mutant/bench/android/BenchActivity.kt`
