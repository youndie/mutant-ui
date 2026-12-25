---
id: B-265
title: "The tongue's word comes in over frames when refreshing starts"
status: done
priority: P2
size: S
stage: stage-7-smooth
blocked_by: [B-248]
---

# B-265 — The tongue's word comes in over frames when refreshing starts

Found by [B-248](B-248-refreshing-again-under-the-pill.md)'s test of every moment. The tongue draws «ОБНОВЛЯЕМ» once it is the long one and refreshing, so
the word is there whole in one frame: as the gap lands on 74 when refreshing starts by code or a reader's action, and at the lift of a finger
past the line. The gate lets it through, as its strokes are thinner than what it watches for.

- **The decision.** The word is a part of what hangs, `Hung.word`, as it is on the way out of the pill: it comes in on the ease of the glide that
  opens the gap, or over the same 300 ms from the lift. The design draws the two states and nothing between them (D15), so the time is the
  pull's own `GLIDE_MS`.
- Rejected: leaving it. It is the one word in the pull that appears from nowhere; the pill's comes in over its morph
  ([B-105](B-105-tongue-becomes-the-pill.md)).

- AC:
  - refreshing started by code, and by a finger let go past the line: the word's alpha steps by no more than its ease allows, at 60 and 120 Hz
  - `turned at any moment of the pill, what hangs goes on from there` holds with no exception for a new tongue
  - under reduce motion it is there at once
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/components/PullToRefreshMotionTest.kt`

## Done, 2026-12-25

The word comes in over 300 ms from the frame refreshing begins at, on the ease of the glide. It shows by as much of that as the tongue is on its way from the short
one to the long one, so nothing of it is seen where there is no room for it: begun by code, with the list at its top, it appears as the
tongue passes the short one, and is whole as the gap lands on 74. Let go past the line, where the tongue is the long one already, it is the ease alone.

- One value, `Hung.word`, so refreshing that ends while the word is coming in takes it out from as much of it as there was.
- On its way in the word is drawn over the body at the size of the frame, as in the move to the pill, and stands in the body from the first tick
  that builds it at its full size. It keeps its own size on a tongue lower than its line.
- Begun under the pause it is there at once, and does not come in when the pause ends. A screen composed refreshing has it from its first frame.
- **Not stated by the design** (D15): that the word comes in at all, its 300 ms (`GLIDE_MS`), and its share by the tongue's length.

**Checked.** `refreshing begun, the tongue's word comes in no faster than its ease`: from eight gaps, by code and past the line, at 60 and 120 Hz.
`turned at any moment of the pill…` has no exception for a new tongue; in its place, what is drawn under a hundredth of its size has no place to be held to.
On the screen, by a finger let go past the line and at the line itself, and by code, the word is read from the pixels: no frame of it jumps, and it is drawn once in every frame, the one it passes into the body in too. A pull still composes
in three frames at most. The frames were looked at in a strip. 

Eleven faults put in by hand, ten caught, beside a control with nothing broken; four of the ten only after the tests were added to. The one alive: the word stays over the body for good, which draws the same.
A twelfth showed a line that did nothing, which is gone. Not looked at in a browser or on a phone.
