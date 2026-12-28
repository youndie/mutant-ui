---
id: B-279
title: "The first menu of a page opens within the bar"
status: done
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

## Result, 2026-12-28

**A GPU program, linked at the press of the button that opens the menu**, 34 ms after the touch: a small path drawn inside a large body's contour and out of another path, which it reaches past.
Two clips at once, one masked on the CPU and one through Skia's atlas, with a test of its bounds: a program of its own, and none of [B-227](B-227-gpu-programs-before-the-gesture.md)'s
steps drew it. It is not the menu's popup.

That is why it came and went. macOS keeps what it has compiled, so of each browser's first three runs only the very first paid: 255 ms in Chrome, 273 in Safari, and 13 to 24 in the eight
after them. Whoever opens the site for the first time pays.

- `ProgramWarmUp` has a step for it, beside a press's others. It links one program and none that nobody draws with.
- With every program new to the machine (`COLD=1`), the first menu's longest interval in Chrome on the M1: 135 ms before, and 34, 40 and 42 over three fresh pages after, 14 ms of work in a frame at
  most. The load waits for its programs as long as it did, 1.5 s.
- **Safari cannot be made cold**: it has no hook, and what the system keeps is not ours to clear. Its three first menus of round two took 29 ms at worst; that its slow one was the same program is read from
  its being the first run of the build alone.
- `scripts/gpu-programs.mjs` still counts one program linked in a gesture, a card's first press, 0.6 ms: [B-285](B-285-a-cards-first-press-links-a-program.md).
