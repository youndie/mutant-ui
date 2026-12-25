---
id: B-272
title: "A snackbar lifts the FAB and joins it"
status: done
priority: P2
size: M
stage: stage-8-morph
---

# B-272 — A snackbar lifts the FAB and joins it

From [B-238](B-238-components-that-morph.md). A snackbar at the screen's foot and a FAB in its corner want the same place. The kit says
nothing of it, so an application draws one over the other or moves the FAB by a number of its own.

- **The decision.** A place for both at the screen's foot: as the snackbar comes, the FAB goes up by its height and the gap
  on the snackbar's own curve; they are one body while they stand, and part as it leaves.
- Rejected: the snackbar budding out of the FAB. A message comes from the application, not from that button.
- A snackbar by itself stays as it is.

- AC:
  - strips of the way in, out and turned back half-way, looked at in both themes
  - in the continuity gate with no cut that is not the snackbar's own tune-in
  - at rest the snackbar's and the FAB's parity cells do not move
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSnackbar.kt`

## Result, 2026-12-25

`MutantSnackbarDock`: a FAB and a snackbar in one morph group at the screen's foot. The snackbar tells the dock how far out it is, and the
FAB's layer reads that, so both go by one curve and nothing composes for it.

What the design does not state (D15):

| What | Choice | Why this one |
|---|---|---|
| Between the two | 8 dp, joined over the group's 16 | the FAB stands on the bar as a drop does, and its drips run down over it, clear of the words |
| From the screen | 16 dp from the sides, 18 from the foot | the design's page has its snackbar there |
| Where it rides from | its height, the foot and 24 dp for drips | it is wholly under the foot before it sets out. In the design's 8 dp a strip of it showed at once |
| The FAB's way | the snackbar's height and 8 dp by the snackbar's own curve | the gap only closes, from 42 dp to 8, so neither ever touches the other |
| The dock's size | the FAB's, whatever stands in it | what is beside it does not move |

- **In the dock the snackbar does not tune in** (B-179, the designer's answer 1, holds everywhere else). A body in mosaics joins nothing, so the
  neck would come a third of a second after the bar, and go in one frame as the bar begins to leave. For the same reason a new
  message takes the old one's place in one frame.
- What sinks is cut at the dock's foot alone, so it may stand on a navigation bar; over the FAB nothing is cut.
- No parity cell and no golden moves: a snackbar by itself is what it was.
- Where it is given no width to go across, as in a row that scrolls, it is as wide as the wider of the two: the QA sweeps threw on it at first.
- What it leaves: the pace on phones and in a real browser is [B-240](B-240-the-morph-on-every-platform.md)'s. A `MutantSpeedDial` in it is
  lifted but joins nothing, its bodies being a group of their own.

Tests: `SnackbarDockTest`; one in `MoveCompositionsTest`; "a snackbar comes under a fab" in the continuity gate, with no cut; the QA
pass's sweeps. Looked at frame by frame in both themes, in and out. On the Components page the snackbar's section has one to try.
