---
id: B-285
title: "A card's first press links a GPU program"
status: open
priority: P3
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-285 — A card's first press links a GPU program

`node scripts/gpu-programs.mjs` finds one program linked inside a gesture where [B-227](B-227-gpu-programs-before-the-gesture.md) left none: `8fae3d74`, in the first press of a card or, on a slower page, of
the list item after it. It fills a path's wedges into the stencil and has an empty fragment shader, so it links in 0.6 to 0.9 ms on the M1, and `COLD=1`, which marks a program by its
colour, cannot make it new. What it costs where compiling is slowest, through Direct3D, is not known ([B-254](B-254-the-warm-up-on-windows.md)).

- **To find first**: which draw it is, and since which commit. The steps' paths go through the atlas or the CPU; this one goes to neither.
- **The decision.** A step of `ProgramWarmUp` for it, as for the rest.
- AC: `scripts/gpu-programs.mjs` finds no program linked inside a gesture and exits 0; no step links one that nobody draws with.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.kt`, `scripts/gpu-programs.mjs`
