---
id: B-279
title: "The first menu of a page opens within the bar"
status: open
priority: P1
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-279 — The first menu of a page opens within the bar

The first menu a page opens held the main thread for 255 ms in Chrome and 277 ms in Safari on the M1, and 47 to 64 ms in the Pixel's Chrome; it is the one cell
Chrome on macOS does not hold. It is not in every process: one of Chrome's three runs had it. On the JVM the first menu is a frame of 83 ms.

In round two Safari's three first menus took 29 ms at worst, so it comes and goes there as well: a page is to be opened many times before anything is said.

- **To find first**: what runs in that frame. Candidates, none measured: a popup's own window and its first composition, text laid out for the first time, a
  GPU program the warm-up of [B-227](B-227-gpu-programs-before-the-gesture.md) does not reach.
- AC: ten fresh pages in Chrome and three in Safari on the M1: the first menu within 3 T in each; `scripts/gpu-programs.mjs` still finds no program linked in a gesture.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantMenu.kt`
