---
id: B-261
title: "A pulled tongue keeps its outline and its drips between ticks"
status: done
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

## Result (2026-12-25)

The surface is told how many times its slot's size it is drawn at now (`stretch`), and draws its instance there as B-225 draws a size on the
move. The tongue's layer keeps one scale for both sides, that of the short tongue under 40 dp.

- **Numbers**, on the desktop's JVM. Pulled at 0.8 px a ms, six keys, 60 and 120 Hz, by paths and in the browser's way, on time and three frames late: 36 films.
  The outline, 2.5 px of its own, was 5.5 to 6.6 px at its widest in every one; now it is within half a pixel of 2.5 in all of them.
  The drips changed their length by more than 2 px between two ticks in 49 frames of the 84 while the finger pulls, and now in none. Let go, the tongue
  boils and is another picture, as it was before.
- **What a frame costs**, on the M1, 120 Hz, medians of 400 frames, two runs each in turn: between ticks 0.63 and 0.64 ms before, 0.87 and 0.88 after by paths;
  0.57 before, 0.75 and 0.76 after in the browser's way. A tick costs what it did, 2.7 ms by paths.
- **Not measured on the Pixel.** The second criterion waits for the device runs, and is written into [B-219](B-219-the-baseline-on-every-platform.md).
- The pill is still scaled between ticks: it is a clean body with no drips, and it leaves by shrinking whole.

Tests: `PullOutlineTest` (continuity gate), `StretchedSlotTest`. Eight faults put in by hand, all caught. No golden moved. Not looked at in a real browser or on a phone.
