---
id: B-219
title: "The motion baseline on every platform"
status: open
priority: P0
size: M
stage: stage-7-smooth
blocked_by: [B-216, B-217, B-218]
---

# B-219 — The motion baseline on every platform

Where the kit stands against [B-245](B-245-the-bar-for-smooth-motion.md) is not known, so what to fix first is a guess.

- **The decision.** One round of the motion bench over the whole matrix at one commit, and the red cells become items
  here, in the order of what a user meets: a press and a scroll before a picker. The items below that name a cause found
  by reading (B-222 to B-227) are re-ranked by it; one whose gesture is green everywhere is dropped, not built.
- For each red cell, a profile of that gesture on that host, so its item starts from where the time goes.
- **From [B-261](B-261-a-tongue-keeps-its-outline-between-ticks.md):** on the Pixel, the pull to refresh at `5a70b97f` and at the round's commit: a pulled
  tongue is drawn anew on every frame since, 0.24 ms more on the M1.
- **Order.** The Mac's hosts with nothing building; the phones cool, on mains, battery temperature before and after.

- AC: a table host × gesture with held, not held or void in every cell; raw logs in this item's directory under `logs/`;
  an item or a named existing item for every red cell.
- Anchors: `logs/README.md`

## Round one, 2026-12-27: the Mac's three hosts

At `41b01cce`, three processes of 11 visits a host on the M1, on mains, nothing building; logs in [`logs/b-219/`](../../logs/README.md). The floor holds in all nine
runs. The item stays open: the phones and Windows are to come.

| Gesture | JVM | Chrome, macOS | Safari, macOS |
|---|---|---|---|
| PressAndRelease | **not held**: p95 3 T, max 23 T | held | held |
| Pour | **not held**: p95 3 T, max 4 T | held | held |
| Melt | held | held | held |
| Slide | **not held**: max 4 T | held | held |
| Venom | **not held**: p95 3 T, missed 2.13 % | held | held |
| Tabs | held | held | held |
| Carousel | **not held**: p95 4 T, max 4 T | held | **not held**: p95 3 T, max 4 T |
| CardTunesInAndOut | **not held**: max 5 T | held | held |
| PullToRefresh | held | held | held |
| ScrollAndFling | held | held | **not held**: max 4 T |
| Menu | **not held**: first 5 T | **not held**: first 15 T | **not held**: max 8 T, first 17 T |
| Tooltip | **not held**: p95 4 T, max 4 T | held | **not held**: p95 3 T, max 4 T |
| Snackbar | **not held**: max 4 T | held | held |
| ScreenChange | held | held | **not held**: max 7 T |
| Sheet | **not held**: p95 6 T, max 6 T, first 7 T | held | **not held**: p95 3 T, missed 4.32 % |
| SheetDragged | held | held | **not held**: max 8 T, missed 8.66 % |
| Drawer | **not held**: p95 3 T, max 4 T | held | **not held**: missed 2.20 % |
| DrawerDragged | **not held**: max 4 T | held | **not held**: p95 3 T, max 11 T, missed 2.41 % |
| Dialog | held | held | held |
| KeyframeLossUnderAScroll | **not held**: p95 4 T, max 5 T | held | **not held**: p95 3 T, max 4 T |

**The table is not the last word on two of its columns.** The bench kept every page it had played ([B-276](B-276-the-bench-lets-go-of-a-played-page.md)), so the heap grew by some 70 MB
a visit. In Safari 34 of the 35 long intervals that were not the page's own work, and 16 of the 22 that were, fell in the last three visits of eleven; on the JVM the longest pause of the
collector grew from 31 to 63 ms. Both columns are measured again once it is mended. What stands: Chrome's column, and on the JVM a sheet and a drawer coming in and the
venom in a drawer, which are the thread's own work and the same in every visit.

What is not told by the table:

- **The JVM's red is three places and the collector.** Of 162 intervals over 2.5 T, 111 are the event thread's work, of which 105 are a sheet coming in, a drawer coming
  in and the venom, mostly the drawer's; 43 are the collector's.
- The press of 379 ms came once, 9 s into the first run, while this Mac was also reading the phone's log. It stays in the table.

| Host | Cell | Why |
|---|---|---|
| Chrome, Android | void, every kind | the floor: [B-280](B-280-the-blank-page-wakes-the-collector.md) |
| Android | not measured | out of memory in the fourth visit, the bench's own doing: [B-276](B-276-the-bench-lets-go-of-a-played-page.md) |
| iOS; Safari, iOS | not measured | the phone was not there |
| Desktop JVM and Chrome, Windows | not measured | no machine |

**The Pixel's Chrome, tried three ways, all void.** Three runs of 11 visits; one more begun at 29.8 °C, as heat was the first guess; twelve of 3 visits, the protocol
written down first, on a reading of the first trace that was wrong (a stall at five minutes, where the stall belongs to the blank page). In the runs of 11 and of 3 visits
alike the worst are the drawer dragged, 15 % of intervals missed, a press and a carousel, 9 to 10 %. These are no cells.

**Every red cell's item**: sheet and drawer in, [B-277](B-277-a-sheet-and-a-drawer-open-within-a-frame.md); venom, [B-278](B-278-the-venom-in-a-drawer.md); menu, [B-279](B-279-the-first-menu-in-a-browser.md); press, pour, slide, carousel, cards, tooltip, snackbar, drawer dragged and keyframe loss
on the JVM, [B-281](B-281-less-garbage-on-the-jvm.md); Safari's others, [B-282](B-282-what-stops-safari.md). **Still to do**: the pull to refresh at `5a70b97f` against today's on the Pixel (B-261), the phones, Windows.
