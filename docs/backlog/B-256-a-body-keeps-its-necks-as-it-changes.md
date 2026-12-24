---
id: B-256
title: "A body keeps its necks as it becomes another"
status: open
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
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Morph.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantMorphGroup.kt`
