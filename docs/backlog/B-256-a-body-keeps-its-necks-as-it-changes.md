---
id: B-256
title: "A body keeps its necks as it becomes another"
status: done
priority: P1
size: M
stage: stage-8-morph
blocked_by: [B-236]
---

# B-256 — A body keeps its necks as it becomes another

Since [B-236](B-236-one-body-becomes-another.md) a body with a `MutantMorphKey` runs into the one that takes its key. A body on
its way joins nobody: if it had a neck to a neighbour, the neck is gone in one frame, and at home it catches anew. That is a
cut in the very group whose bodies are to flow.

- **Why.** The join is worked out at the nodes of each body's own grid, from the layers its `Instance` keeps
  ([D26](../research/research-architecture.md)). A body on its way has neither: its field is made anew each frame by
  `FieldMorph`, on a grid without the margin a neck needs.
- **The decision.** `FieldMorph` gives the layers a join reads (the body without drips, the edge noise, how much a node gives) on
  a grid as wide as a joined body's, and the group joins with that frame. The pair's life goes on through the change of body:
  a neck is of the key, not of the surface, so it neither tears nor catches when one becomes the other. It tears where the
  shape itself leaves the reach.
- Since [B-225](B-225-a-body-whose-size-moves.md) a body whose own size changes runs too, but not one that is joined at that moment: it
  still changes in one frame, to keep its neck. With this item it runs as well.
  So does one whose wear changes, by focus, since [B-243](B-243-focus-calms-over-a-slide.md).
- Since [B-237](B-237-bodies-bud-and-return.md) `FieldMorph` has that grid and those layers (`joinRadius`, `MorphFrame.body`), and a body on
  its way out of its neighbour joins with them. What is left is the pair's: a neck that is of the key and goes on through the
  change of body, and a joined body's size that runs.
- Rejected: letting the neck draw back over 240 ms as from a body that lost its slime: it is no cut, but two bodies that
  stand together before and after would part and catch in between.

- AC:
  - a button joined to its neighbour becomes a wider one and stays joined at every frame, both ways and turned half-way
  - one that becomes a card out of reach tears by [B-232](B-232-the-life-of-a-neck.md)'s rule
  - so does a joined body without a key whose size is dragged
  - all are in the continuity gate with no cut
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MorphTurn.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantMorphGroup.kt`

## Result (2026-12-24)

- **A body on its way is joined by its picture of now**: its box, corners, outline and shadow on their way, not its slot. The body and each
  neighbour draw one set of lines a frame (`MorphTurn.lines`), made by whichever draws first, on the grid with a neck's margin only
  while somebody is near.
- **A neck goes over with the key.** The body that leaves hands its necks to the one that takes its key, each with its life, its place and
  which of the two lies over. Where both of a pair change in one frame, each finds the other by its key.
- **It tears and catches where the picture does**, by B-232's rule, not where the slots do.
- **In the browser** the old body, which stands until the new one is built, stays joined.
- **A joined body's size and wear run** as anybody's (B-225, B-243). In one frame, as before: under reduce motion, on a clock that stands.
- **A body on its way gives no buds**: one that appears beside it tunes in.
- No number is new, and no golden moved.
- **The continuity gate** has four movements more, with no cut: a joined button takes a longer word, one becomes a card out of reach, a
  joined card's width is animated, a joined card is focused. On the code before this item the gate is red on the longer word (a 51 px
  leap in the first frame) and on the width; the other two pass on it too, and only keep watch.
- **Found by the full gate, and mended**: the group read in its placement what it wrote there, and so placed itself again without end while a
  body was on its way, frame or none. A running clock hid it; the sample's test of the Morph scene, which waits for idle, hung.
  `MorphKeyTest` holds it.
- **Tests**: `MorphKeyTest` (one piece at every frame, both ways, turned at four moments, on both looks; a strand drawn out past the reach goes
  over; the first frame of a change moves nothing of the pair; it catches and tears on its way), `SizeRunTest`, `MorphBudTest`. Of 13 mutants by
  hand 10 were killed. Three change next to nothing a test reads: the lines made twice a frame and the image built ahead on the way (cost
  alone), and a neighbour that does not start the turn (at most the first frame of one turned back).

What it leaves:

- A neighbour that the layout itself moves, as the next one in a row when this one grows, still goes to its place in one frame, and its neck
  with it: [B-263](B-263-a-neighbour-the-layout-moves.md).
- The gate threw once from inside Compose as it closed a scene, on the commit before that was mended; not seen since, and not explained:
  [B-264](B-264-a-scene-closed-in-the-gate-threw.md).
- The cost of a frame is not measured, and neither a phone nor a real browser has shown it
  ([B-240](B-240-the-morph-on-every-platform.md)).
