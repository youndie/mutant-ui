---
id: B-237
title: "A new body buds from its neighbour and returns into it"
status: done
priority: P1
size: M
stage: stage-8-morph
blocked_by: [B-232]
---

# B-237 — A new body buds from its neighbour and returns into it

What comes from nowhere today comes in mosaics (B-179). In a group it need not: a new body can leave its neighbour as a
drop leaves the slime, and a leaving one can be taken back.

- **The decision.** Inside a [`MutantMorphGroup`](B-233-mutant-morph-group.md), `MutantAppear` buds instead of tuning in
  when a member stands in reach of the place, or `from` names one: the body starts inside the neighbour, runs to its slot
  on the slide's curve joined by a neck, and the neck tears by [B-232](B-232-the-life-of-a-neck.md)'s rule, or stays if
  the slot is within the spacing. Leaving is the same backwards. Several from one start 40 ms apart, the brief's cascade.
- With no neighbour in reach it tunes in as now: the two ways in are the kit's only ones.
- The slot is laid out from the first frame, so nothing around it moves; words and icons come once the body is home, and
  the target takes presses from then, as a tuning body's does.
- A group that starts composed with its members does not bud them.

- AC:
  - one body splits into four and takes them back: strips at 60 Hz looked at, one contour until the first tear
  - ink appears only from the neighbour's edge outwards (B-228's fourth rule)
  - turned back at any moment it returns from where it is; removed from the composition outright it goes as today, and the
    KDoc says so
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantAppear.kt`

## Result, 2026-12-24

`MutantAppear` has a parameter, `from`, the `MutantMorphKey` of the body to come out of. In a group it asks, as its content is
laid out, which body it comes from, and where there is one it buds.

The numbers and choices the design does not state (D15):

| What | Choice | Why this one |
|---|---|---|
| The way | 330 ms, `1 − (1 − p)²`, there and back at one rate | the slide's, as decided |
| It starts as | a square of half the neighbour's shorter side, or its own size if that is less | lies well inside a circle |
| It starts at | the point nearest its slot that is 5 dp and the corner's share inside the neighbour | neither its waves nor its outline show: the first frame is the neighbour's to the pixel |
| In reach | the gap between the two slots under 1.6 of the spacing, where a neck tears; by name, any gap | a pair further off would tear as it is home |
| Of several | the nearest; going back, the one it came from while that is there | |
| The cascade | 40 ms, and no body sets out later than 170 ms | all are home by the brief's 500 |
| Its drips, mosaic, dead pixels | come in the second half of the way | B-236's second half |
| The neck | has as much of its life as the two are out of each other; other neighbours, as much as the body is on its way | a body still inside does not swell the one it is in |
| What buds | content that is one body and fills the host but for 12 dp a side, a finger's target | words that stood free would be there first |

- **It shows only past its neighbour's edge.** On its way a body gives way to the one it comes out of, whichever is above, and its
  line starts where the other's is. Eight pixels inside the neighbour's slot nothing of the neighbour changes but its highlight's edge, by one
  level of 255.
- **Its neighbour never gives way to it.** Which of two is drawn over the other a group guesses from their places, and it took a body up
  and to the left for the lower one: both ended at the seam, and a gap of up to 2 dp stood between them for two frames. One that came out
  of another is the upper of the two for good, so the seam does not leap as it comes home. The seam's wave starts at the
  neighbour's edge from nothing; whole there it cut off a crumb.
- **What tunes in as before**: no neighbour in reach, one under the place, a body without slime, content of several bodies or
  none, and a group composed together with its members. Under reduce motion and on a clock that stands it is there in one frame.
- **Taken out of the composition** outright it goes in one frame, and the KDoc says so.
- **Turned back** at the third, ninth and fifteenth frame, and forth again, no edge goes further in a frame than the curve has it.

Fixed on the way, for without them it could not be seen or judged:

- **A body placed by `offset` outside its own box was taken for one off the screen**, and showed its last picture for good. An
  old fault of [B-87](B-87-ticks-on-the-one-thread.md)'s: a box that clips nothing hides nothing.
- **A hair of highlight showed at a seam.** The highlight is drawn and the fill over it, and a clip between two pixels leaves some of
  both. A joined body and one on its way draw it once, round the fill.
- **A body in a host that tunes composed on every frame of it**, 101 times for five bodies in one run; it hears of the end alone
  now. So did any body in a `MutantAppear`, in a group or not.

What it leaves:

- A body that changes under its key, or whose own size moves, still lets go of its necks: [B-256](B-256-a-body-keeps-its-necks-as-it-changes.md).
  The field it needs is made here.
- The numbers are the owner's to judge, on [B-239](B-239-the-morph-in-the-sample.md)'s page.
- The cost of a frame is not measured, and neither a phone nor a real browser has shown it
  ([B-240](B-240-the-morph-on-every-platform.md)).

In the sample, the Components page's Morph section has a button that splits into four.

Tests: `MorphBudTest`, `FieldBudTest`, one in `OffScreenTicksTest`, one in `MoveCompositionsTest`, and "a button buds from its
neighbour" and "a fab splits into four" in the continuity gate, with no cut. `MorphGroupTest` held that a body in a group tunes in; its
body now has room beside it, for else it buds. Looked at frame by frame at 60 Hz, drawn by paths and as the browser draws: one into
four and back, and one turned half-way; and with the four in another colour, where the seam is to be seen. Twenty-three mutants by hand,
all killed; two lived at first, the web between two drips and the pause, and have a test each.
