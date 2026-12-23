---
id: B-220
title: "In the browser, a released body steps back to its picture from before the press"
status: done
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

## Result, 2026-12-23

- **A body knows the time it last drew** (`FrameMemo.drawn`, `drawnAt`), whoever built that frame. `FrameAhead.take`
  hands over no frame from before it. A body that has cooled goes on drawing its last hot frame, its fill at rest, until a
  resting frame of a later time is there; that hot frame is already built, so nothing is built in the frame.
- **The 42 ms step back is closed too**, on every platform. It was there at a press: in 42 ms of every 250 the hot tick's
  time is the earlier one. The hot frame is then built for the time last drawn. The engine steps back there, so this is a
  departure (research D22); no golden or parity cell sees it, as they draw at frozen times.
- **A clock that stands** (the pause, a dialog's hold) has no next tick to wait for, so a body cooled under it gets its
  finished resting frame at once, built in the frame.
- **Pixels**, the probe of the finding on the fix ([the run](../../logs/b-220/2026-12-23-press-release-after.log)): in the
  browser's way the two frames after cooling change 24 and 321 pixels, where they changed 926 and 983; at t = 4880 the
  body is its unpressed twin to the pixel. The desktop's way is as it was: 335 and 318.
- **Tests**, `DrawnTimeTest`: a press at 16 phases of the two ticks, a second's press at three, a hover, a dialog's hold
  and a body scrolled off and back, each in both ways of drawing; the time drawn never goes back, and in the browser no
  resting frame is built in a frame once the body has cooled. With the old candidate taken every one of them fails; with
  the hot tick's own time the phases fail; without the kept frame the second's press fails.
- **Seen and not changed**: a body back on the window after some time off it, one taken back from the pool (B-156), and one
  going back to a recent instance (B-162) still draw their old frame first and the present one a tick later. The time
  goes forward, but the picture changes more than a tick's worth. [B-228](B-228-the-continuity-gate.md) is to say how much.
- **Not run**: a real browser. The browser's way is drawn here on the desktop test runtime.
