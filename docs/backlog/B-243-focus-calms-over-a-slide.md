---
id: B-243
title: "Focus: the brackets at once, the drips over 330 ms"
status: done
priority: P1
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-243 — Focus: the brackets at once, the drips over 330 ms

The owner, 2026-12-23, on [B-229](B-229-which-steps-of-the-design-stay.md): the brackets come at once, the drips shorten over 330 ms. Today focus sets the body's
wear to 0.3 (`FOCUS_CALM`), another instance of the generator, so its drips and its outline jump in one frame, and jump
back when it goes; the designer's answer 3 had left focus a one-frame change.

- **The decision.** The brackets are in the focus's own frame: where the keyboard is must never wait. The contour goes from
  the one wear's field to the other's, a to b on the same slot, over 330 ms on the slide's curve, on every frame (D22).
  The two share a slot and a seed, so the drips draw up instead of one set giving way to another.
- **What has no in-between** (the mosaic, flow lines, speckle and dead pixels) changes on the first tick after the focus.
- Focus going through a row by a held Tab: each body goes on from where it stands (B-171).
- Under reduce motion, on a standing clock and under `steppedMotion` it is one frame, as designed.
- Rejected: generating an instance for each wear between, whose drips and lines come and go with the count.

- AC:
  - [x] focus in, out and turned back at every frame, at 60 and 120 Hz: the brackets whole in the first frame, no edge of the
    contour moving further than the curve allows; fails on the code before
  - [x] the clean zone, the slot and the words do not move; at both ends the body is the generator's own, to the bit
  - [x] goldens of focused bodies unmoved
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyTransitions.kt`

## Result, 2026-12-24

Any change of a body's wear goes over, not focus's alone: it is run as [B-225](B-225-a-body-whose-size-moves.md) runs another size. The
side cards of the carousel, worn at half of the middle one, take their wear the same way as the shelf turns.

The two wears of a body come from the same random streams, so they have the same drips, at the same places and as thick, and the
same mosaic; the drips' lengths, the wobble, the flow lines and the speckle differ. That decides how each goes:

| What | How | Why |
|---|---|---|
| Brackets | in the focus's own frame, and gone in the first without it | as decided |
| Drips | each one's length goes from the one wear's to the other's, 330 ms, `1 − (1 − p)²`, and it lives on as it goes | B-236's way, one set drawn up in the first half and the other let down in the second, would bare the side for a moment |
| Outline and highlight | between the two fields, as B-236's | |
| Mosaic, dead pixels | they are the same in both, and hold the outline square all along | under B-236's rule the side would round off and be squared again |
| Flow lines, speckle | the old until the first tick after the way starts, then the new, whole | as decided |
| Where it starts | in the first frame that has the calm body, a frame or two after the focus; until then the old one is drawn, brackets on | it was built in the focus's frame before, the coldest there is |

- **Gone again before the calm body is there** (Tab held down), the body stays as it was, and what was being built is let go. Without
  that the browser would have taken it a few frames later, for nobody.
- **At both ends** the picture is to the pixel that of a body that never moved. No golden moved.
- **With another size at once**, as a field that grows while it is focused, both go; the drips then by B-236's rule if the first size was
  still on its way.
- **In one frame, as before**: under reduce motion, on a clock that stands, under `steppedMotion`, for a body with no slime, and for one
  joined to a neighbour, whose neck it would drop ([B-256](B-256-a-body-keeps-its-necks-as-it-changes.md)).

Not looked at on a phone or in a real browser; the browser's way of drawing is held on the desktop.

Tests: `WearMorphTest` and, on the desktop alone for its length, `WearMorphEveryFrameTest`: the geometry at 60 and 120 Hz turned back
at every frame, no drip more than 0.6 dp past the curve; `FocusRunTest`; and "focus" in the continuity gate, its cut of 24 px gone. `SizeRunTest` held a focus with another size to one
frame and no longer does. `HotColourTest` counts the frames a press builds; its scene kept the keyboard's input mode, so the card it pressed
showed its focus and calmed as well, and it now has the mode a mouse's press leaves. Looked at frame by frame in both ways of drawing. Fifteen
mutants by hand, all killed; four lived at first, two of them because the test did not see the faint speckle.
