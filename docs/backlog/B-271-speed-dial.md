---
id: B-271
title: "A FAB whose actions bud out of it"
status: wip
priority: P2
size: M
stage: stage-8-morph
---

# B-271 — A FAB whose actions bud out of it

From [B-238](B-238-components-that-morph.md). A screen with three to five things to make has one FAB and nowhere to put them: an
application opens a sheet for a list of four words. The stage of [B-239](B-239-the-morph-in-the-sample.md) splits a FAB into four, but with
offsets, keys and focus done by hand.

- **The decision.** `MutantSpeedDial`: a FAB and a column of icon buttons over it, in a group of its own. Pressed, the actions bud
  out of the FAB, the nearest first, 40 ms apart; picked, pressed again, by Escape or by the system's back they go back into it.
- **It takes the FAB's room alone.** The actions stand outside of it, so opening moves nothing on the screen.
- **It is not modal**: no scrim, and the screen's clock runs. Rejected: a popup, which no neck can be drawn into (D10), and a
  scrim, which would make a list of three into a dialog.
- The application holds `expanded`, as a menu's.

- AC:
  - strips of the way out, back and turned back half-way, looked at in both themes
  - in the continuity gate with no cut
  - opened, walked and closed by the keyboard; focus goes back to the FAB; a reader hears whether it is open
  - on its way an action takes no press, and closed there is none to find
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSpeedDial.kt`, `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantIconButton.kt`
