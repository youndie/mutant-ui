---
id: B-244
title: "A key moves the slider on the slide curve"
status: open
priority: P1
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-244 — A key moves the slider on the slide curve

The owner, 2026-12-23, on [B-229](B-229-which-steps-of-the-design-stay.md): a step by a key glides 330 ms as the slider's other moves do. Since
[B-182](B-182-the-slider-moves-by-itself-on-a-slide.md) it lands in its frame with a heat impulse of 0.8 (the designer's
answer 4).

- **The decision.** The `keyed` exception goes: an arrow, Home and End start the same glide, and the handle boils while it
  runs. The number is the new one from the first frame. A key held down re-aims the glide at each repeat from where the
  handle is drawn, so it follows a little behind and closes when the key is let go.
- **The impulse stays** where it says something the glide does not: a key at the end of the range, which moves nothing.
- Under `steppedMotion` a key lands in its frame with the impulse, as the answer has it; under reduce motion it lands.

- AC:
  - an arrow, Home and End at 60 and 120 Hz: the handle moves on every frame, none further than the curve allows; fails on
    the code before
  - a key repeating every 33 ms across the range: no frame moves back or leaps, and it rests on the last value
  - a drag that starts during the glide takes the handle where it is drawn
  - `SliderGlideTest`'s key case is rewritten, with this item named
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSlider.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/components/SliderGlideTest.kt`
