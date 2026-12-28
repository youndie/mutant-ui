---
id: B-282
title: "A sheet in Safari misses too many frames"
status: done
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

## Read again, 2026-12-28: both are held

Three runs of 11 visits at `2b925e61`, on the same Mac and Safari as round two's; nothing was done for the sheet itself in between. **Safari holds 20 kinds of 20**, the floor and the late frame reading as they must.
The logs are in `logs/b-282/`; their head says `-dirty` because the next item was being written beside the served build, whose hash is that of `2b925e61`.

| | missed, round two | missed now | work, p95, round two | now | longest, round two | now |
|---|---|---|---|---|---|---|
| Sheet | 3.90 % | 1.51 % | 13.7 ms | 11.0 ms | 42.5 ms | 33.8 ms |
| SheetDragged | 7.48 % | **1.96 %** | 18.0 ms | 14.2 ms | 42.3 ms | 33.7 ms |
| Drawer | 1.97 % | 0.57 % | 13.0 ms | 10.9 ms | 37.4 ms | 32.3 ms |
| DrawerDragged | 1.79 % | 0.63 % | 11.8 ms | 10.5 ms | 38.7 ms | 32.0 ms |

- **To what the item asked first**: the frames missed went down together with the page's own work, so that was at least most of it, and not WebKit's compositing alone. Which change did it was not told apart. Between the two readings
  a sheet's grid came to be built from its first measure (B-284) and a contour walked without its arrays (B-287).
- **A sheet dragged is held by a hair**: the bar is 2 %. What makes a sheet's frame dearer in the browser can bring it back.

- [x] three runs on the M1: `Sheet` and `SheetDragged` held
