---
id: B-222
title: "A moving sheet, drawer, dialog, snackbar and slider do not recompose"
status: done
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
- Anchors: `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/MoveCompositionsTest.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/PanelDrag.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantBottomSheet.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantNavigationDrawer.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantDialog.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSnackbar.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSlider.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`

## Result, 2026-12-23

The place, the alpha and the size are read in layers and placement. Composition hears of phases through `MutantClock.heard`, a derived
state that looks at every frame while a move runs and is silent while its answer is the same. The sheet and the drawer share `PanelSlide`.

Frames in which the component's most composed function ran, over one filmed move at 120 Hz:

| Move | Before | After |
|---|---|---|
| Sheet up | 41 | 1 |
| Sheet dragged and let go | 68 | 2 |
| Drawer in | 41 | 1 |
| Drawer dragged and let go | not taken at 120 Hz; 35 at 60 Hz | 3 |
| Dialog in | 25 | 1 |
| Snackbar in | 30 | 1 |
| Slider to a value the app sets | 41 | 2 |
| Slider dragged past 12 values | 28 at 60 Hz | 14 |
| Pull, let go, refreshing | 62 | 3 |

`MoveCompositionsTest` counts by the compiler's trace markers, every composable of the component's file at 60 and 120 Hz; its ten
tests all fail on the code before. Two exceptions to "3 a move", both of shape and not of place:

- the slider composes once more for each value it passes, since its handle carries the number;
- the tongue's and the pill's bodies are built anew once a hot tick while they grow (D6), as before.

**The pictures**, 138 takes and 6187 frames of the code before and after: the moves at 60 and 120 Hz, by paths and by the browser's shader,
turned back, with a long frame, stepped, under reduce motion, and gestures that catch, close and pick. Two runs of the old code
gave the same frames to the pixel. The comparison is not exact, in two ways:

- **A hot body's colour now steps on the hot tick** in a dragged panel, on the slider's handle and on the tongue, as on every other body.
  It changed on every frame only because the whole component was composed and drawn again. That is
  [B-241](B-241-a-pressed-colour-on-every-frame.md)'s subject, which is raised to P0 for it.
- **With the heat switched off in both**, 462 frames differ, all in the smoothing of edges and of the speckle: at most 356 pixels of a frame
  by more than 8 levels of 255. A resting body is drawn from an image when it stands on whole pixels and by its paths or
  shader when it does not (B-117), and it is now drawn when its tick comes, not again on each frame of the move. No edge, word or
  place moved.

The comparison caught two faults on the way, both fixed: a panel let go stood where the finger left it,
since its layer had looked before composition started the way back, and the tongue was built out of its tick as a pull was let go.

The continuity gate failed once on this item's code, by a pixel, and not for it: the sheet's unkeyed button had another seed, and the
code before fails the same way with the same seed. The button is given its old seed, the allowance is as it was, and the gate's
dependence on seeds is [B-253](B-253-the-gate-passes-by-its-seeds.md).
