---
id: B-243
title: "Focus: the brackets at once, the drips over 330 ms"
status: open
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
  - focus in, out and turned back at every frame, at 60 and 120 Hz: the brackets whole in the first frame, no edge of the
    contour moving further than the curve allows; fails on the code before
  - the clean zone, the slot and the words do not move; at both ends the body is the generator's own, to the bit
  - goldens of focused bodies unmoved
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyTransitions.kt`
