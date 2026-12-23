---
id: B-222
title: "A moving sheet, drawer, dialog, snackbar and slider do not recompose"
status: open
priority: P1
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-222 — A moving sheet, drawer, dialog, snackbar and slider do not recompose

Six components read `clock.frame` in their composition while they move, so the component's whole body is composed on every
frame of the move: the sheet (`MutantBottomSheet.kt:190`), the drawer (`MutantNavigationDrawer.kt:197`), the dialog
(`MutantDialog.kt:174`), the snackbar (`MutantSnackbar.kt:132`), the slider (`MutantSlider.kt:201`) and pull to refresh
(`MutantPullToRefresh.kt:199`). The tabs' bar, the navigation pill and the venom read it in draw or layer lambdas and do
not. At 120 Hz the cost doubles, and it falls in the frames that already compose the overlay's content.

- **The decision.** What a move changes is a place, an alpha or a clip, so it is read where it is used: `graphicsLayer`,
  `drawBehind`, or placement. Composition hears only of the ends: shown, gone, taken by a finger. `MutantTune.composed`
  already does so, through a derived state.
- The slider's handle carries its number, so its value's text still composes when the number changes, not on each frame.
- Rejected: `derivedStateOf` around the position (it changes on every frame).

- AC:
  - a count of compositions through each of the six moves, drag included: at most 3 a move, whatever its length; each test
    fails on the code before
  - `MotionEveryFrameTest` and the drag tests stay green: the move still advances on every frame
  - the pictures of every frame are the same as before (a per-frame comparison over one run of each)
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantBottomSheet.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantNavigationDrawer.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantDialog.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSnackbar.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSlider.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`
