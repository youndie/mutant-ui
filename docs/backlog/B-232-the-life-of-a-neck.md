---
id: B-232
title: "A neck catches, holds, tears and draws back"
status: done
priority: P1
size: M
stage: stage-8-morph
blocked_by: [B-233]
---

# B-232 — A neck catches, holds, tears and draws back

A smooth minimum alone is a function of the gap: bodies part exactly where they met, and a pair resting at that gap would
join and part with the boil. Liquid does not. It jumps across late, holds on as it is drawn out, thins, snaps, and both
ends spring back.

- **The decision.** Each pair in reach has a state on the screen's clock: apart, catching, joined, tearing. They catch at
  the group's spacing and tear at 1.6 of it, so nothing hangs on the edge. Between, the neck is a strand of the
  generator's own (`unequalCapsule`, as the drips), its width falling with the gap so that its area holds. Torn, two stubs
  draw back into their bodies in the venom's manner over 240 ms, the brief's longest disturbance, with one overshoot, and
  a drop may be left to fall.
- **Every moment follows from the pair's gap and the time since its last event**, as every transition of the kit does; a
  reversal goes on from the picture shown (B-171).
- Under reduce motion a pair is joined or apart, at once.
- The numbers 1.6 and the drop are designed here (D15); the owner sees them in B-239's scene.
- Rejected: a spring simulated frame by frame: it depends on the frame rate and cannot be tested in closed form.

- AC:
  - a body drawn from joined to torn and back at 60 and 120 Hz, and with a 100 ms frame anywhere: no edge moves in a frame
    further than its curve allows (B-228's third rule)
  - held at any gap from 0.8 to 1.8 of the spacing for 10 s, a pair changes state at most once
  - the finger reversing at every 16 ms of a tear shows no jump
- From [B-231](B-231-the-joined-field.md): before the neck stands, and as a gap in it shuts, the joined line itself moves by
  up to 2.5 dp for a quarter dp of the gap. The catch and the tear are to cover that too, or the first criterion fails.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Transitions.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyMoves.kt`

## Result, 2026-12-24

Two bodies of a group catch when the gap between their slots falls under the spacing, hold on by a strand as they are drawn
apart, and tear at 1.6 of it. Held at any gap a pair changes once at most: the two gaps are 9.6 dp apart at a spacing of 16.

**One number a pair**, its neck's life, from 0, apart, to 1, joined (`NeckLife`, `gen/Neck.kt`): a closed form of the time since
its last event, which starts from the life on the screen, so a finger may turn it back at any moment. It drives two things:

- the pair's share of the join's radius, so the smooth minimum of [B-231](B-231-the-joined-field.md) comes and goes in time and not
  in the frame the bodies touch;
- the strand, two halves of `unequalCapsule`, each its own body's, along the middle of what faces, or from corner to corner. To
  life .5 they reach for each other, from there they thicken. It is laid over the join as a drip is, with no noise.

**The numbers, all designed here (D15)**, in `gen/Neck.kt`, kept as they are by the owner on 2026-12-24 ([B-239](B-239-the-morph-in-the-sample.md)):

| What | Number |
|---|---|
| catches under, tears at | the spacing, 1.6 of it |
| a catch | 200 ms, ease-out |
| a tear | 240 ms: drawn back by 0.7 of it, then one spring out to .22 of the life |
| the strand's radius | 0.2 of the spacing at a gap of one spacing, by the inverse of the gap; never under 0.1 |
| the strand's half, torn | no longer than 0.8 of the spacing |

**At once, with no catch and no tear**: under reduce motion, on a paused or held clock, and for bodies laid out near each other
in one frame. A body that gets its slime back (after «нет сигнала», a success, a slide or a mosaic) catches from nothing.

**No drop falls.** The decision allowed one. No body would draw it once it is past both bodies' images, and a group that drew it
would be the second owner of a shape [B-233](B-233-mutant-morph-group.md) did without.

**How far a line moves in a frame**, at 60 Hz, six pairs on five sides: 4.0 dp at most at a gap that stands and under a slow finger;
7.75 with a finger that brings them together at 6.35 a frame, 15.25 with one that takes them apart at 9.69. `NeckTest` holds
0.2 dp a ms and 2.5 for the step of a line that shuts, at 60 and 120 Hz, with a frame of 100 ms, which the clock takes as 50, and
turned back at every 16 ms of a tear. In the continuity gate «bodies joined and parted» stays as it was, and «neck torn and
caught» is new, from 14 to 32 dp and back, with no `Cut`.

**Twenty mutants made by hand**: sixteen killed, five of them by tests written for it: an arm at rest that shows, a neighbour from far
that joins at once, a tear let go out of reach, a frame nobody asks for, an image that ends before the strand. The other four were
code nothing needed, and it went. No mutation run of `mutationTest`: it takes hours (B-215).

**Looked at** in a render of a resting pair, a pair in error and a pair in success: joined, drawn out, just torn, drawn back. The error's
shifted outline is stroked with round joins on a joined body, whose lines end against each other at turns a mitre would draw out.

**Left**: a body moved by an offset past its size and 64 dp stops drawing, and keeps its half of a strand if it was torn then. It is
older than the group and not of it: [B-255](B-255-moved-by-offset-a-body-stands-still.md). In the browser the pair is drawn by paths until
[B-234](B-234-the-joined-body-by-the-shader.md).
