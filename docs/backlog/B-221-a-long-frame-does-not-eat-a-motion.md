---
id: B-221
title: "A long frame does not eat a motion"
status: done
priority: P0
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-221 — A long frame does not eat a motion

The kit's clock steps by the time since the last frame, up to `MAX_STEP_MS` = 1000 ms, the engine's number. A motion
starts in the frame that composes it, which is the heaviest one, so the frame after it arrives late and the motion has
already run. After a 100 ms frame, B-151's first visit to a tab, a 330 ms slide `1 − (1 − p)²` has covered 51 % of its way
in one step, and tune-in's 107 ms first mosaic is all but over before it was seen. After 330 ms the motion is a cut. That
is a jump at any frame rate the rest of the motion keeps.

- **The decision.** The clock steps at most 50 ms a frame. A stall then delays a motion instead of swallowing it: after
  the same 100 ms frame the slide has gone 28 %. Down to 20 frames a second time is real; below that the kit runs slower
  than the wall clock, which on a machine that slow reads better than cuts. Nothing in the kit tells the wall time: the
  clock drives pictures only.
- Rejected: a start of its own for each motion (some fifteen followers would each need the rule, and a stall in the
  middle would still cut); no cap for the Tape alone (its band would jump down the screen for the same reason).
- Not covered: gestures, which follow the finger and not the clock; the carousel, whose scroll runs on Compose's `tween`
  and is given its own cap or moved to the kit's clock here.

- AC:
  - on a hand-driven clock with one 100, 300 and 1000 ms frame placed at the start and in the middle, no motion of
    [B-245](B-245-the-bar-for-smooth-motion.md)'s list moves further in a frame than 50 ms of its curve
  - tune-in shows both of its mosaics after a 300 ms first frame
  - no golden or parity cell moves (they are frozen)
  - the departure from the engine's 1000 ms is a line in the research document
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/clock/MutantClock.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantCarousel.kt`

## Result, 2026-12-23

- **The clock's cap is 50 ms** (`MutantClock.MAX_STEP_MS`), before `speed`, for the Tape's time too. The engine's is 1000;
  the departure is in research D6 and `MutantClockTest` holds the engine's step below 50.
- **The carousel keeps Compose's `tween`**, run on `SteadyFrameClock`: Compose's frames with the same cap. Its fling after
  a drag is the pager's own and is not capped, as a gesture's end.
- **Tests**, `LongFrameTest`: 19 kinds of movement on frames given by hand, one of 100, 300 or 1000 ms right after the start
  or in the middle. From it on each draws, to the pixel, what it draws where the frame took 50 ms. Each kind is also
  compared with itself unstarted, as a body boils at rest: the first version pressed beside the carousel's card and
  sent the press to a card that did not listen, and passed. A body appearing shows both mosaics after a first frame of
  300 ms.
- With the engine's cap back all three tests fail, on every kind their messages reached before they were cut; with the
  carousel on Compose's own frames its two fail, 23 000–33 000 pixels off.
- **Not in the test**: the tooltip, the keyframe loss, a release and a drag's settle. They read the same clock.
- **What it costs**: under 20 frames a second movements last longer than their numbers say. Not looked at on a device.
