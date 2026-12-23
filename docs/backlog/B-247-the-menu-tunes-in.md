---
id: B-247
title: "The menu tunes in and out as every other body does"
status: open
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
