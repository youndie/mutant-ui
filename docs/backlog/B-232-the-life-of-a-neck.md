---
id: B-232
title: "A neck catches, holds, tears and draws back"
status: open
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
