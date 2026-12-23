---
id: B-220
title: "In the browser, a released body steps back to its picture from before the press"
status: open
priority: P0
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-220 — In the browser, a released body steps back to its picture from before the press

Found on 2026-12-23 while filling this stage, in the browser's way of drawing on the desktop test runtime. A card is
pressed at about 2.3 s and let go two seconds later. When it has cooled, at t = 4752 ms, it draws the picture an
unpressed twin of it drew at t = 2384…2496 ms, and at t = 4880 the right one: for one tick, 125 ms, its drips stand 2.4 s
in the past, then jump. 926 and 983 pixels change in those two frames, against 335 and 318 on the desktop's path, which
draws the right picture at once ([the run](../../logs/b-220/2026-12-23-press-release.log)).

- **The cause.** `FrameAhead.take(orEarlier = true)` hands over the latest frame done for the instance *at or before* now
  (B-155), with no limit on how long before. The frame prepared for the tick after the press is never drawn while the body
  is hot, waits in `job`, and is the latest when the body rests again. The longer the press, the further back the jump.
- **The decision.** The first resting frame after a hot spell is not taken from before it: a frame older than what the
  body last drew is no candidate. The body goes on drawing its last hot frame until the next resting one is built, which
  keeps B-155's rule that no resting tick is built in a frame.
- Rejected: dropping the job at the press alone: a hover, a hold by a dialog and a body scrolled off and back leave an old
  frame the same way.
- To look at in the same change: at rest the time is floored to 125 ms, hot to 83.3, so a body that cools may step back by
  up to 42 ms on every platform.

- AC:
  - a test in the browser's way: through press, hold, release and cooling, the time of the frame drawn never decreases;
    it fails on the code before
  - the same for a hover, for a dialog's hold and for a body off the window and back
  - no resting tick is built in a frame (`TickFramesAheadTest` and its kin stay green)
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`
