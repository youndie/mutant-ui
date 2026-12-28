---
id: B-286
title: "The carousel goes to its next card within two frames"
status: done
priority: P1
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-286 — The carousel goes to its next card within two frames

The one kind the Pixel 6a does not hold natively after [B-284](B-284-new-bodies-do-not-hold-up-the-frame.md): over three runs its 95th percentile is 42.3 ms, 3 T by a hair, with 50 ms at the longest and
0.70 % missed. Its worst frame comes some 115 ms into the drag. A meter on the phone gives bodies 6 ms of the 30 it works there, so it is something else: composing the next card, or the pager's own.

- **To find first**: a trace of that frame on the phone.
- **Seen beside it, not explained**: a drag of the carousel changed nothing 4 times of 66 in one series and once in another, and never in the others. It voids the kind when it happens. The bench's touch
  or the pager's is to be told apart.
- AC: natively on the Pixel 6a, three runs, `Carousel` held and no gesture of it changes nothing.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantCarousel.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/motion/MotionPages.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`

## Iteration 1, 2026-12-28: what that frame builds

**Traced and sampled on the phone** (`logs/b-286/`). The heavy frame is the one the current card changes in: 28 ms, 4 of them composing, 22 in the draw. The thread does not wait in it, it works. The meter had missed that
because it counted a body's own frame and not the ones a move asks for.

- **Two cards change their wear at once**: the card come to the middle wakes from 0.5 to 1, the one before it calms. Going over to another wear ([B-243](B-243-focus-calms-over-a-slide.md)) each drew from three frames
  made on the frame's thread: the one it had been, with its layers; the one it goes over to; and that one again, with its layers. About 9 ms of the 19 in a run with the whole app compiled ahead. A thread had made a frame of the
  new instance already, to warm its cache, and it was thrown away.
- **Any body that moved built each tick's frame twice.** The frame made in the background is handed over once, in the tick's first frame. In the second a body on the move is drawn again, the frame being made by then is the
  next tick's, and it built its own there and then. This was true of every move, on the desktop, Android and iOS.

**What was done.** All of it is made on background threads: the instance, its first frame and the one of the body as it was, and an instance the body had before gets its frame there too. The tick's frame is handed over again within
its tick. Until the new instance is there the body stands as it did, in its old wear, grain included. A focus is left as it was: it shows on the body in its own frame. `FocusRunTest` holds a change of wear to no frame built in the
frame, there and back, from eight places in the tick. No golden moved.

**Compiled ahead or not** makes little of it: with all the app's code compiled (`speed`) the drag's heavy frame is 31, 16, 45, 15, 21 and 16 ms in three visits, as installed 30, 36, 32, 23, 46 and 19. A profile for the kit to ship is
not what this frame waits for.

- To be read with this in: iteration 2.

## Iteration 2, 2026-12-28: the card to come, and what was waited for

**Read with iteration 1 in**, one run of 11 visits: back the carousel goes at 17 to 21 ms, every time. Forth it still had a frame of 40 to 67 ms in six swipes of eleven, 131 ms into them: the one in which the card after the next first
shows. Two things filled it.

- **That card was composed and built as it came.** The pager keeps one card past the edge now, and a body that does not show yet holds up no frame: its first build is taken in the frame it shows in. This is any body's, not a carousel's
  alone. `CarouselBehaviourTest` holds a swipe to waiting for no card; without the card kept it fails on the third.
- **Traced again** with that in, 43 ms: 23 of work and some 20 of nothing at all, the frame's thread waiting for the two that built both cards' new wear. A card that only changes its wear is not waited for any more: it stands as it was
  until its own is made (`BuildsInTurnTest`). One that moves, or that a neighbour joins, goes over in the frame they all do, as before.

| Natively on the Pixel 6a | missed | p95 of the longest | longest | the first |
|---|---|---|---|---|
| before (B-284, three runs) | 0.70 % | 42.3 ms | 50 ms | |
| the card kept (one run) | 0.27 % | 52.6 ms | 52.7 ms | 33.5 ms |
| **and not waited for (two runs)** | **0.00 %** | **21.0 ms** | **24.3 ms** | 35.3 ms |

**All twenty kinds are held in both runs**, the first time on any phone. Two runs are no cell of D27's matrix: the third is owed, when the phone is lent again.

- **What is left of the first swipe of a process**, 32 and 35 ms, is code not compiled yet: `FieldMorph.fields` took 14.5 ms of it in the first swipe forth and 1 ms in the next one back.
- **A drag that changed nothing** did not come in the 88 of these four runs.

**The third run**, the same evening: as the two before it. Over all three the carousel misses nothing, its longest interval is 24.3 ms and the first swipe of a process 35.3 at most, and **the Pixel 6a holds all twenty kinds natively, the
first full column of the matrix on a phone**.

- [x] natively on the Pixel 6a, three runs, `Carousel` held
- [x] no gesture of it changes nothing: none in the 110 of these five runs. What made it happen before was not found: it is to be opened again if it comes back
