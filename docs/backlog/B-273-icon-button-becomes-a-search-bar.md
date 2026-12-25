---
id: B-273
title: "An icon button becomes the search bar"
status: open
priority: P2
size: S/M
stage: stage-8-morph
---

# B-273 — An icon button becomes the search bar

From [B-238](B-238-components-that-morph.md). Both stand on the page, so [B-236](B-236-one-body-becomes-another.md)'s key should do it as
it is. No test and no page shows it, and focus has to come into the field.

- **The decision.** No new component unless the key falls short: a recipe on the Components page, a movement in the continuity
  gate, and a test of the focus there and back.

- AC:
  - strips there, back and turned back half-way, looked at
  - in the continuity gate with no cut but B-236's
  - the field has focus once it is open, and the button once it is closed
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSearchBar.kt`, `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/morph/MorphStage.kt`
