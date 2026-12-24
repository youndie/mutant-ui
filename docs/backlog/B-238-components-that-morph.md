---
id: B-238
title: "The kit's own components take the morph"
status: open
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
