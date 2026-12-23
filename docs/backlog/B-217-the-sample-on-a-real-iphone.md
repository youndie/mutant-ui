---
id: B-217
title: "The sample on a real iPhone, at 120 Hz"
status: open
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
