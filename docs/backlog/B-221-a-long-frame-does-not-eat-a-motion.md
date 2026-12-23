---
id: B-221
title: "A long frame does not eat a motion"
status: open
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
