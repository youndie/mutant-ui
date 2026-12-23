---
id: B-217
title: "The sample on a real iPhone, at 120 Hz"
status: done
priority: P0
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-217 — The sample on a real iPhone, at 120 Hz

The kit has never run on an iPhone. The sample builds `iosSimulatorArm64` alone, and B-138's numbers are the Mac's
through the simulator. The owner's iPhone 17 has a 120 Hz screen, where every per-frame path of the kit runs twice as
often as in any measurement so far.

- **The decision.** `iosArm64` in the sample and a thin signed host for it, with the bench of
  [B-216](B-216-one-motion-bench-for-every-host.md) behind a launch argument, as `scripts/sim-bench.sh` has for the
  simulator. `CADisableMinimumFrameDurationOnPhone` is in the plist; without it iOS holds an iPhone at 60. The run's log
  states the interval the display link gave on the blank scene, so a 60 Hz run is not read as a 120 Hz one.
- [B-139](B-139-the-sample-under-the-status-bar-on-ios.md) is done in the same host: the sample stands under the status
  bar today.
- Signing and the phone are on this Mac; the owner unlocks the phone and trusts the profile.

- AC:
  - one command installs and opens the sample on the phone, another runs the bench and brings `frames.csv` back
  - the blank scene reads 120 frames a second, or the log says what held it lower
  - screenshots of the Components and Demo pages with fonts and bodies drawn, looked at
- Anchors: `sample/build.gradle.kts`, `scripts/sim-bench.sh`,
  `sample/src/iosMain/kotlin/io/github/youndie/mutant/sample/Main.kt`

## Iteration 1, 2026-12-23

Everything short of the phone, which was not connected.

- **The sample did not open on iOS 27 at all.** Built with Xcode 27, an app that keeps its window in the application's
  delegate is stopped by UIKit as it opens (`UIApplicationEvaluateRuntimeIssueForNoSceneLifecycleAdoption`), in the
  simulator as on a phone. The host now makes its window in a scene, and the bundle's plist declares one.
- **The host for a phone.** `iosArm64` in the sample; `scripts/iphone-bench.sh` with `profile`, `bundle`, `show [Demo]` and
  `run <log>`; the bundling it shares with the simulator in `scripts/ios-bundle.sh`. The phone's name and number never
  reach a log, which is public.
- **The log says what the screen gave.** Before and after a run: the most the screen can do, the heat, low power mode;
  after it: the display link's interval on Blank. In the simulator: 16.66 ms, 60 Hz, with the busy-wait control reading
  11 ms of work a frame for its 10.
- The frame bench is B-138's, by its launch argument; [B-216](B-216-one-motion-bench-for-every-host.md) widens it.
- [B-139](B-139-the-sample-under-the-status-bar-on-ios.md) is done.
- **Checked without a phone:** the executable links for `iosArm64`; the empty app `profile` builds is accepted by Xcode,
  built unsigned; `bundle` signs with a profile that is on this Mac for another app, and `codesign --verify --strict`
  takes the result; `show` and `run` with no phone, and `bundle` with no profile, stop and say what is missing.
  **Not checked:** asking Apple for this app's profile, installing, the console and the copy of `frames.csv` off a phone.
- None of the acceptance criteria is met yet: all three are about the phone.

## Result, 2026-12-23

The owner connected the iPhone 17 and said yes to the registration. `scripts/iphone-bench.sh profile`, `show`, `run` and `motion`
all ran on it, iOS 27.2.1; the phone only had to be unlocked. The profile runs out on 30 December 2026, and `profile` is run
again then.

- **One command opens it, another brings the frames back**: `show`, and `run <log>` or `motion <log>`.
- **The blank scene reads 120 frames a second**, 8.33 ms by the display link; heat nominal and low power mode off before and after.
- **Looked at**: the Components and the Demo page, under the status bar, with both fonts, the bodies with their outlines, the
  Tape, and a keyframe loss under way in the Demo.
- **A fault of the script, found here**: `devicectl` read `-motion` as its own `-t`. The app's arguments now follow `--`.

**The pages at rest**, 4 rounds of 5 s, the first left out ([`logs/b-217/`](../../logs/README.md)):

| Scene | Frames a second | Work p50 / p95, ms | Interval p95, ms |
|---|---|---|---|
| Blank | 120.0 | 0.6 / 0.6 | 8.3 |
| Ten cards | 119.7 | 0.5 / 6.7 | 10.3 |
| `ComponentsRest` | 112.0 | 1.0 / 10.5 | 13.6 |
| Components, clean signal | 119.1 | 0.0 / 9.5 | 10.1 |
| Components, reduce motion | 120.0 | 0.0 / 0.0 | 8.3 |
| `DemoPage` | 115.3 | 0.6 / 9.3 | 14.9 |
| Demo, Library / Recording / Settings | 113.5 / 119.1 / 120.0 | p95 8.8 / 5.7 / 1.3 | 13.7 / 10.7 / 8.3 |
| Control, 10 ms of busy-waiting | 90.0 | 10.0 / 10.0 | 13.2 |

The p95 of the work on the two fullest pages is over the 8.3 ms a frame has at 120 Hz: the ticks that rebuild the paths.

**The gestures**, [B-216](B-216-one-motion-bench-for-every-host.md)'s bench, 3 visits in one process, so no cell of D27's matrix. The
blank page holds, the late frame is called missed 3 of 3, every touch that can be checked landed. Not held at 120 Hz: venom (42.5 ms
at worst), sheet (49.9), drawer (41.6), menu (34.5 and 39.1 the first time), carousel (33.3 the first time), scroll, a screen change,
melt, tooltip, a card tuning in, drawer dragged and the keyframe loss (23 to 25 ms, 3 T). The baseline is
[B-219](B-219-the-baseline-on-every-platform.md).
