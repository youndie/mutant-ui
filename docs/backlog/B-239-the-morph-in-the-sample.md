---
id: B-239
title: "The morph in the sample, under a finger"
status: open
priority: P1
size: S
stage: stage-8-morph
blocked_by: [B-233]
---

# B-239 — The morph in the sample, under a finger

The look of a join is the owner's to judge and no test can: it needs a page where bodies are dragged into each other.

- **The decision.** A Morph group on the Components page: two bodies dragged by a finger or a mouse over a stage; a row
  whose spacing is a slider; one body that splits into four; one that becomes a card; pairs of fills and states. The
  group's spacing and the tear's ratio are sliders on the stage, so numbers are chosen by looking. Both themes, reduce
  motion, right to left, through the header's switches.
- `?scene=Morph` opens the stage alone, for a phone and for the bench. It is built with the group and grows with each item
  after it.
- Demo content keeps to the brief: no brand, no system's own icons.

- From [B-232](B-232-the-life-of-a-neck.md), the numbers to judge, all in `gen/Neck.kt`: the tear at 1.6 of the spacing; a strand of radius
  0.2 of the spacing at a gap of one, 0.1 as it snaps; 200 ms to catch, 240 to tear, 0.7 of that drawing back and the rest one
  spring out. No drop is left to fall.
- From [B-235](B-235-two-looks-in-one-body.md), to judge by eye: the seam's wave (1.6 dp high, a turn in 15 dp), a highlight and a shadow
  for each body and not one for both, and an error's red that ends where the neighbour begins to pull.
- From [B-225](B-225-a-body-whose-size-moves.md), to judge by eye: every body whose size changes takes 330 ms to it, its words cut at the
  edge on the way, and its new lines and drips come 125 ms after the size has rested.
- From [B-236](B-236-one-body-becomes-another.md), to judge by eye: 330 ms for the way; words that wait for the whole of it; a fill that goes
  on pouring some 300 ms after the shape is home.
- From [B-237](B-237-bodies-bud-and-return.md), to judge by eye: 330 ms out and back, 40 ms between two of one neighbour, and a start as
  a square of half the neighbour's side. The section has a button that splits into four.

- AC: the owner opens it on the Mac, the iPhone and the Pixel and says which numbers stay; they are written into B-232 and
  B-233 with the date.
- Anchors: `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/ComponentsPage.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/SpecCatalogue.kt`
