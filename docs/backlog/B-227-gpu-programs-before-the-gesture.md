---
id: B-227
title: "GPU programs compile before the gesture that needs them"
status: open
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

- AC: no program links inside the first run of any gesture in Chrome on the Mac; on Windows the first run of each gesture
  has no interval over 3 T; the load is no longer than before by more than the item states.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.kt`,
  `mutant-core/src/wasmJsMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.wasmJs.kt`
