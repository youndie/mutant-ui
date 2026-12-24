---
id: B-262
title: "A window's only body, moved by its offset, draws nothing"
status: open
priority: P3
size: S
stage: stage-7-smooth
blocked_by: [B-255]
---

# B-262 — A window's only body, moved by its offset, draws nothing

Compose lays the window's root out as large as its content, not as the window. A body, or a box round it, that is all the content and is moved
by an `offset` further than its own size and 64 dp misses that root, and `standing` takes the root for the window: the body draws nothing in full
view. Read in [B-255](B-255-moved-by-offset-a-body-stands-still.md)'s tests, where a 300 dp box moved 500 dp was the whole content of a
window of 1 024: 0 frames in 2 s. An app whose root fills the window, as `MutantScreen` does, never meets it.

- **The decision.** The window is asked its own size (`LocalWindowInfo.containerSize`), and the root counts as any other box.
- Rejected: taking the root for a box that never hides: a body scrolled out of a window whose root does not clip would tick unseen (B-87).

- AC:
  - a body that is a window's only content, moved 100 to 900 dp by its offset inside the window, ticks as one at rest
  - B-87's tests pass as they are
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyView.kt`
