---
id: B-241
title: "A pressed body's colour changes on every frame"
status: done
priority: P0
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-241 — A pressed body's colour changes on every frame

The owner, 2026-12-23, on [B-229](B-229-which-steps-of-the-design-stay.md): the colour of a press moves on every frame, the shape keeps its tick. Today both are
taken at the hot tick, so a card's whole fill changes 5 times while it cools, 80–96 ms apart, and the first colour comes
about 110 ms after the finger ([the run](../../logs/b-220/2026-12-23-press-release.log)).

- **The decision.** The amber's share in `boilFill` is read from the heat at the frame's own time, in the draw. The field,
  the contour, the bubbles and the running mosaic stay on the hot tick (D6), so a frame between ticks paints the same
  paths in another colour and builds nothing. The words over the body (`inkOnBody`) follow the same heat.
- **The flicker** (0.2 lighter every 333 ms past half heat) is the boil's and keeps its step while the body is held. As
  written it also cuts out in one frame when the heat falls through 0.5, which would be the last jump left in a release:
  designed here (D15), its strength grows from 0 at heat 0.5 to the engine's 0.2 at 0.75.
- `steppedMotion = true` keeps the engine's steps, the flicker's included.
- Rejected: a shorter hot tick, which would build the field as often as the colour.

- AC:
  - from the press and from the release, at 60 and 120 Hz, the fill's colour changes on every frame while the heat does,
    and no step between two frames is larger than the heat's curve gives, the held flicker aside; fails on the code before
  - the first colour is in the frame after the press outside a scroll (inside one B-189's 100 ms hold stays)
  - frames built during a press are as many as before (counted)
  - the pressed goldens unmoved at full heat; any that moves is listed with this item and looked at
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyStates.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyHeat.kt`

**P0 since 2026-12-23.** [B-222](B-222-moves-without-recomposition.md) stopped composing the moving panels, the slider and pull to refresh on every
frame, which had also redrawn their hot bodies' colour on every frame. Until this item their colour steps on the hot tick too.

## Result, 2026-12-23

The fill of a hot body is read in its draw (`HeatMachine.fill`): on every frame while the heat moves, on the hot tick while the
body is held. The paths, the bubbles and the running mosaic are the tick's, and the words' ground follows the same fill.

- [x] The colour moves on every frame of the rise and of the cooling, and never further than the heat's curve gives. A card
  pressed at 60 and 120 Hz, by paths and in the browser's way, let go with the flicker dark and lit: `HotColourTest`
  finds nothing wrong; on the code before, 454 frames, with steps of up to 66 levels of 255 where 23 are the curve's.
- [x] The first colour is in the frame after the press. The browser's shader held the fill in its brush, so a body is drawn by
  paths from the frame of its press; its frame is built with them at once.
- [x] Frames of the body built over one press and release: 19 and 18 by paths at 60 and 120 Hz, 15 and 14 in the browser's
  way, the same before and after.
- [x] The goldens are unmoved, the pressed ones among them: none was recorded again.

**The colour stands for the last of the heat, as before.** The engine's amber is whole from heat 0.87 (`heat × 1.15`), so it does
not move for the last 42 ms of a rise and the first 63 ms of a cooling. That is the curve, and is kept.

**Designed here (D15), besides the item's ramp of the flicker:** a body let go keeps the flicker's phase it had, lit or dark,
and fades from it; an impulse keeps the phase it came in. Else the 333 ms step would fall inside most releases.

**The words of a drawer's row** turned dark and back in composition, which with the smoother ground made a fourth composed frame in
a drag, against B-222's three. They now read their colour in the draw (`rememberInkOnBody`).

**The gate's allowance for a hot fill** (125 levels) is as it was: brought down to the colour's own rate it stopped at the running
mosaic, whose blocks change on the tick and stay so. The colour is held by `HotColourTest` instead.

Not measured on a device: a pressed body is now drawn on every frame of its heat, not on twelve a second. In the film of ten
bodies pressed at once a frame costs what it did (4.2 to 4.3 ms on average on the Mac, drawn by the processor);
[B-219](B-219-the-baseline-on-every-platform.md) measures it on the phones.
