---
id: B-296
title: "The first menu of a page in an iPhone's browser"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-296 — The first menu of a page in an iPhone's browser

Read in the first run of the motion bench in the iPhone 17's browsers ([B-219](B-219-the-baseline-on-every-platform.md), 2026-12-29). **The first menu a page opens has a frame of 79 ms in Safari and 106 in Chrome**, 277 ms after the tap; later ones have none over 27. In Safari the first press on a card has one of 78 ms as well.

- **It is the page's thread**: 70 and 97 ms of its work in that frame.
- **It is once a page**, so either a GPU program that is linked there and that `ProgramWarmUp` does not know ([B-227](B-227-gpu-programs-before-the-gesture.md)), or code that WebKit compiles when it first runs, which nothing of the kit can ask for ahead but by running it.
- **To find first**: which of the two. `linkProgram` hooked in Safari on the Mac, as `scripts/gpu-programs.mjs` does in Chrome; if nothing is linked in that window it is the code.

- AC: in the iPhone's Safari and Chrome the first menu and the first press have no interval over 3 T, in three runs each.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.kt`,
  `scripts/gpu-programs.mjs`

## Looked for on the Mac, 2026-12-29

- **It is no GPU program**: with `linkProgram` hooked in Safari on the M1, one visit of the motion bench links 60 to 65 programs, none inside a gesture.
- **On the Mac it does not come back by itself.** With every call of WebGL's and of the page's hooked, the first menu had a frame of 72 and 73 ms at the very same place, 281 ms after the tap, in two visits; in a third under Instruments and in two plain ones it had none. No hooked call was in it: it was the page's own code.
- So it is to be looked at on the phone, with Safari's inspector from the Mac, and needs one lent.
