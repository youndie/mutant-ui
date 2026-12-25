---
id: B-271
title: "A FAB whose actions bud out of it"
status: done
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

## Result, 2026-12-25

`MutantSpeedDial` and `MutantSpeedDialAction`. The dial holds no state, takes 56 × 56 and lays its actions out over that.

What the design does not state (D15):

| What | Choice | Why this one |
|---|---|---|
| An action | an icon button, 48 dp, without a word | the round body B-238 asked for; its word is the reader's |
| Between two bodies | 16 dp | |
| What they join over | 9 dp, so a neck tears at 14.4 | at home each action is a thing of its own. At 16 dp the column stood grown together, and at 10 a strand was left hanging at some of the gaps |
| The FAB's icon | a cross while it is open, in one frame | as every icon of the kit changes; the application may give its own |
| The keys | Up and Down along the dial, Escape closes; closed, it takes none | |
| A press beside it | does not close it | it is not modal, and that press belongs to what it landed on |

- **Buds did not go in their order.** Compose tells of bodies as deep as each other in the order of their hashes, which is another in
  every run, and [B-259](B-259-buds-go-in-their-order.md) dealt the turns out as they were told. So the same dial opened now with the third
  action ahead and now with the second. The turn is the place in the composition now. The fault was on `main`, for any
  bodies of one neighbour; it is mended here because the gate's rule of a body's place could not pass without it.
- What it leaves: how the frames go on a phone and in a real browser is
  [B-240](B-240-the-morph-on-every-platform.md)'s. Near the top of a screen the actions have no room, and the KDoc says so.

Tests: `SpeedDialTest`; one more in `MorphBudTest`, red on the order as it was (384, 416 and 336 ms); "a speed dial opens" in the continuity
gate, with no cut; the QA pass's sweeps. Looked at frame by frame in both themes, by paths and as the browser draws: out, back, and
turned half-way and on again. Fourteen mutants by hand: twelve killed at once; two lived, the keys of a closed dial and the icon, and have a
test each. On the Components page the FAB's section has one to try.
