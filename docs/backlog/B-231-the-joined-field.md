---
id: B-231
title: "The generator joins fields"
status: done
priority: P1
size: M
stage: stage-8-morph
blocked_by: [B-230]
---

# B-231 — The generator joins fields

The geometry of [B-230](B-230-two-bodies-as-one-field.md)'s route, Compose-free, in `gen/`: several fields at their places
in, one field and its contour out.

- **The decision.** The join is by the distance between bodies, not by their drips. A drip that reaches the body below
  runs into it with the small blend the generator gives a drip; the wide neck grows only where the slots themselves are
  near. Without that a column of bodies would weld and tear at every drip, 8 times a second, B-84's webs at full size.
- The neck never enters a clean zone (D5): where a zone lies in its reach, the blend falls to nothing at the zone's edge.
- Three bodies in reach join pairwise in an order that does not depend on the order they are given in.
- Each body keeps its own grid (research D26): its nodes take the join where another is in reach, and it draws its side of
  the line between them. Where it can have a neighbour the grid is wider by 1.25 k − 5 dp, built ahead.
- A body with nobody in reach is not joined at all: its frame is the generator's, to the bit, so no golden moves.
- The buffers belong to the group and are reused.

- AC, by property tests in `commonTest`, on every target:
  - over gaps from 40 to −10 dp in 0.25 dp steps and over all four sides and corners, the contour moves at most 1 dp a step,
    but for the first dp after the neck stands: B-230 read it starting at up to 7.5 dp wide (k = 16) and 10.1 (k = 24) and
    widening to 14 dp at the median and 25 at most over that dp. It starts no wider than those; its growth from nothing in time is B-232's
  - no web between a body's own drips shuts because a neighbour came near (B-230: 6 of 80 approaches)
  - swapping the bodies gives the same contour; far from the neck each contour is its body's own
  - no point of the neck in a clean zone; no open loop (B-97)
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Field.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Frame.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Join.kt`

## Result, 2026-12-24

`FieldJoin.join(bodies, me, k, out)` gives a body its side of the joined shape: fill, outline and highlight. Nothing on a
screen calls it yet; that is [B-233](B-233-mutant-morph-group.md). A body that may have a neighbour sets
`FieldCache.joinRadius`, which widens its grid and keeps its field's layers. Tests: `FieldJoinTest`, over `JoinScene`.

**How it is made**

- **The neck joins the bodies without their drips**; each body's drips then run over the result with the generator's own
  blend. The neck is the lowest of the pairs' smooth minima and the drips the lowest of the bodies', so no order is needed.
- **A web between two drips lets a neighbour's pull be**, by the weight that already stills its boil (B-84).
- **A body's own holes under 5 dp are shut in its field.** The hole a neck makes is drawn at any width: left out below 5 dp,
  it would go in one frame.
- **A mosaic melts where the neck grows over it.** Joining the quantised fields left strips beside the blocks, and
  quantising the joined one turned whole 4 dp blocks over at once.
- **The edge noise stays in the neck.** Faded out, a neck started 16.5 dp wide instead of 7.1.
- **The outline goes 2.5 dp of distance past the line between the bodies**, so the two ends meet although each body marches
  its own grid. A drop that is all a neighbour's is left to the neighbour. (Changed the same day by
  [B-233](B-233-mutant-morph-group.md): the halves overlap by `k / 4 + 2` dp.)

**The criteria** (`logs/b-231/2026-12-24-joined.log`; 16 pairs, 8 sides, both radii, 51 456 steps of 0.25 dp)

| Criterion | Read | |
|---|---|---|
| at most 1 dp a step but for the first dp of a neck | over 1 dp in 695 steps (1.4 %), at most 2.5 dp | **not met to the letter** |
| the neck starts at most 7.5 dp wide (k = 16), 10.1 (k = 24) | 4.75 and 8.25 | met |
| no web shuts because a neighbour came near | none in 27 approaches, three of them picked for a web all but shut | met until the bodies are nearly in reach, see below |
| swapped, the same; far from the neck, the body's own | the same lines in all six orders of three bodies | met |
| nothing in a clean zone, no open loop | the edge is at most 0.93 dp from its ink; half the ink is 1.25 | met |

- **Why the first one is not met.** The tip of a smooth minimum crosses the last δ of a gap in √(k·δ/2): 1.4 dp at k = 16 and
  1.7 at 24 for a quarter dp, before the neck stands as well as after. About a third of those steps had no new neck beside
  them. The tests hold what was read: at most 3 dp, and at most 2.5 % of an approach's steps over 1 dp. A neck's growth in
  time, which takes this out of what is seen, is [B-232](B-232-the-life-of-a-neck.md)'s.
- **Webs.** Nearer than about 25 dp under a body, where its drips all but touch the neighbour, the ground between them does
  change: of 480 approaches followed to there, 23 changed (36 without the weight; read once, not in the log).

**Cost on the M1, JVM:** a moving pair 0.33 ms a frame and five in a row 1.13 (B-230's prototype: 0.38 and 1.21), with no
array made. A body that may join costs 0.44 ms a frame of its own instead of 0.28. The march now looks for crossed cells in
a loop of its own, 64 to 25 µs, for every body of the kit; the generator goldens did not move. Phones are B-240's.
