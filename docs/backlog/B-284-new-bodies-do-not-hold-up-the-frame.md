---
id: B-284
title: "New bodies that come in do not hold up the frame"
status: open
priority: P0
size: L
stage: stage-7-smooth
blocked_by: []
---

# B-284 — New bodies that come in do not hold up the frame

On the Pixel 6a, natively, whatever moves bodies already there holds the bar, and whatever brings new ones in does not: a screen change (121 ms at worst), a menu (104), a card
tuning in (102), a snackbar (87), a fling (77), a dialog (66), and the first pull to refresh of a process (149)
([B-219](B-219-the-baseline-on-every-platform.md), round two). All of it is the main thread's work. On the JVM, iOS and Android the first frame of a body waits for its build
(B-149), and [B-277](B-277-a-sheet-and-a-drawer-open-within-a-frame.md) showed that for a sheet and a drawer this wait was nearly the whole of it.

- **To find first**, by a trace of each on the phone: how much of the frame is the wait, and how much is composing, laying out and drawing. Where it is not the wait, this item is not
  its cure, and the kind gets an item of its own.
- **The decision to test.** What comes in from under something waits under it, as the panels do: a screen, a card, a menu and a dialog tune in behind mosaics that need no body
  (B-180, B-242), so the steps can start on time and the bodies come when they are built. A row under a fling cannot wait unseen; for it, bodies are kept or built as the list
  prefetches it.
- [B-226](B-226-a-screens-first-visit.md) asks the same of one case, a screen's first visit in the phone's Chrome; whichever comes first reads the other.
- Rejected: a simpler picture while things move. The owner, 2026-12-27: not for now.

- AC:
  - on the Pixel 6a, natively, three runs: `ScreenChange`, `Menu`, `CardTunesInAndOut`, `Snackbar`, `Dialog` and `ScrollAndFling` held, or the trace says what else holds them
  - no body is missing from a frame in which its place shows: the continuity gate is green with no new `Cut`
  - no golden moves
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/SetOut.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/FirstBuilds.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantAppear.kt`

## Iteration 1, 2026-12-28

**What the frame spends**, read on the Android emulator with a meter in the kit for the reading alone: how much of a frame's work went on waiting for a body's build or building its frame,
three visits. The emulator adds some 10 to 20 ms of its own to a frame, so it is the first column that says something.

| The frame in which it comes | Bodies, ms | The whole of it | Bodies after |
|---|---|---|---|
| A card tuning in | 12 to 14 | 17 to 23 | 4 to 7 |
| A screen, forth and back | 11 to 14 | 18 to 21 | 5 to 7 |
| A snackbar | 6 | 9 to 10 | 2.5 |
| A dialog | 6 | 15 to 17 | 2 to 4 |
| A menu | 10 to 12 | 57 once a process, else 18 | as before |
| A fling, its worst frame | 12 to 27 | 18 to 37 | as before |

- **What was tested holds for four of the six.** A body that tunes in is hidden by mosaics for 213 ms, and they need none of it: its draw now goes by while its build runs, and the
  frame that shows it waits if it still has to. No picture changes. `HiddenBodyTest` holds it and fails without it.
- **A menu is another matter.** Its first frame is heavy with something else, likely its popup's window ([B-279](B-279-the-first-menu-in-a-browser.md) asks the same of a browser).
- **A fling** builds its rows as they come in, in the frame.

**On the M1's JVM in a window**, three runs beside B-278's three. The frame a screen comes in with has at most 20 ms of work, from 33. Intervals missed: a screen change 0.37 % from 0.97, a card 0.31
from 0.91. The step that shows the screen costs what it did.

The host holds 16 kinds of 20 there, from 19, and not by this change: a slide, a tooltip, a screen and a dialog have each one to three intervals over 3 T in the third run alone. In all but one the
thread did nothing and the collector little, 124 ms at the longest; the one, 74 ms of work, falls 490 ms into a screen change, where a frame has 0.2 ms at the median. So one run's verdict on this host
turns on what else the machine does, B-278's 19 as well.

**Left**: the Pixel's reading of the four; the rows of a fling; an item for the menu, if the phone says the same.
