---
id: B-282
title: "A sheet in Safari misses too many frames"
status: open
priority: P2
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-282 — A sheet in Safari misses too many frames

In Safari on the M1 a sheet coming in or out misses 3.9 % of its intervals and one dragged 7.5 %, where 2 % is the bar; every other kind holds
([B-219](B-219-the-baseline-on-every-platform.md), round two). They are not stalls: the longest is 43 ms, but two and three frames in a row are late. In Chrome on the same Mac both hold.
A drawer is at the edge of the bar, 1.97 %.

This item asked what stops Safari at large, for ten red kinds. Eight of them were the bench's own memory ([B-276](B-276-the-bench-lets-go-of-a-played-page.md)).

- **To find first**: whether it is the page's work (13.7 ms a frame at the 95th percentile for a sheet, 18 dragged) or WebKit's compositing of a layer as wide as the window.
- AC: `node scripts/motion-browser.mjs … 11 safari`, three runs on the M1: `Sheet` and `SheetDragged` held.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantBottomSheet.kt`
