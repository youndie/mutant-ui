---
id: B-277
title: "A sheet and a drawer open without a long frame"
status: done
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

## Iteration 1, 2026-12-27

**What the frame is.** Where a first frame waits for its body's build (B-149: the JVM, Android and iOS), a panel's opening frame stands for as long as its largest body takes,
and nothing is kept between openings: the pool of bodies that left the screen (B-156) is the browser's alone. Not waited for, the same frame is the browser's.

**The fix** is the decision's second half, and it serves later openings as well as the first: `SetOut`. The panel stands past the edge until its bodies are built, at most 12
frames, and the frame that finds them there starts the way in. A panel shut before that is gone at once. Pooling was not needed for it and is not turned on: it holds memory.

The longest of an opening's first six frames, ms, on the M1 with no window (`:mutant-core:panelBench`, [logs](../../logs/README.md)):

| Panel | First, before | First, after | Later ones before: median, longest | After |
|---|---|---|---|---|
| Sheet, 390 dp | 291 | 215 | 61, 64 | 15, 20 |
| Sheet, 1280 dp | 114 | 15 | 109, 157 | 13, 16 |
| Drawer, 390 dp | 72 | 43 | 53, 56 | 13, 53 |
| Drawer, 1280 dp | 56 | 14 | 53, 56 | 16, 21 |

The first opening on a 390 dp sheet is the process's first too, the JVM still cold. One of the drawer's openings after the fix has frames of 53 and 24 ms, unexplained;
a download was being unpacked beside the run.

**A test on a clock of its own** sees the panel set out some frames later than it was opened, as the wait is the wall's: three of the kit's test classes now count their frames
under `LocalMutantTickWaits`, B-173's switch, under which a panel waits in its frame as before. A consumer's test that looks at a panel mid-way has no such switch; one that
looks at it standing open sees no difference.

Hand mutants, four of four killed by `PanelSetOutTest`: a body that does not ask, a way in not started anew, a panel shut early that is not gone, a panel that moves while it waits.

## Result, 2026-12-28

Three processes of eleven visits each, the floor holding in every one, by the bench as [B-276](B-276-the-bench-lets-go-of-a-played-page.md) left it. A gesture's longest interval, ms:

| Host | Gesture | Before: p95, longest, first | After |
|---|---|---|---|
| JVM, M1, a window | Sheet | 105, 107, 114 | 28, 31, 30: held |
| | Drawer | 46, 60, 58 | 27, 46, 26: held |
| Android, Pixel 6a | Sheet | 163, 176, 178 | 20, 26, 18: held |
| | Drawer | 152, 158, 151 | 38, 48, 21: held |

"Before" on the JVM is [B-219](B-219-the-baseline-on-every-platform.md)'s first round, when the bench still held every page; on the Pixel it is the mended bench at `e7f18f0e`. iOS waits
in the same way and has the same fix; it was not measured.

- [x] `Sheet` and `Drawer` held on the M1 over three runs, the first run included
- [x] the continuity gate is green with no new `Cut`. Its films wait for a build in the frame (`LocalMutantTickWaits`), so they do not see the panel standing at the edge:
  `PanelSetOutTest` does
- [x] no golden moved

**The same wait is likely behind more of the Pixel's red**: what it still does not hold is what brings new bodies in (a screen, a menu, a card, a dialog, a snackbar, rows under a
fling), and each of those has its first frame wait for them. A panel could stand past the edge; these cannot, so they are another item's.
