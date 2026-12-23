---
id: B-227
title: "GPU programs compile before the gesture that needs them"
status: done
priority: P1
size: M
stage: stage-7-smooth
blocked_by: [B-218]
---

# B-227 — GPU programs compile before the gesture that needs them

[B-214](B-214-the-first-loss-compiles-ahead.md) found that a first keyframe loss stopped the page for 450–1016 ms on a
loaded machine while Skia compiled its programs, and warmed those of the loss and the mosaic. The kit's other first times
were not counted: a first press (paths under a clip), a first pour, the venom's goo (a blur and a colour matrix in a
layer of its own), a tune-in's mosaics, a dialog's scrim, and the pull's fade in a saved layer.

- **The decision.** Count, then warm. B-214's hook on `linkProgram` runs over each gesture of the motion bench in a fresh
  page; each program that links in a gesture's frame is drawn ahead by `warmClipPrograms`, with the kind of draw it was
  found under. Chrome on Windows is measured beside the Mac, as Direct3D compiles slowest.
- Safari, the iPhone and the desktop have no such hook: there the first-run row of B-245 tells whether there is anything
  to warm, before anything is built.
- Rejected: warming every combination of draw and clip: on Windows the warm-up itself would then stall the load.

- AC: no program links inside the first run of any gesture in Chrome on the Mac; the load is no longer than before by more
  than the item states. The Windows half, no interval over 3 T in a first run, is
  [B-254](B-254-the-warm-up-on-windows.md)'s: that machine was not to be had.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.kt`,
  `mutant-core/src/wasmJsMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.wasmJs.kt`,
  `scripts/gpu-programs.mjs`

## Result (2026-12-23)

`node scripts/gpu-programs.mjs` plays one visit of the motion bench in a fresh headless Chrome with `linkProgram` hooked
and puts each program down to the gesture it linked in. On an M1, 1280 × 727:

| | Before | After |
|---|---|---|
| Programs linked inside a gesture, at 2x | 30 of 58 | 0 of 61 |
| The same at 1x | 28 of 56 | 0 of 60 |
| Waited for in the 4 s after the first page with bodies opens, its first two presses included, compiled on this Mac before | 16–19 ms | 26–35 ms |
| The same, never compiled on it (`COLD=1`) | 1.5–1.7 s | 2.9–3.3 s |
| The longest frame of that page, never compiled | 1.2–1.4 s | 0.5 s |

- **What was found**, by gesture, at 2x: the first press of a card 4 and of a button 3, the choices' melting 3, the switch 1,
  the venom 8, the navigation's pill 4, a card tuning in 2, the pull 2, a scroll 1, the sheet 1, the drawer 1.
- **What was built.** `ProgramWarmUp` in place of `warmClipPrograms`: a list of steps, one a frame, each a draw of the kind
  and under the clip a program was found with, in the first body whose square is in the window. B-214 drew everything in one
  frame, which is the 1.2–1.4 s above.
- **A program once compiled is cheap to link again.** macOS keeps what it compiled across Chrome's profiles, so the same
  page waits about 1 ms a program on a second run and about 75 on a first, 226 at worst. `COLD=1` makes every program new to the machine.
- **The load's price.** On a machine that knows the programs, about 15 ms over twenty-odd frames. On one that does not,
  about 1.5 s more of waiting, spread over the 4 s after the first body shows, no frame of it over 0.55 s.
- **What is left.** With `COLD=1` the venom's first run waits for nothing, where it waited for 561 ms, and so do the melting,
  the switch, the pill and the rest. A press within those 4 s meets the warm-up: the bench presses its first card a second
  after the page opens and waited 1.2 s in all through it and 0.9 s through the next press, against 0.2 s and 1 ms before.
  That is once a machine, on a page not yet
  seen; whether it matters where compiling is slowest is B-254's question.
- **Tried and dropped**: every kind of draw under every clip, which linked 46 programs no gesture uses. The item had refused
  it, and the count agreed.
- Two draws of one kind may take different programs: fills on the pixel grid and off it, a circle whose width and height
  differ in a float's last bit. The steps' comments say where that decides how a draw is written.
- Safari, the iPhone and the desktop have no hook. Their first runs are rows of
  [B-219](B-219-the-baseline-on-every-platform.md)'s table.
