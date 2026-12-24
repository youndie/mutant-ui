---
id: B-265
title: "The tongue's word comes in over frames when refreshing starts"
status: open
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
