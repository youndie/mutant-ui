---
id: B-228
title: "A gate that fails when anything drawn jumps, flicks or comes from nowhere"
status: done
priority: P0
size: M
stage: stage-7-smooth
blocked_by: [B-220, B-221]
---

# B-228 — A gate that fails when anything drawn jumps, flicks or comes from nowhere

Every jump so far was found by the owner's eye or by B-168's agents reading frame strips: the chip's old fill (B-166), the
calendar's drop (B-93), the tongue's cut (B-105), and now the released card (B-220). Each has a test of its own; nothing
looks for the next one. `MotionEveryFrameTest` holds that a move advances on every frame, not that it moves evenly.

- **The decision.** One sweep in `desktopTest` over every component and every transition of B-245's list, frame by frame,
  in both ways of drawing (paths, and the browser's through `TestSeams.kt`), at 60 and 120 Hz, holding:
  1. **time only goes on**: the frame a body draws is never of an earlier time than its last;
  2. **no flick**: no frame whose neighbours are alike and which differs from both;
  3. **no leap**: the ink's edge moves in one frame no further than the transition's own curve allows, plus the boil;
  4. **nothing from nowhere**: ink appears where there was none only by a tune-in, from an edge it slides from, or out of
     a body beside it;
  5. **no jump at a turn**: a transition reversed or re-aimed at any frame goes on from the picture shown.
- What the design cuts on purpose is a list in the test, each line with the answer or decision it comes from
  ([B-229](B-229-which-steps-of-the-design-stay.md)); the list never grows without an item.
  It starts with the five kept there: a body's mosaics as it appears and leaves, the loss of signal, the badge, the cocoon
  giving way, and the boil on its ticks. The four that change (B-241 to B-244) are in it with their item until that lands.
- To read in it: the first frames of a body back on the window, out of the pool or back at a recent instance, which are the
  old picture and then the present one (B-220's result).
- Rejected: goldens of whole animations: hundreds of pictures that say something changed, not that it jumped.

- AC:
  - the sweep fails on the code before B-220 and before B-221, and on mutants bringing back B-93's, B-105's and B-166's
    defects
  - every transition of the list is in it, and a component missing from it fails a test
  - it runs in at most 60 s, split in classes that run side by side
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/TestSeams.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/BodyReversalTest.kt`

## Result, 2026-12-23

The `continuity` package of the desktop tests: `Movements.kt` lists 37 movements, the components each shows, how fast it may go and what
may change at once; `Film.kt` films one, `Eye.kt` reads two frames, `Watched.kt` holds the rules, `ContinuityTest.kt` deals
the movements to four classes that run side by side.

- **How a leap is read.** The side of the largest square of changed pixels: an edge that moves by d changes a strip d wide.
  Ink from nowhere is the distance of new ink from any old, over 24 px (a fallen drop, a dead pixel, a bar's echo lie nearer).
- **Rates and ways.** By paths: 60 and 120 Hz, a frame of 300 ms, turned at frames 1, 5, 9, 13 and 17. In the browser's way: 120 Hz
  whole and 60 Hz turned at frame 6, or both whole where a finger moves it. The shader on the CPU costs up to 80 ms a frame, and
  the 60 Hz take apart from the turn showed nothing the others did not.
- **The builds are waited for** in the browser's way, so the pictures are the same however busy the machine is. What a late build
  does is therefore not seen here ([B-251](B-251-a-new-instance-does-not-step-back.md)).
- **It fails on the old defects**, each brought back by hand: B-220 (six bodies step back 167 ms on a release), B-221 (leaps
  of 19–136 px after the long frame), B-93 (30 px, 19 allowed), B-105 (35 px, 16 allowed), B-166 (17 px, 7 allowed). The last two
  got past its first version: an exception meant for a turn held at any time, and nothing came back from the pool with
  another fill.
- **The list is held whole** to the public API's components and to B-245's gestures; a component taken out of it fails.
- **Time**: the longest class 53 s, on a Mac with nothing else running; about twice that beside another project's build.
- **A run of its own**, `:mutant-core:desktopContinuityTest`, part of `check`, four processes at a time. The other tests
  keep one process: split the same way, `DisabledContrastTest` passed its minute.
- **A test that counted on its place in the order**, found on the way: `HandjetRowsAboveTest`, run first in a process, broke
  `DesignParityKt` for every parity test after it. `ChromeText` is now made at its first use.
- **What it found in the kit as it is**, each in the list under its item until that lands: the venom's two one-frame steps
  ([B-246](B-246-the-venom-takes-hold-over-frames.md)), the menu coming whole ([B-247](B-247-the-menu-tunes-in.md)), the tongue in
  the pill's place ([B-248](B-248-refreshing-again-under-the-pill.md)), bodies swelling on a tick in the browser
  ([B-249](B-249-a-body-drawn-at-the-size-it-was-built-at.md)), a frame of empty rows as the keyframe loss heals
  ([B-250](B-250-the-keyframe-loss-heals-without-a-gap.md)).
- **Not covered**: a colour that steps on a hot tick is passed over up to a quarter of its range, until
  [B-241](B-241-a-pressed-colour-on-every-frame.md); real devices, which are B-216 to B-219.
