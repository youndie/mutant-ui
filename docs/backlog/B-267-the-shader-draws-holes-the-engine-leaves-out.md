---
id: B-267
title: "The shader leaves out the holes the engine leaves out"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-267 — The shader leaves out the holes the engine leaves out

Found in [B-257](B-257-a-moving-size-under-the-pause.md). The engine does not draw a hole in a body narrower than 5 dp (`MIN_HOLE`), and a body drawn by paths does
not either. The shader, which draws the bodies in the browser and nowhere else by default, draws from the field, where such a hole is still open. A lime card of 180 × 56 dp at 5 000 ms shows two of them between its drips
by the shader, 29 dark pixels, and none by paths.

It is also a cut. [B-231](B-231-the-joined-field.md) shuts these holes in the field itself, but only in one that keeps its layers, which a body has while it is
joined or on its way. So a hole goes in the frame a way begins and is back in the frame it ends.

- **The decision.** The holes are shut in the field of every body the shader draws, as B-231 does it. First what it costs: finding them takes the field's
  lines, which a frame for the shader does without today, and that saving is a part of what the shader is for.
- Rejected: leaving them open in a joined body too, as B-231 found that a neighbour that comes near opens such a hole with a jump.

- AC:
  - a body at rest has no hole narrower than 5 dp by the shader, over 24 cassettes
  - a body that starts on its way and ends it changes no hole in either frame
  - the cost of a tick's frame before and after is measured, in the browser and on the JVM
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Frame.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Field.kt`
