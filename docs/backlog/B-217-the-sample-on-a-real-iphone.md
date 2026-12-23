---
id: B-217
title: "The sample on a real iPhone, at 120 Hz"
status: question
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

## Question

For the owner. Two things only they can give:

1. The iPhone 17 connected by cable and unlocked, for about ten minutes. After the first install a free team's app is also
   trusted by hand: Settings, General, VPN & Device Management.
2. A yes to registering `io.github.youndie.mutant.sample` with their Apple developer team, which `profile` does through
   Xcode. On a free team the profile lives seven days and is asked for again after that.

Then: `scripts/iphone-bench.sh profile`, `show`, `show Demo`, `run logs/b-217/<date>-iphone.log`.
