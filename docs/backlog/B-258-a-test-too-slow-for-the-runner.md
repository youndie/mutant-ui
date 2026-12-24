---
id: B-258
title: "The outline tests finish well inside the runner's limit"
status: done
priority: infra
size: S
stage: stage-7-smooth
blocked_by: [B-236]
---

# B-258 — The outline tests finish well inside the runner's limit

`publish` failed at 02fa7805: in headless Chrome on the hosted runner `the later of two bodies ends at the seam and nothing shows
between them` went over Mocha's 30 s. It asserts nothing about time and passes on a developer's Mac, where it took 10 s.
No snapshot was published for that commit.

- **The decision.** Make the reading of an outline cheaper, not the limit longer. The tests asked every edge of a contour about every
  point of a scan. Now a row of points asks once what crosses it, a mask asks each edge only for the rows it lies in, and
  the nearest line is looked for among the segments that begin near the point.
- Rejected: a longer limit, or fewer pairs, sides and steps. The first hides the next slow test, the second checks less.

- AC:
  - the same points, pairs, seeds and steps are checked, with the same allowances
  - no test of `mutant-core` takes over 5 s in Chrome on the Mac
  - `publish` passes on `main`
- Anchors: `mutant-core/src/commonTest/kotlin/io/github/youndie/mutant/gen/JoinScene.kt`

## Result (2026-12-24)

In headless Chrome on the Mac, one run each, all in one test:

| test | before, ms | after, ms |
|---|---|---|
| no line goes further in a step than the curve | 14 141 | 6 595, then split in two |
| the later of two bodies ends at the seam | 10 094 | 2 389 |
| no line leaps over a wide blend | 2 865 | 2 945 |

The first is two tests now, a body without its drips and one with them, each with its own limit; the steps are the same.
The old reading and the new gave equal answers on 568 comparisons of joined outlines (the points away from a line, how far a shape
moved), and on the masks and single points of the same outlines; the comparison was thrown away with the old code.

The last criterion can be seen only after the merge: `publish` runs on `main` alone.
