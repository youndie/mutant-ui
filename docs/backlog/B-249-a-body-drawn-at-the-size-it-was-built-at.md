---
id: B-249
title: "In the browser a changing body is never drawn at another tick's size"
status: open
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
