---
id: B-297
title: "A first visit in Safari waits for its GPU programs"
status: open
priority: P1
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-297 — A first visit in Safari waits for its GPU programs

Found while [B-296](B-296-the-first-menu-in-an-iphones-browser.md) was looked for, 2026-12-29. **On a machine that has not seen the site, the page in Safari on the M1 stands still for 7.7 and 8.6 of its first ten seconds**, two loads (`logs/b-297/`). It links 61 programs, and waits about 180 to 200 ms for each, 300 at most.
On a machine that has seen them it waits 10 ms in all. Chrome on the same Mac waits 2.9 to 3.3 s ([B-227](B-227-gpu-programs-before-the-gesture.md)).

- **It is once a machine, or a browser's update**, and it is the visit that says what the kit is like. A press in those seconds is answered after them.
- **Most of the wait is the warm-up's own**: B-227 draws every kind of draw once as the page loads, so that no gesture waits. In Chrome that costs 1.5 s; Safari pays two to three times as much for the same programs.
- **To find first**: which of the programs the first page needs and which only a later gesture; whether Safari compiles several at once when their status is not asked for (`KHR_parallel_shader_compile`), which Skia does not do of itself; and what an iPhone waits.
- **What could be done**, once that is known: the warm-up waits until the page has been still for a while, and stops for a press; or the page's script compiles the known sources ahead, side by side, in a context of its own, if the second link of the same source is then quick.
- Rejected: no warm-up in Safari: the first press, menu and loss would each stand still instead.

- AC: in Safari on the M1, every program new to the machine: a press in the first ten seconds is answered within 300 ms, and the longest frame is no longer than one program
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.kt`,
  `scripts/gpu-programs.mjs`
