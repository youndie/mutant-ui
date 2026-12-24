---
id: B-246
title: "The venom takes hold and lets go over frames, not in one"
status: done
priority: P1
size: M
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-246 — The venom takes hold and lets go over frames, not in one

[B-228](B-228-the-continuity-gate.md)'s gate found it: a selection flowing from one item to another (segmented button, menu,
drawer) moves smoothly but for two frames, at 60 and at 120 Hz alike. About 160 ms in, the lash that reaches the new item
becomes a neck of its full width at once, 26–27 px of ink in one frame; about 435 ms in, what is left on the old item is let go at
once, 21 px. Turned back, the first is crossed again; turned
back in that very frame, the neck shows for one frame and is gone.

- **The decision.** Both are the engine's own thresholds (`gen/Transitions.kt`: a lash becomes a neck past `pa`, and the old mass goes past `pd`), so this is a departure
  (D20) with its `asDesigned` switch: the neck swells from the lash's width, and the old mass thins to nothing, each over about 80
  ms (designed here, D15) on every frame. The times and the shapes before and after stay the engine's.
- It is next to [B-233](B-233-mutant-morph-group.md)'s group, whose bodies join and part without a threshold: if that lands first, the
  venom may take it instead.
- Rejected: moving the thresholds nearer; the step only comes at another moment.

- AC:
  - the gate's three `B-246` lines are gone and it is green, turned back at any frame too
  - a golden of the venom at rest, before the take-hold and after the let-go does not move
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/VenomRun.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Transitions.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/Movements.kt`

## Result

### 2026-12-24

The engine changes the venom's shape at once at three moments, not two. Each now goes over 80 ms (0.111 of the run,
`VENOM_OVER`), eased at both ends:

| Moment | The engine, in one frame | Here |
|---|---|---|
| 144 ms, and each thin lash at its own up to 307 ms | the lash is a neck, with the new mass whole at its tip | the lash widens into the neck; the mass grows from nothing |
| 423 to 475 ms, by the slot's sides | what is left of the old window is gone; the strands are thinner at one end | it goes along with the tail and is drawn into its round end |
| 576 ms | the new window is full, and the neck's flare at its edge is gone | the flare narrows |

The third was under the gate's allowance at 60 and at 120 Hz: up to 12 dp at the flare in one frame. It is the same threshold of the
same shape, so it goes with the others.

- **The switch** is `venomShapes(over = 0.0)`, which is the engine's to the digit and the default, so the generator's goldens and the
  venom's parity cells compare what they did. The kit passes `VENOM_OVER`. Outside the 80 ms after each moment the two are the same.
- **Under `steppedMotion`** the venom steps at 24 a second as designed, with the engine's shapes.
- **Turned back**, it plays the same shapes the other way, so nothing is crossed at once that way either.

Not taken: [B-233](B-233-mutant-morph-group.md)'s group in the venom's place. It would replace the design's tentacles rather than smooth
them.

Tests: `VenomLeapTest` halves each five-hundredth of the run down to a ten-millionth, on to the half that changes more, for six moves
and three seeds. Where the engine changes 151 to 3922 px of the drawn shape at once, the kit changes at most 5 px, and 70 along the edges as the old
window lets go. What else leaps, by up to 7 px, is a strand folding over itself, which the engine's does at the same moment.
`VenomOverTest` holds the shapes to the engine's before, between and after the changes, and under steps. In the continuity gate the
three venoms have lost their cut of 30 px. Each was also turned back at every frame from 1 to 46 at 60 Hz, once, with no violation. Looked
at frame by frame in the segmented button and the drawer. Thirteen mutants by hand, all killed; five lived at first, until the test
narrowed the moments down. No golden moved.

Not looked at on a phone or in a real browser.
