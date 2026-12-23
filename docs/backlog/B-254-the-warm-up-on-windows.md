---
id: B-254
title: "The warm-up of GPU programs, measured on Windows"
status: open
priority: P1
size: S
stage: stage-7-smooth
blocked_by: [B-227]
---

# B-254 — The warm-up of GPU programs, measured on Windows

[B-227](B-227-gpu-programs-before-the-gesture.md) draws ahead every program the gestures were found to link in Chrome on a
Mac. Chrome on Windows compiles through Direct3D, slowest of the hosts: B-214 saw 100–400 ms a program on a loaded machine.
The Windows machine was not to be had when B-227 was built, so its half of the criterion is here.

- **The decision.** Measure first, by `scripts/motion-browser.mjs … windows`, the site before and after B-227 in a profile
  that has not seen it: the first run of each gesture, and the load. Skia may choose other programs there than on a Mac, so
  `linkProgram` is counted there too.
- A program B-227 does not draw ahead is added to its steps with the kind of draw it is found under. If a press soon after the
  load meets the warm-up for long, the steps are held while a finger is down, and go on after.
- Rejected: taking the Mac's numbers for Windows. The compiler is another one.

- AC: on Windows the first run of each gesture that starts after the warm-up has no interval over 3 T; what a gesture during
  it waits for, and what the load costs, are stated.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.kt`,
  `scripts/motion-browser.mjs`, `scripts/gpu-programs.mjs`
