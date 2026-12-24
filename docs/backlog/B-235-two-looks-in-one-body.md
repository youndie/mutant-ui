---
id: B-235
title: "Two fills, two states, one body"
status: open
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
  - contact sheets of every pair of the five fills, both themes, at four gaps, looked at
  - words on either body keep their contrast through a join: no fill crosses a clean zone
  - each state's rule has a test; no red pixel changes between two frames of a join
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyDrawing.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyStates.kt`
