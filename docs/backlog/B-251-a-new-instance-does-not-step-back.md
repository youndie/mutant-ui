---
id: B-251
title: "In the browser a body's next instance does not step back a tick"
status: done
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

## Done, 2026-12-24

`FrameMemo` keeps the time per body: `drawnAt` answers for whichever instance is asked for. An instance that comes from between frames with a
frame older than the body has drawn goes through `inTime` before it is taken: the frame of the present tick is built for it, between frames too,
and the one it replaces stands for it. That one builds nothing more of its own the while, so it has at most one frame under way and the second round
is the last. A resting frame built in the frame is of no earlier time either, whoever asks for it.

**Held by** `LateInstanceTest`: focus, a lost signal, wider words and a changed size, alone and in a group, asked for at phases of the tick, the new
body's build half a tick, one and two ticks late, the builds after it on time and late too. Focus, the lost signal and the two sizes were run on the code
before and fail there (a frame of 375 ms after that of 500). No body is drawn from a frame built in the frame but the one that tears, which is by
paths, and none stands still afterwards.

**Found on the way, the same step** with nothing late: a body that has just cooled goes on with its last hot frame, up to 42 ms ahead of the resting
tick, and another instance of it then went back to that tick. The same test holds it.

**The film was at fault three times**, each found by a mutant that lived. Holding up every build alike, it stood the old body still too: it holds up the
new body's alone now (`Take.slow`). A build asked for as another ended was taken for that one going on, and was there at once. And the words that
were to widen filled the slot whatever their size.

Nine hand mutants, seven killed, beside a green control. Alive: the later frame of the resting tick alone, which in those 42 ms costs a build in the
frame and no step back; and the condition a body keeps its hot frame by, which is from before.

Not looked at in a browser: the builds are let out late by hand. What the one more frame costs the browser's thread was not measured; it is built
only where the instance came late.
