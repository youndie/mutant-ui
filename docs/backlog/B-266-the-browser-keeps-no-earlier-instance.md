---
id: B-266
title: "In the browser a body takes back an instance it had before"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: [B-251]
---

# B-266 — In the browser a body takes back an instance it had before

Read in the code while doing [B-251](B-251-a-new-instance-does-not-step-back.md), not measured. [B-162](B-162-a-surface-keeps-its-recent-instances.md) has a
surface keep the last three instances it held, so that a navigation bar's three clean zones are built once. They are put by in `BodyKeep.of`. In
the browser an instance of another signature is not taken through it: `HeldInstance.buildOffFrame` ends in `HeldInstance.of`, which lets the
one before go. So there nothing is ever put by, and a body given focus and rid of it, or a bar whose pill goes to an end and back, is built whole
each time, some milliseconds of the one thread.

- **The decision.** What `buildOffFrame` takes replaces the held one through `BodyKeep`, which puts that by. One taken back comes with a frame of
  some time ago: it goes through B-251's `inTime`, for the frame of the present tick, and the body it replaces stands for it until then.
- Rejected: taking it back at once with a frame built in the frame, which is what B-162 is against.

- AC:
  - a test that counts the instances built as the browser draws: focus given, taken and given again builds two; fails on the code before
  - the drawn time never goes back, by `LateInstanceTest`; nothing is built in the frame
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`
