---
id: B-225
title: "A body whose size changes on every frame keeps its shape"
status: done
priority: P1
size: M
stage: stage-7-smooth
blocked_by: [B-236]
---

# B-225 — A body whose size changes on every frame keeps its shape

Research D17 rests on a size change being a discrete event: a new label, a new value. A window dragged by its corner, a
consumer's `animateContentSize`, an expanding card and an on-screen keyboard change it on every frame. Then each frame is
a new instance with a cold field: every flow line moves (§1.10), and a first frame costs ten times a warm one, 5.8 ms for
a card on the M1 (B-06). In the browser the body draws its old size until the new one is built (B-162). The kit's own
pulled tongue avoids it by building once a hot tick and stretching between.

- **The decision.** While a size is moving, the body keeps the instance it has and its field is stretched to the slot,
  corners kept, as [B-236](B-236-one-body-becomes-another.md) draws a body on its way to another; when the size has stood
  for a tick it goes over to its own instance by the same move. A single change stays D17's: the instance is new, and the
  way to it is B-236's instead of a cut.
- Since [B-236](B-236-one-body-becomes-another.md) a single change goes over only for a body under a `MutantMorphKey`, in a group: the
  layers it needs are kept only there. This item takes it to every body. Under a key a size that moves every frame
  starts the way anew each frame, and the body lags behind its slot.
- Rejected: generating on a coarse grid of sizes, which D17 rejected and which still jumps at each step.

- AC:
  - a card dragged from 200 to 400 dp over 60 frames builds at most 2 instances, and no flow line or drip moves further in
    one frame than the edge does
  - the drips keep their length and the outline its width at every size
  - at rest at the final size the body is the generator's own, to the bit
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`

## Result (2026-12-24)

Every body with slime does it, key or no key, in a group or out of one. Two things run, and each has its own clock.

| What | How | Why |
|---|---|---|
| The box of the picture | a side that changes by itself leaves a leap, which runs out on the slide's curve in 330 ms | the way B-236 goes |
| A side on the move | a change the same way within 50 ms of the last adds no leap: the picture goes with the slot, from the first step's 3 dp or so behind | 50 ms is the clock's longest step; a longer wait reads a second jump as a drag, and the body cuts |
| Each axis by itself | a line more in a card dragged narrower runs in height while the width goes with the hand | |
| Where the box stands | one of the two boxes always lies in the other, so a button that grows about its middle goes to both sides, and a scroll on the way takes the picture along | |
| The instance | the one the body has, alive (drips run, a press heats), stretched with its corners kept | |
| Its own | built off the frame once the size has stood for 125 ms, then B-236's way to it in 330 ms | also after a single change |
| Words | they stand in the new slot at once, cut where the body has not come yet | hidden, as under a key, a counter would blink with every value |
| Flow lines under the words | shrink away as the stretch brings them there, gone 4 dp deep | text is never damaged |
| Brackets, error, bands | drawn round the box of the moment | a text field grows while it is focused |

The curve, the 330 ms and the tick are the kit's; the 50 ms, the 4 dp and the cut words are chosen here, for the owner's review.

- **A single change waits for its own instance too**, 125 ms longer than the item asked. A build then never falls in the frame of
  the change, the coldest one there was, and a value that changes ten times a second builds nothing until it rests.
- **Dragged from 200 to 400 dp over 60 frames** a card is drawn from two instances, the old and the last. No line goes further in a
  frame than the edge and 0.2 dp of rounding, and the longest drip ends within 1.5 dp of where it did.
- **At rest** the picture is to the pixel that of a body that went to the size in one step.
- **No golden moved.** Layers are kept only while a body is on its way, so one at rest is built as before; the first frame of a
  way is a warm frame more.
- **As before** ([D17](../research/research-architecture.md)): under reduce motion or a clock that stands; for a body its owner
  slides; for one joined to a neighbour, which would drop its neck
  ([B-256](B-256-a-body-keeps-its-necks-as-it-changes.md)); and for a change that is not of size alone.
- The pulled tongue keeps its own way, stretched by its box between its ticks: its corners change with its size, so to a body it is
  not a change of size alone.

What it leaves:

- Under reduce motion a size that moves on every frame still draws a new body on each:
  [B-257](B-257-a-moving-size-under-the-pause.md).
- The cost of a frame is B-236's 0.25 to 0.44 ms for the shape, on the M1's JVM. It is not measured again here, nor on a phone or in
  a real browser.

Tests: `SizeRunTest`, `LeapAxisTest`, two in `FieldMorphTest`, and "a card's width is animated" and "a card takes another size" in the
continuity gate. The second has one cut, B-236's: the mosaic and the dead pixels change over whole at the middle. The first is given
12 px for the dirty corner's 8 dp blocks, which its edge carries along. `FirstFrameOffTheFrameTest` held a new size to its own
frame; it now holds it to the tick. Looked at frame by frame: a card dragged from 120 to 280 dp while a button takes a longer word. Sixteen
mutants by hand, all killed; five lived at first. One of them led to a fault: in the browser an instance built during a rest could
arrive in the first frame of the next drag, and the body cut to it. It now goes over to it.
