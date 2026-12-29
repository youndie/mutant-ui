---
id: B-295
title: "The keyframe loss under a scroll in an iPhone's browser"
status: wip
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

## Iteration 1, 2026-12-29: a step is worked out before its frame

**It shows in Safari on the Mac too**, once looked for: a step's frame has 7.4 ms of work there, a frame between two steps 3.0. In Chrome at an iPhone's size a step has under 3. WebGL's own calls are 0.3 ms of it, 19 textures handed over among them.

**What a step's frame does**: a step falls on the tick all the bodies on the screen take their next frame at ([B-250](B-250-the-keyframe-loss-heals-without-a-gap.md)), so the two add up. The loss's own part is the blocks pulled, the words' places put back, and the whole band's pixels stored one by one
for Skia: 1.5 ms for the 240 000 pixels of a Mac's window at 2x. An iPhone's band has two to three times as many.

- **The next step is known when the last is shown**, but for where the words stand, which a scroll moves. So its blocks are pulled and its pixels handed over between the two frames, and its own frame puts the words back and hands over those places alone. A step that is late is worked out in its frame, as the first is.
- **The picture is the same**: on the page in Safari, six losses of nine steps, the band beside one worked out the old way, every pixel alike at every step, all but the first of each ahead. `ImagePixelsTest` holds it, in the browser as well.
- **In Safari on the Mac**, in turn, two times each (`logs/b-295/`): 38 frames of over 5.5 ms of work, from 61 and 63; the rest of a step's work is the bodies' tick.

- [ ] in the iPhone's Safari and Chrome: to be read, the phone is the owner's to lend
- [x] no golden moved
