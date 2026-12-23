---
id: B-241
title: "A pressed body's colour changes on every frame"
status: open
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
