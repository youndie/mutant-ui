---
id: B-259
title: "Buds set out in the order they are laid out"
status: done
priority: P1
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-259 — Buds set out in the order they are laid out

Found by the full check of [B-242](B-242-the-old-screen-leaves-by-a-mosaic.md), 2026-12-24: `MorphBudTest` failed once, "frame 25: 1 pieces, then 3", and passed
alone. The fault is [B-237](B-237-bodies-bud-and-return.md)'s and was on `main`.

- **What was wrong.** Several bodies of one neighbour set out 40 ms apart, and each took its turn as it could first be drawn. Where the
  first frame does not wait for a body, as in the browser, that is the order they happened to be built in. The same button split into
  its four in another order on every first visit; the test, which is in that order too, met one where two tore in one frame.
- **The decision.** The bodies that come together get their turns as they are laid out. The first of them that can be drawn starts the
  cascade, and each is due 40 ms after the one before it in that order. One built after its time goes at once.
- Rejected: waiting for the first to be built, which would hold three ready bodies for one; taking the test alone off the order,
  which would leave the fault on the site.

- AC:
  - in the browser's way of drawing, with nothing kept from an earlier visit, four bodies come home 40 ms apart in the order they are
    laid out, on every visit
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantBud.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/MorphBudTest.kt`

## Result (2026-12-24)

`BudCascade` in `MutantBud.kt`. Six first visits in one process, before: the first tear at frame 25 to 30 and the second at 30 to 34, films up
to 9 638 px apart in a frame. After: twelve visits in two processes, 27 and 34, and not a pixel apart. Where the first frame waits for
its bodies, as on the desktop and the phones, nothing changes.

Test: `MorphBudTest`, «in the browser too they set out in the order they are laid out», red on the code before. Not looked at in a
real browser.
