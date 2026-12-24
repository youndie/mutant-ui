---
id: B-235
title: "Two fills, two states, one body"
status: done
priority: P1
size: M
stage: stage-8-morph
blocked_by: [B-233]
---

# B-235 — Two fills, two states, one body

Two members are seldom alike: a lime button beside a dark card, one pressed, one disabled. The kit has no gradients and no
smooth opacity, so a joined body needs a rule for where one look ends.

- **The decision, designed here (D15) and shown to the owner in [B-239](B-239-the-morph-in-the-sample.md):**
  - **One outline** round the whole, at the thinner of the two widths by the neck; one highlight; one shadow if either has
    one, under all.
  - **The fills meet at a seam** in the neck, where the two fields are equal: a wavy front like a pour's with no ink on it, not a
    blend. As they join the seam runs from the smaller body's edge to its place; as they part it stays in the neck.
  - **Speckle, mosaic, dead pixels and flow lines stay each body's own**, anchored to it (D16), cut by the joined contour.
  - **Heat stays with the pressed body** and fades to nothing across the neck, so a press on one is seen to pull at the
    other but does not press it.
- **Who does not join**: a disabled body («нет сигнала» has no slime) and one losing its signal: they tear first. An error
  joins with its own outline kept on its own part, and the red stays still (`flash.red`). A clean Success body does not.
- From [B-233](B-233-mutant-morph-group.md): each body draws its own side and goes on `k / 4 + 2` dp over its neighbour's, so today two
  fills meet where the later body's end lies, and each keeps its own outline's width, highlight and shadow. The end cuts the
  earlier body's mosaic too, to a sliver at worst (seen in the sample's row at 4 dp).
- Rejected: mixing the two colours over the neck: a gradient, and in a lime and magenta pair a brown that is in no token.

- AC:
  - [x] contact sheets of every pair of the five fills, both themes, at four gaps (5, 11, 16, 24 dp), looked at
  - [x] words on either body keep their contrast through a join: no fill crosses a clean zone, whichever body lies on top
  - [x] each state's rule has a test; no red pixel changes between two frames of a join (restated below)
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyDrawing.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyStates.kt`

## Result, 2026-12-24

The numbers the design does not state (D15), all in `gen/Join.kt`:

| What | Number | Why this one |
|---|---|---|
| The seam's wave | 1.6 dp high, a turn in 15 dp along the diagonal | the height of `pourFront`'s; its turns twice as short, for a neck is short |
| The earlier body under the later | at least 0.5 dp, or the later one does not end | the two grids read an edge up to half a dp apart |
| The outline's way to the thinner width | 3 dp of the seam's distance, in steps of 0.25 dp | past 6 dp a drip is not in the field, so a longer way would leap beside one |
| A shadow is kept off the joined shape | 6 dp further than the fill reaches | its shift is 4 dp both ways |

- **The later body ends at the seam and the earlier one goes on under it**, so no hairline shows. Which is later: two composed
  together, as they were composed; one put in afterwards, by where it stands, further down or along the reading direction.
  Compose tells no body its place in the drawing order. A `zIndex`, or a body put into a `Box` later, may make the guess wrong:
  the seam then lies up to k / 4 + 2 dp off its place, as before this item, and nothing shows between the two.
- **A body gives up nothing of its own**: the seam cuts only what it grew, so a button laid over a card is whole.
- **A body that loses its slime tears off in time.** It is itself at once; its neighbour's half of the strand draws back over the
  240 ms of a tear. On a clock that stands, at once.

**Changed from the decision above:**

- *The seam does not run in from the smaller body's edge.* Since [B-232](B-232-the-life-of-a-neck.md) both reach out half a strand
  and meet in the middle, where the seam already is.
- *Each body keeps its own highlight and its own shadow.* One highlight over two fills would be the wrong colour on one of
  them, and one shadow would give a filled button an outlined one's. A shadow does not fall on the neighbour.
- *The heat's colour ends at the seam*, and does not fade: a fade is a blend of two fills. Its tremble goes over to the neighbour's
  where the two are equally near. Blending the two tremors across the neck was tried and dropped: lines moved by more than 1 dp
  in 122 of 3616 steps against 86.
- *The red is drawn only where no neighbour can move the edge*, by where the neighbour's slot and the strand are, not by its boil.
  A body in error boils by itself, and its red with it (85–105 pixels a tick alone), so "no red pixel changes" cannot be held
  as written. Held instead: no red shows where the body alone has none, on any of 40 frames of a catch, and at rest the red
  line is the same to the tenth of a dp whatever the neighbour's boil.

Tests: `FieldJoinTest` (the seam, the width, the red), `MorphGroupTest` (error, lost slime, no fill, heat or shadow on
the other, the ink's width in pixels, a body put into a row later, both clean zones),
`NeckTest` (a tear at any gap), and "a joined button loses its signal" in the continuity gate, with B-181's own cuts and no other.
In the browser a pair is still drawn by paths ([B-234](B-234-the-joined-body-by-the-shader.md)); on a phone it is not looked at.
