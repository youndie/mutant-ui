---
id: B-249
title: "In the browser a changing body is never drawn at another tick's size"
status: done
priority: P1
size: S
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-249 — In the browser a changing body is never drawn at another tick's size

[B-228](B-228-the-continuity-gate.md)'s gate found it, in the browser's way of drawing only: the pull-to-refresh's tongue and pill
swell and shrink back as they go. They are built at a whole size once a tick and scaled between (`BuiltShape`). On a tick the
scale changes at once to fit the new build, but the browser goes on drawing the old one until the new is ready (B-162): the old
body at the new scale is, for a frame or longer on a slow machine, up to 25 px too large.

- **How far depends on the shape** ([B-233](B-233-mutant-morph-group.md), 2026-12-24, on `main`). Of twelve keys at 120 Hz ten went 1 to 4 px over the
  gate's 40, which had held by the key the call's place in `Movements.kt` happened to give. The gate now names its key.

- **The decision.** The scale belongs to the body that is drawn, not to the one asked for: the surface tells the size of the
  instance it draws, and the scale is taken from that. Then a late build costs a coarser outline, not a jump.
- Rejected: building at one size and scaling throughout: the drips and the outline's width would scale with it.

- AC:
  - pulled, refreshed and let go in the browser's way at 60 and 120 Hz, with the builds on time and three frames late, with a dozen keys: no frame
    leaps; the gate's two `B-249` lines are gone
  - no golden moves
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`

## Result (2026-12-24)

A body whose owner gives it a new size at every tick says so (`fitted`, the tongue's and the pill's). While the size asked for is not built,
the instance it has is drawn at that size, so the owner's scale is right for what is drawn.

- **How it is drawn there.** The decision said by a scale. Tried first, it left a fault with the builds three frames late at 60 Hz: ink gone
  at once, 29 to 30 px, in 10 keys of 12. A tongue built at 10 dp and shown at 34 had its drips and its outline three times their own, until the next build.
  So a slime body is stretched as [B-225](B-225-a-body-whose-size-moves.md) stretches one: its drips and outline stay as they are. The clean pill, which has no drips, is
  scaled.
- **Builds are taken in turn.** A build for a new size used to take the place of one under way; where each takes longer than a tick, the
  body would have kept its first size's to the end. Now the one under way is taken, then the latest asked for.
- **Numbers.** A dozen keys, 60 and 120 Hz, on time and three frames late, 48 takes of each movement. Before, every key failed in all three: by 43 px at
  worst past the threshold, 45 let go short of it, 31 refreshed. After: nothing in 144 takes. The gate's two lines are gone, and with them `Cut.browserOnly`.
- **The gate's pull never refreshed.** It ended at 72.6 dp of the 74 it takes. It now pulls to 82, and `PullLateBuildsTest` holds both ends.

Tests: `PullLateBuildsTest` (continuity gate), `FittedBodyTest`, `BuildsInTurnTest`. Ten faults put in by hand, nine caught; the tenth, a late body's
layers not built ahead with its frame, changes no picture, only builds that frame once more. No golden moved. Not looked at in a real browser.

Found on the way: [B-260](B-260-the-desktop-suite-fits-its-heap.md), [B-261](B-261-a-tongue-keeps-its-outline-between-ticks.md).
