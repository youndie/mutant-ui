---
id: B-261
title: "A pulled tongue keeps its outline and its drips between ticks"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-261 — A pulled tongue keeps its outline and its drips between ticks

Seen in the frames of [B-249](B-249-a-body-drawn-at-the-size-it-was-built-at.md), 2026-12-24, on every platform. Between two ticks the tongue is scaled by its layer to the gap's exact size. In a
quick pull it goes from 10 dp to 34 within one tick, 83 ms: its outline and its drips swell to as much as three times their own and are
back at the tick. No edge leaps further than the gate allows, but it is to be seen, as a pulse.

- **The decision.** Between ticks too it is stretched as B-249 stretches a late one, and as [B-225](B-225-a-body-whose-size-moves.md) does any body whose size moves: the outline's width and the
  drips' length are its own at every frame. The layer keeps the scale only under 40 dp of gap, where the short tongue grows whole.
- Rejected: building at every frame, which is what the tick is there to spare (D6).

- AC:
  - pulled at 0.8 px a ms at 60 and 120 Hz, by paths and as the browser draws, the outline's width stays within half a pixel of its own from 40 dp of gap on
  - what a frame of the pull costs on the Pixel is measured before and after; no golden moves
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MorphTurn.kt`
