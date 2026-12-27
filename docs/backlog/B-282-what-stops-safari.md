---
id: B-282
title: "What stops a gesture in Safari"
status: open
priority: P1
size: M
stage: stage-7-smooth
blocked_by: [B-276, B-277, B-279]
---

# B-282 — What stops a gesture in Safari

On the M1 in Safari ten kinds of twenty do not hold the bar where Chrome holds nineteen, on one build and one screen
([B-219](B-219-the-baseline-on-every-platform.md)). Of its 57 intervals over 2.5 T, 22 are the page's own work, the drags of a sheet and a drawer among them
(up to 188 ms), and in 35 the page's main thread did little: WebKit's collector or its compositor, which the bench cannot tell apart.

**Read again first**, once [B-276](B-276-the-bench-lets-go-of-a-played-page.md) is in: 34 of the 35 and 16 of the 22 fell in the last three visits of eleven, with every page ever played still in memory. If the column then holds, this item is dropped.

- **To find first**: a Web Inspector timeline over a tooltip leaving, a carousel turning back and a keyframe loss, the three with the most of the 35.
- AC: every red cell of Safari's column has its cause named with a number, and is fixed here or by an item of its own.
- Anchors: `scripts/motion-browser.mjs`
