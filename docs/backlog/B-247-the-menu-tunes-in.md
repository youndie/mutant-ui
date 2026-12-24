---
id: B-247
title: "The menu tunes in and out as every other body does"
status: done
priority: P1
size: S
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-247 — The menu tunes in and out as every other body does

[B-228](B-228-the-continuity-gate.md)'s gate found it: the menu is the one body that comes and goes whole in one frame. The tooltip, the
dialog, the snackbar and a card tune in by the designer's answer 1 ([B-179](B-179-bodies-tune-in-as-they-appear.md)); the menu's «at once» was
designed here (D15) before that answer, and nothing since has looked at it.

- **The decision.** It tunes in over 320 ms and out over 160, by the same `MutantTune` as the tooltip: the plate's two mosaics, then
  the plate with its words. It takes a press from its first frame, as it does now, and closing never waits for the picture.
- Under reduce motion and on a standing clock it comes and goes at once, as now.
- Rejected: sliding out of its field, which nothing in the design does for a body in a popup.

- AC:
  - opened, closed and turned back at every frame: the steps of the answer and nothing else; the gate's `B-247` line becomes the
    answer's own
  - an item is chosen by a press in the menu's first frame; Escape and a press outside close it at any step
  - the menu's goldens do not move
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantMenu.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantTooltip.kt`

## Result

### 2026-12-24

The menu tunes in over 320 ms and steps out over 160, through the tooltip's host (`MutantTuned`): the plate and the chosen row's window each
show their own mosaic, as the dialog and its action do, and the words come with the third step. `MutantDropdown` does the same, being
made of it.

Designed here, as the answer does not say (D15):

- **Closing hands over at once.** From the frame it closes in, the popup holds neither the keys nor the presses beside it, so the anchor has
  its focus back and a press on the screen lands, as before. A press on the leaving menu itself is swallowed for its 160 ms.
- **It leaves with the rows it had.** A consumer may close it because its rows are gone; the picture that leaves is still the menu's.
- **The caller's `modifier` is on what holds the menu**, as `MutantAppear`'s is: what it draws does not tune.
- **Opened again half-way**, it goes on from the picture it shows, and its chosen row has the keys again.

Under reduce motion and on a standing clock it comes and goes at once, which is also how its parity cells and goldens see it: none moved.

Tests: `MenuTuneTest` (a press in the first frame; Escape and a press outside in the first frames, at each mosaic and at rest; the leaving
menu deaf, and gone at 160 ms; the two mosaics' pictures; the rows it had; reduce motion). The gate's `B-247` line is the answer's
own cut, the steps at 0, 107 and 214 ms in and 0, 80 and 160 out; it was also turned back at every frame of the first 340 ms at 60 and 120 Hz,
once, with no violation. Eleven mutants by hand: ten killed. The one that lives leaves the system's back to the leaving popup, which only
Android has (`dismissOnBackPress`); no test here runs there.

Looked at frame by frame on the desktop's renderer. Not looked at on a phone or in a real browser.
