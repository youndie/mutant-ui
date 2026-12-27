---
id: B-277
title: "A sheet and a drawer open without a long frame"
status: open
priority: P0
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-277 — A sheet and a drawer open without a long frame

On the JVM, on the M1, a sheet coming in takes one frame of 85 to 114 ms in all 33 visits of [B-219](B-219-the-baseline-on-every-platform.md)'s round, and a
drawer one of up to 58 ms in 29; the frame is the event thread's own work, not the collector's. It is not the first opening alone: every later one costs
the same. In Safari a sheet's opening misses 4.3 % of its intervals. In Chrome on the same Mac both hold.

- **To find first**: a profile of that one frame. A sheet's body is the largest the kit draws, and nothing of it is kept from the opening before, or is not found.
- **The decision.** Opened again, a panel draws from what its last opening left. Opened for the first time, its body is built off the frame, as the
  browser's is, and the panel sets out once it is there.
- Rejected: a coarser field for a large body, which changes its picture.

- AC:
  - `:sample:motionBench` on the M1, three runs: `Sheet` and `Drawer` held, the first run included
  - the continuity gate is green with no new `Cut`
  - the sheet's and the drawer's goldens do not move
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantBottomSheet.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantNavigationDrawer.kt`
