---
id: B-239
title: "The morph in the sample, under a finger"
status: done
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

## Result (2026-12-24)

Built, and the numbers stay as they are: the owner's answer is at the end.

- **The stage** is the Morph section's "Try it", and alone the site's
  [`?scene=Morph`](https://youndie.github.io/mutant-ui/?scene=Morph). For a look without the browser: `./gradlew :sample:run --args=Morph`,
  `scripts/iphone-bench.sh show Morph`, `scripts/sim-bench.sh show Morph`, `scripts/device-bench.sh show Morph`.
- On it, from the top: two bodies that go with a finger or a mouse; chips for the second of them (alike, a card, an outline, a round
  one, at work, in error, disabled); sliders for the spacing of every group there (4…32 dp), the tear (1.1…2.4 of it) and the gap of
  a row (0…40 dp); the row; a button that becomes a card; one that splits into four.
- **Right to left had no switch** in the header; it has one now, for every page.
- **The two are placed by the stage's layout** and held inside it. They go with the hand from its first move, and past the slop the
  drag is theirs, so the page does not scroll under it.
- **The tear reaches a group by `LocalMutantMorphTear`**, behind the opt-in `MutantMorphTuning`: the sample is another module and sees
  nothing internal. Rejected: a parameter of `MutantMorphGroup`, which would be API for good; a friend path, which every target of the
  sample would need its own of. Both names go when the ratio is chosen.
- **The ratio is read outside of any condition.** Under `group?.` the read made a group of the composition's own, and every body
  without a key in a `MutantMorphGroup` had another seed, so another shape. The continuity gate told of it, and of its own debt
  ([B-253](B-253-the-gate-passes-by-its-seeds.md)).
- A new ratio is asked as the bodies next move. A new spacing makes a new group, whose bodies are joined or apart at once: a pair held
  between 1 and 1.6 of it parts in that frame.
- **Past about 1.7 a longer hold shows little slime.** The strand keeps its area, so at 28 dp of a spacing of 16 its fill is thinner than
  what the two outlines leave, and it is a dark thread. A tear chosen further out needs a thicker strand with it.

Designed here (D15): the sliders' ranges, a stage of 240 dp, and the two 24 dp from its corners.

Looked at: every pair at 9 dp in both palettes, one pair from 6 to 42 dp apart at a tear of 2.4, and the site's build in a browser, where
a mouse drew the two together. No phone has shown it. Tests: `MorphSceneTest`, one in `MorphGroupTest`, a line in `NeckTest`.
Fifteen mutants by hand, all killed; two lived at first, reduce motion and the end of the row's slider, and their tests are sharper.

## Answer, 2026-12-24

The owner: the numbers stay as they are, and are mended later if something turns out wrong. All four groups of the question below stand, and
are written into [B-232](B-232-the-life-of-a-neck.md) and [B-233](B-233-mutant-morph-group.md).

- **`LocalMutantMorphTear` and `MutantMorphTuning` are gone**, and the stage's slider for the tear with them: the ratio is `NeckPlace.TEAR`. The
  sliders for the spacing, which is the group's own parameter, and for the row's gap stay.
- A number mended later is changed in `gen/Neck.kt` and looked at on the same page.
- The owner did not say on which devices they looked. The morph's pace on each is
  [B-240](B-240-the-morph-on-every-platform.md)'s.

## The question it answers

Which of these stay? The owner, on the Mac, the iPhone and the Pixel, with the stage open:

1. the spacing, 16 dp, and the tear at 1.6 of it, by the two sliders;
2. the strand's thickness, 200 ms to catch and 240 to tear, with one spring out;
3. the seam's wave, a highlight for each body, an error's red that ends at the neighbour;
4. 330 ms for a size, for a button into a card and for a bud, 40 ms between two buds.

The answers go into B-232 and B-233 with their date, and `LocalMutantMorphTear` goes with them. In a browser a joined pair is drawn by
paths until [B-234](B-234-the-joined-body-by-the-shader.md): the look is the same, the frame rate is not to be judged there.
