---
id: B-223
title: "A pressed, pouring, sliding or hovered body stays on the shader"
status: open
priority: P1
size: L
stage: stage-7-smooth
blocked_by: [B-219]
---

# B-223 — A pressed, pouring, sliding or hovered body stays on the shader

In the browser a resting body is drawn by the shader and everything that moves is not: a press, a pour, a slide, a hover,
a loss of signal, an error and focus go back to paths (research D23). So at the touch itself the body's frame is built in
the frame, on the page's one thread, its contour marched and stroked by Skia, 12 times a second. The two ways of drawing
also differ: up to 0.59 % of pixels more than 32 levels apart ([B-132](B-132-the-shader-rounds-its-contour.md)), so the
edge changes in the frame of the press and again when the body cools.

- **The decision.** The shader takes the moving looks one at a time, dearest first by the baseline. The field already
  holds the bubbles, the held drops and the tremble, and the fill's boil is a uniform, so a press needs the running mosaic
  alone; a slide is a transform of the same brush; a pour is a second colour above a front, handed over as the flow lines
  are.
- What stays on paths is named, with its share of the bench's time.
- B-132 is the other half: once both ways round alike, a hand-over that remains shows nothing.
- In the phone's Chrome a pressed card is the dearest look of all, 7 % of a press's frames missed: [B-290](B-290-a-pressed-card-in-the-phones-chrome.md) asks it to hold.
- Rejected: building hot frames ahead: the heat of the next tick is not known until it comes.

- AC:
  - no switch of the way of drawing at a press, a release, a hover, a pour or a slide in the browser: no frame of a press
    changes more pixels on the outline than the tick beside it
  - the shader's parity tests cover each look taken, at 0.5 %
  - on the Pixel 6a in Chrome, B-245's press, pour and slide rows are no worse than before and the item states by how much
  - the shader's change is looked at on the phone before it merges (B-167)
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyShader.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`
