---
id: B-244
title: "A key moves the slider on the slide curve"
status: done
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

## Result

### 2026-12-24

An arrow, Home and End start the slider's own glide: 330 ms, `(1 − p)²` of the way left, the handle boiling, the fill behind it and
the new number in it from the first frame.

- **Held down**, the glide is aimed anew at each repeat from where the handle is drawn. At a repeat every 32 ms it runs about five
  values behind, never back, and closes up in the 330 ms after the last value.
- **The impulse** of 0.8 is given by a key at the end it points to, while the handle rests there. On its way to that end the handle
  boils already, and a kick would only make its colour jump.
- **Under `steppedMotion`** a key lands in its frame with the impulse, a key in the middle of a glide included, as it did; under
  reduce motion it lands, and there is no impulse.

Designed here (D15): that a key pressed again on the way to the end gives no impulse. Every other number is the slider's own.

Tests, `SliderGlideTest`: the key case is rewritten as six. An arrow, End and Home on the curve at each frame of 16 ms, boiling; the
picture new on every frame at 60 and 120 Hz over the first three quarters of the time, past which the curve takes less than a pixel;
the number in the first frame; a key repeated every 32 ms across the range and past its end; a key at either end; `steppedMotion`. The
drag's case takes the handle out of a key's glide too, and the reduce motion's presses keys. In the continuity gate "slider by a key"
has lost its cut of 48 px, and "slider by a key held" is new. Looked at frame by frame in both ways of drawing. Twelve mutants by hand,
the code before among them, all killed. No golden moved.

Not looked at in a real window, where the system sets the repeat.
