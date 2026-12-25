---
id: B-273
title: "An icon button becomes the search bar"
status: done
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

## Result, 2026-12-25

The key does it as it is, so there is no new component: the button's body runs into the bar over 330 ms and its words come with the
bar whole, as with any two bodies of one key. The recipe is in `MutantSearchBar`'s KDoc and on the morph's stage.

- **Focus.** A `Modifier.focusRequester` on the bar reaches its field, asked for once the bar is composed. The other way
  the button asks for its own. Neither comes by itself: which body follows which only the page knows.
- **The room is the page's.** The two stand in a box of the bar's height, so nothing under them moves.
- **A close button beside the bar is left out.** Asked to bud out of a body that is itself on its way from another, it tunes in with its
  mosaics over that one's edge, which looked broken on the strip. On the stage a chip under them opens and closes the bar, as do
  Escape and the keyboard's search.

Tests: "an icon button becomes the search bar" in the continuity gate, with B-236's cut alone; one in `MorphSceneTest` for the focus there
and back. Looked at frame by frame in both themes, there, back and turned back half-way.
