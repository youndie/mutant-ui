---
id: B-275
title: "A menu comes out of the button that opened it"
status: open
priority: P3
size: L
stage: stage-8-morph
blocked_by: [B-240]
---

# B-275 — A menu comes out of the button that opened it

From [B-238](B-238-components-that-morph.md). A menu is a popup, a window of its own (D10), so no neck can be drawn from the page into it.

- **The decision.** The popup draws the neck and a copy of its anchor's body over the anchor, in register, as it draws the page's
  Tape ([B-197](B-197-the-tape-over-every-layer.md)). A copy one pixel or one frame off is worse than the mosaic a menu has now, and where a popup
  is a window of the system only a phone shows it. So it waits for [B-240](B-240-the-morph-on-every-platform.md)'s runs.
- What stays: the venom inside the menu is the design's own.

- AC: a strip of the way in, out and turned back; the copy in register on Android and iOS, looked at on the phones; in the
  continuity gate.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantMenu.kt`
