---
id: B-264
title: "Closing a filmed scene threw once from inside Compose"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-264 — Closing a filmed scene threw once from inside Compose

In one full run of [B-256](B-256-a-body-keeps-its-necks-as-it-changes.md)'s branch (2026-12-24, `6867c979`) `Continuity1Test` failed with
`IllegalArgumentException: LayoutNode 2149 not found in RectList`, thrown by `RectManager.remove` from `LayoutNode.detach` as `film` closed its
scene. No picture was wrong. An application that takes a screen away would crash where the test did.

- **What is known.** It was one run. That commit had a group that placed itself again without end while a body was on its way, which is mended
  since; whether the two are one fault is not shown. Afterwards the gate passed four times, and the 13 movements of that test, filmed
  at random in four processes for a minute each way, did not throw once: 647 films with the fault put back, 631 without it. The full run
  had the browser's tests beside it, these had not.
- **What is not known.** Which movement it was: the test does not say.
- **The decision.** The gate names the movement and the take when a film throws, whatever it throws. Then the films are run beside a load
  until it comes, or for an hour; if it comes, a node that is placed or moved during the close is looked for on our side first.
- Rejected: catching it in `film`, which would hide a crash an application would have; running a failed gate again until it passes.

- AC:
  - a film that throws names its movement and its take
  - the cause is found, and mended here or written up as Compose's; or an hour of films under a load has none, and the item says so
- Anchors: `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/ContinuityTest.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/Film.kt`
