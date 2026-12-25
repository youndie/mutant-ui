---
id: B-272
title: "A snackbar lifts the FAB and joins it"
status: open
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
