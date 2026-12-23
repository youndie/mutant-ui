---
id: B-251
title: "In the browser a body's next instance does not step back a tick"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-251 — In the browser a body's next instance does not step back a tick

Seen while building [B-228](B-228-the-continuity-gate.md)'s gate, when its builds were let run late: a body given focus, or losing
its signal, drew its frame of 375 ms after that of 500. In the browser a body that changes is built between frames together with
its first frame, for the tick it was asked at (B-162); a build that outlasts the tick arrives with a frame of the tick before,
while the instance it replaces has gone on. B-220 holds the time per instance, so it does not see it.

- **The decision.** `FrameMemo` keeps the time per body, not per instance; an instance that comes with an older frame waits, the
  body it replaces standing in for it, until its frame of the present tick is built.
- The gate waits for the builds, so that its pictures are the same on any machine, and does not hold this: it needs its own test,
  with builds let out late by hand.

- AC:
  - focus, a lost signal and a changed size, each with the build let out one and two ticks late: the drawn time never goes back;
    fails on the code before
  - nothing is built in a frame in the browser that was not before
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/DrawnTimeTest.kt`
