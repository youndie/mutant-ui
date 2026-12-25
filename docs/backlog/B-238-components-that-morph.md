---
id: B-238
title: "The kit's own components take the morph"
status: done
priority: P2
size: L
stage: stage-8-morph
blocked_by: [B-235, B-236, B-237]
---

# B-238 — The kit's own components take the morph

A group and a key are tools; what makes the kit feel liquid is its own components using them where a user already expects
one thing to come out of another.

- **The list, in order**, each its own pull request with its strips:
  1. **the FAB and its actions**: a new speed dial, three to five round bodies budding from the FAB;
  2. **a row of icon buttons and buttons**: a toolbar's group that is one body at rest and parts where one is pressed;
  3. **the snackbar and the FAB**: a snackbar that comes under a FAB lifts it and joins it while it stands;
  4. **the navigation bar and a FAB over it**;
  5. **the menu and the tooltip out of their anchors**;
  6. **a button or FAB that becomes a sheet, a dialog or a search bar** by `morphKey`;
  7. **pull to refresh**: B-105's two bodies replaced by one that changes.
- **The menu's trap.** A popup is a window of its own (D10), so no neck can be drawn from the page into it. The popup draws
  the neck and a copy of its anchor's body over the anchor, in register, as it draws the page's Tape (B-197).
- **A sheet or a dialog is a window too**: a key in the page's group is not seen in it. The sixth needs what the first body showed
  handed over between roots, with its place on the window ([B-236](B-236-one-body-becomes-another.md)).
- **What stays**: the venom of the segmented button, menu and drawer is the design's own and is not replaced.
- Every one is behind the component's default only after the owner has seen it; the design draws none of these, so a
  component whose rest changes is a recorded departure (D20).
- Rejected: all at once.

- AC: per component, a strip of the way in, out and turned back; parity and goldens at rest unmoved or in the departures
  registry; B-228's sweep and B-245's bar with it in; the owner's word on each.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantIconButton.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSnackbar.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantMenu.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`

## Decided, 2026-12-25

The owner left the choice per component to this session («Сам прикинь и делай»). The measure for each: does one thing already
come out of another there, and does the morph say so better than what the kit does now.

| Component | Decision | Why |
|---|---|---|
| the FAB and its actions | taken, [B-271](B-271-speed-dial.md) | the actions come out of the FAB, and the kit has nothing for it |
| a row of icon buttons | no component | a `MutantMorphGroup` round a `Row` is one body at rest already. Parting it at a press would move an icon under the finger |
| the snackbar and the FAB | taken, [B-272](B-272-snackbar-under-a-fab.md) | today a snackbar covers a FAB, and an application moves one of them by hand |
| the navigation bar and a FAB | not | nothing moves there. A join that stands for good welds the screen's own action to the navigation |
| the menu | later, [B-275](B-275-menu-out-of-its-anchor.md) | a popup is a window of its own; its neck needs a copy of the anchor in register, which only a phone can show |
| the tooltip | not | a hint is read, not reached; 330 ms of slime in front of it is a delay |
| an icon button and a search bar | taken, [B-273](B-273-icon-button-becomes-a-search-bar.md) | both stand on the page, in one group |
| a button and a dialog | taken, [B-274](B-274-button-becomes-a-dialog.md) | the dialog answers the button, and goes back into it |
| a FAB and a sheet | not | a sheet is dragged and thrown down past the screen's foot; there is no way from there back into a FAB |
| pull to refresh | not | [B-105](B-105-tongue-becomes-the-pill.md) made it one shape, and refused one body for the parity it would cost; that holds |

- **Each is asked for**: a new component, or a parameter that does nothing by default. So nothing a consumer has changes, and no
  rest of the design moves. The owner's word on the look of each comes after it is built.
- **Corrected**: a sheet and a dialog are not windows. They are drawn in the page's own root, over it, with a clock of their own;
  what a key has to cross there is two clocks and two groups, not two roots. A menu and a tooltip are popups, as said above.
