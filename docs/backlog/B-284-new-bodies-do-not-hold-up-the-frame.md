---
id: B-284
title: "New bodies that come in do not hold up the frame"
status: done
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

**Left** then: the Pixel's reading of the four, and the rows of a fling.

## Iteration 2, 2026-12-28: the phone, and a fling

**The Pixel's reading of the first part**, at `a81af59b`, with B-278's: 16 kinds of 20 held, from 9. A screen, a card, a snackbar and a dialog are. A fling is not (longest 141 ms, 2.81 % missed),
nor a keyframe loss (65 ms), nor a menu by one opening of 63 (78 ms). The carousel is void: one touch of 66 changed nothing.

**The meter on the phone** gave a fling's worst frame 46 to 50 ms of bodies in 51 to 56 of work, and a menu's 3 in 41. In the fling it was three things:

- **A new body built its first four ticks in the frame.** A frame ahead was let onto another thread only once the body's cache had all four boil phases, and only the frame filled them. The cache is
  now replaced whole and never changed, so any thread may fill it, and the next tick is built ahead from the first. The body's first picture is the one its build made, too, not one like it made again.
- **A row was built as it showed**, though the list had measured it 10 to 98 ms before. Nine tenths of a body need its size alone; only its mosaic and flow lines ask where the words are, which
  is known once it is placed. So that part starts at the first measure (`Priming`), whoever measures it.
- **The frame waited for a thread on a slow core**: the same card took 8 to 11 ms or 24 to 38. The rows of the grid are now shared, and a frame that would only wait takes what is left of them.

And a body's grid costs half of what it did, on every host and to the bit: 4.5 ms to 2.15 for a card on the M1. The lower half computed the warp's noise a second time, the boil's noise hashed its
corners for every node, and the edge's was computed deep inside the body, where nothing reads it. `FieldStaticTest` holds the values, `GeneratorExactnessTest` the pictures.

**On the Pixel after it**, three runs of eleven visits: 19 kinds of 20.

| Gesture | Before: longest, missed | After |
|---|---|---|
| ScrollAndFling | 141 ms, 2.81 % | 27 ms, 0.02 % |
| KeyframeLossUnderAScroll | 65 ms, 1.01 % | 41 ms, 0.47 % |
| Menu | 78 ms, 0.90 % | 36 ms, 0.84 % |
| Carousel | 76 ms, 1.55 % | 50 ms, 0.70 %; its 95th percentile is 3 T, so not held |

What is left of the carousel is not its bodies: [B-286](B-286-the-carousel-goes-to-its-next-card.md).

**A test of the first part's own making passed or failed by the thread's speed**: `ContinuityPlaceTest` films a snackbar twice, and 12 films of 40 differed from the rest by two levels of 255 in one
frame. A body behind mosaics was drawn sooner or later as its build came, and a first frame has no still layers yet. Under `LocalMutantTickWaits`, which is for such tests, it is waited for again: 40 films of
40 are the same.

Not measured: the JVM in a window, Safari and iOS after this part.

- [x] on the Pixel 6a, natively, three runs: `ScreenChange`, `Menu`, `CardTunesInAndOut`, `Snackbar`, `Dialog` and `ScrollAndFling` held
- [x] the continuity gate is green with no new `Cut`
- [x] no golden moved
