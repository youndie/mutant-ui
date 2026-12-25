---
id: B-262
title: "A window's only body, moved by its offset, draws nothing"
status: done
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

## Result (2026-12-25)

A body is off the window when it misses both the root and the window itself, and only one that misses the root asks the window its size (`LocalWindowInfo.containerSize`,
at the root's own place in it). A popup's and a dialog's root on the desktop is as large as the window already.

- **A window's only body moved 100 to 900 dp ticks as at rest**, across and down, and still draws nothing once out of the window: `OffScreenTicksTest`. B-87's tests pass as they are.
- **The window growing to a body it hid wakes it.** Nothing in the window is laid out anew then, so the body's draw follows the window's size. Only a body out of the root does.
- **The image of a body had the same fault**: B-86 cuts it to the window's part, read from the root too, and a body out of a small root would have had an empty one. It goes by the window now:
  `TallBodyBandTest`, by images against by vectors.
- The root is kept beside the window, not replaced by it: a root larger than its window, as a Compose view in another toolkit's list can be, hides no more than it did.
- **Read, not taken:** the 64 dp of reach round a body is added to the box it is held against as well, so a body stops 128 dp past an edge, not 64. It costs a tick's work and shows nothing.

Eleven faults put in by hand: nine caught at once, one led to a simpler check, one to a test. Read on the desktop only; not looked at on a phone or in a browser.
