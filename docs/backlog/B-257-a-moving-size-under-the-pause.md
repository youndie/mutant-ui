---
id: B-257
title: "Under reduce motion a moving size does not redraw the body anew"
status: done
priority: P2
size: S
stage: stage-7-smooth
blocked_by: [B-225]
---

# B-257 — Under reduce motion a moving size does not redraw the body anew

[B-225](B-225-a-body-whose-size-moves.md) stretches a body while its size is on the move and gives it an instance of its own once
the size has stood for a tick. Under reduce motion, and wherever the clock stands, it does neither: each size is a new
instance in its own frame, as [D17](../research/research-architecture.md) had it. For one change that is right. For a window
dragged by its corner it is a new set of flow lines and drips on every frame, which is the most motion the kit can make, shown to
the one who asked for none, and a cold build each time.

- **The decision.** Under the pause the body keeps its instance, stretched to the slot, while the size moves, and takes its own
  in one frame when the size has stood. Nothing runs. How long it has stood cannot come from the kit's clock, which stands:
  count the frames of the draw that find the size unchanged, asked for only while it is unsettled.
- Rejected: reading the system's time (D6).

- AC:
  - under reduce motion a card dragged from 200 to 400 dp over 60 frames is drawn from at most 2 instances
  - a single change still shows its own instance at once
  - at rest nothing asks for a frame
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MorphTurn.kt`

## Result (2026-12-25)

| Under the pause | What is drawn |
|---|---|
| the first change of size | the body's own instance, in the frame of the change, as [D17](../research/research-architecture.md) had it |
| one that comes within 15 frames of the last | the instance it has, stretched to the slot as B-225 does it, with no leap to run out |
| 15 frames without a change | its own instance, in one frame |

- **Two instances, the first one's and the last one's.** A card dragged from 200 to 400 dp over 60 frames is drawn from that of 203 dp and that of 400,
  besides the one of 200 it had at rest. The two criteria leave no less: a first change cannot tell that others follow, and a single one is to show at
  once.
- **15 frames** is chosen here: B-225's tick at 120 Hz, two at 60. It errs to the long side, where the body stays stretched a little longer; the short
  side builds anew in the middle of a slow drag. The frames are asked for from the first change on, and none after them.
- **On desktop, Android and iOS the last instance is built in the frame that draws it**, a cold one: nothing moves by then. In the browser it is built between
  frames, and the body stays stretched until it is there.
- **It holds under reduce motion, a pause and a hold** (a window resized behind a dialog). A frozen clock draws each size as its own, as references do.
- Focus, an error, a success or another key show at once while the size moves. A pause lifted plays nothing of what went by under it.
- **What is built for the rest is built without layers.** Under a running clock the next tick would replace that frame; under the pause it stays, and by
  the shader the two are not the same picture, which is an older fault: [B-267](B-267-the-shader-draws-holes-the-engine-leaves-out.md).

Tests: nine in `SizeRunTest`, each as the desktop draws and most as the browser does too; at rest the picture is to the pixel that of one change, alone and
beside a neighbour drawn before or after it. Thirteen mutants by hand beside a green control. Ten were killed at once, two by tests added for them (composed
again between two sizes; the pause lifted), and the last was a line nothing needed, now gone. No golden moved. Not looked at on a phone or in a real browser.
