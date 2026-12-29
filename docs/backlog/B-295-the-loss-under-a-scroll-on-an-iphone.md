---
id: B-295
title: "The keyframe loss under a scroll in an iPhone's browser"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-295 — The keyframe loss under a scroll in an iPhone's browser

Read in the first run of the motion bench in the iPhone 17's browsers ([B-219](B-219-the-baseline-on-every-platform.md), 2026-12-29). **A list scrolled while the loss runs misses 4.6 % of its intervals in Safari and 3.8 in Chrome**; the bar is 2.

- **It is each step of the loss.** Late intervals come every 116 to 134 ms from the loss's start to its end, 26 to 30 ms long, and the page's thread works 14 to 18 of them. The frames between are cheap.
- **The first step is dearer**: 43 to 48 ms on a page's first loss, 31 on the others.
- The Pixel's Chrome and Safari on the M1 hold the kind.
- **To find first**: what a step does there. [B-145](B-145-the-keyframe-losss-steps-off-the-slow-path.md) and [B-88](B-88-keyframe-loss-copies-the-whole-picture.md) say what it was made of on the Pixel; WebKit's cost of a texture handed over is not known. Safari on the Mac can be sampled, at an iPhone's size and density.
- Rejected: fewer blocks or longer steps, a simpler picture.

- AC: in the iPhone's Safari and Chrome, three runs each, `KeyframeLossUnderAScroll` held; no golden moved.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantKeyframeLoss.kt`
