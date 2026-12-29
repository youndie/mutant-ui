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

## Round two, 2026-12-28: the mended bench

The bench lets go of its pages ([B-276](B-276-the-bench-lets-go-of-a-played-page.md)) and a panel waits for its bodies past the edge
([B-277](B-277-a-sheet-and-a-drawer-open-within-a-frame.md)). Three processes of 11 visits a host, the floor holding in every one. Chrome on macOS was not measured again: round one's
column stands, 19 of 20. The JVM's and the Pixel's logs are in `logs/b-277/`, Safari's in `logs/b-219/`, with the Pixel's before B-277 (7 of 20 held).

| Gesture | JVM | Safari, macOS | Android, Pixel 6a |
|---|---|---|---|
| PressAndRelease | **not held**: max 6 T | held | held |
| Pour | held | held | held |
| Melt | **not held**: max 4 T | held | held |
| Slide | held | held | held |
| Venom | **not held**: p95 3 T, missed 2.16 % | held | **not held**: p95 5 T, max 5 T, missed 4.96 % |
| Tabs | held | held | **not held**: first 5 T |
| Carousel | held | held | **not held**: p95 3 T, max 4 T |
| CardTunesInAndOut | **not held**: max 4 T | held | **not held**: p95 5 T, max 6 T, first 7 T |
| PullToRefresh | held | held | **not held**: first 9 T |
| ScrollAndFling | held | held | **not held**: p95 4 T, max 5 T, missed 2.53 %, first 5 T |
| Menu | held | held | **not held**: p95 6 T, max 6 T, first 5 T |
| Tooltip | held | held | held |
| Snackbar | held | held | **not held**: p95 4 T, max 5 T |
| ScreenChange | held | held | **not held**: p95 6 T, max 7 T, first 5 T |
| Sheet | held | **not held**: missed 3.90 % | held |
| SheetDragged | **not held**: max 4 T | **not held**: missed 7.48 % | held |
| Drawer | held | held | held |
| DrawerDragged | held | held | held |
| Dialog | held | held | **not held**: p95 3 T, max 4 T, first 5 T |
| KeyframeLossUnderAScroll | **not held**: p95 3 T | held | **not held**: p95 3 T |

- **Safari** had only the bench's memory against it: 18 of 20, from 10. A sheet is what is left, [B-282](B-282-what-stops-safari.md).
- **On the Pixel no long frame is the collector's or unexplained**: all 331 intervals over 2.5 T are the main thread's own work. 98 of them are the venom going down a drawer,
  one in nearly every such gesture ([B-278](B-278-the-venom-in-a-drawer.md)). The rest bring new bodies in: a fling 57, a screen 56, a menu 33, a card 28, a keyframe loss 21, a snackbar 15, a
  dialog 11 ([B-284](B-284-new-bodies-do-not-hold-up-the-frame.md)). At rest and in a move the thread has room: 1 to 6 ms a frame at the median.
- **On the JVM** 34 of 79 are the venom in a drawer and 20 the collector's, from 43, its longest pause no longer growing with the visits.
- A carousel's touch changed nothing 4 times of 66 in the Pixel's run before B-277, each a swipe back, and never in the three after it. Not looked into.

| Host | Cell | Why |
|---|---|---|
| Chrome, Android | void, every kind | the floor: [B-280](B-280-the-blank-page-wakes-the-collector.md) |
| iOS; Safari, iOS; Desktop JVM and Chrome, Windows | not measured | the devices were not there |

**After [B-278](B-278-the-venom-in-a-drawer.md)**, the same day, the JVM on the M1 holds 19 kinds of 20 over three runs; a keyframe loss under a scroll is left, its 95th percentile at 3 T
([B-281](B-281-less-garbage-on-the-jvm.md)). The logs are in `logs/b-278/`.

**The collector's long pauses on the JVM** are skiko's, one every thirty seconds, and a flag of the JVM's takes them away ([B-281](B-281-less-garbage-on-the-jvm.md)); with it, read again on 2026-12-29 with the Mac left alone, the JVM on the M1 holds **19 of 20** over three runs, no pause of the collector over 15 ms among them. A press is not held, by one: two frames of 59 and 64 ms in one press of 96, in the
first run, with neither the thread nor the collector at work: in that very second another tree of this repository was being checked out on the Mac. The other two runs have no such frame; so it was run again, and two more with it, at night with nothing else on the Mac: **19 of 20 once more**, a press held and the
tabs not, by one frame of 62 ms in 63, again with nothing at work in it. Over all six runs such frames come some two a run, on whatever is being played. It is this Mac or Compose's window, not a kind of gesture; what it is was not looked into. The logs are in `logs/b-281/`, `-quiet-*`.

**Chrome on the Pixel 6a, 2026-12-29: all 20 kinds held**, three processes of 11 visits, the floor holding in all, a change of screen by a hair ([B-280](B-280-the-blank-page-wakes-the-collector.md), which says on what condition); the logs are in `logs/b-280/`.

**The Pixel 6a natively with B-286 in: all 20 kinds held**, three processes of 11 visits, the floor holding in all ([B-286](B-286-the-carousel-goes-to-its-next-card.md)); the logs are in `logs/b-286/`.

**Safari on the M1 at `2b925e61`**, the same day: **20 kinds of 20**, over three runs, a sheet dragged by a hair ([B-282](B-282-what-stops-safari.md)). The logs are in `logs/b-282/`.

**The Pixel 6a natively, the same day**: 16 kinds of 20 at `a81af59b`, after B-278, B-279 and B-284's first part, and **19 of 20** after its second. The carousel is left, not held by its 95th percentile
([B-286](B-286-the-carousel-goes-to-its-next-card.md)). Three processes of 11 visits each, the floor holding in all; the logs are in `logs/b-284/`.

## The iPhone 17 natively, 2026-12-28

Three processes of 11 visits at `78526ee5`, iOS 27.2.1, 120 Hz, T 8.33 ms, on a charger, the floor holding in all. **4 kinds of 20 are held.** The logs are in `logs/b-219/`, `-iphone-17-*`.

| Gesture | iOS, iPhone 17 |
|---|---|
| PressAndRelease | **not held**: missed 2.32 % |
| Pour | **not held**: p95 3 T, missed 2.72 % |
| Melt | **not held**: p95 3 T, max 4 T, missed 3.18 % |
| Slide | **not held**: p95 3 T, missed 2.20 % |
| Venom | **not held**: p95 4 T, max 4 T |
| Tabs | **not held**: p95 3 T, missed 3.18 % |
| Carousel | **not held**: p95 4 T, max 4 T, missed 2.22 % |
| CardTunesInAndOut | **not held**: p95 3 T, max 4 T, missed 2.79 % |
| PullToRefresh | **not held**: p95 3 T, missed 2.03 % |
| ScrollAndFling | **not held**: p95 3 T, missed 3.30 % |
| Menu | **not held**: p95 4 T, max 6 T, missed 3.08 %, first 4 T |
| Tooltip | held |
| Snackbar | **not held**: p95 3 T, missed 2.43 % |
| ScreenChange | **not held**: p95 3 T, missed 2.85 % |
| Sheet | **not held**: p95 3 T |
| SheetDragged | held |
| Drawer | **not held**: p95 3 T |
| DrawerDragged | held |
| Dialog | held |
| KeyframeLossUnderAScroll | **not held**: p95 3 T |

- **It is one cause for most of it**: Kotlin/Native's collector, [B-287](B-287-less-garbage-on-ios.md). It is not heat: the losses do not grow from visit to visit, and the third run, begun at nominal heat, is as the
  first two, begun at fair. It is not B-284 either: `a81af59b` and `78526ee5`, two runs of three visits each in turn, have 82 and 94 such intervals a visit, and the later one has fewer of the thread's own, 39 from 57.
- **A menu is slow by itself too**: it loses the most frames to the thread's own work, 2.3 %.
- Left: the iPhone natively after [B-287](B-287-less-garbage-on-ios.md), and its Safari; Windows.

## The iPhone 17's browsers, 2026-12-29: a first reading

One process of 11 visits in each, at `ae02cb3d` as published, iOS 27.2.1, 60 Hz (T 17 ms by a clock of 1 ms), on a charger, the floor holding in both. Safari holds **15 of 20**, Chrome **17**. Both are WebKit, so where they differ is what one run cannot tell. The logs are in `logs/b-219/`, `2026-12-29-iphone-17-*`.
No cell of the matrix: three processes each are asked for.

| Gesture, intervals missed | Safari | Chrome |
|---|---|---|
| PressAndRelease | 1.28 %, **not held**: first run over 3 T, 78.0 ms | 0.00 % |
| Pour | 0.07 % | 0.00 % |
| Melt | 0.24 % | 0.15 % |
| Slide | 0.32 % | 0.23 % |
| Venom | 1.78 % | 1.28 % |
| Tabs | 0.30 % | 0.15 % |
| Carousel | 0.48 % | 0.14 % |
| CardTunesInAndOut | 0.55 % | 0.16 % |
| PullToRefresh | 0.21 % | 0.35 % |
| ScrollAndFling | 2.83 %, **not held**: missed over 2 % | 1.79 % |
| Menu | 0.30 %, **not held**: first run over 3 T, 79.0 ms | 0.15 %, **not held**: first run over 3 T, 106.0 ms |
| Tooltip | 0.45 % | 0.15 % |
| Snackbar | 0.16 % | 0.00 % |
| ScreenChange | 0.89 % | 0.37 % |
| Sheet | 0.68 % | 0.38 %, **not held**: over 3 T |
| SheetDragged | 1.25 % | 0.56 % |
| Drawer | 1.89 % | 1.72 % |
| DrawerDragged | 2.34 %, **not held**: missed over 2 % | 1.70 % |
| Dialog | 0.15 % | 0.22 % |
| KeyframeLossUnderAScroll | 4.56 %, **not held**: missed over 2 % | 3.80 %, **not held**: missed over 2 % |

- **The page's own work is 4 to 6 ms a frame at the median and 8 to 12 at p95**, of 17.
- **In both the loss under a scroll is not held**, 3.8 and 4.6 %: a frame of 26 to 30 ms at each step of the loss, 14 to 18 of them the page's work ([B-295](B-295-the-loss-under-a-scroll-on-an-iphone.md)).
- **In both the first menu of a page has a frame of 79 and 106 ms**, and no later one has; in Safari the first press too, 78 ms ([B-296](B-296-the-first-menu-in-an-iphones-browser.md)).
- `Sheet` in Chrome: one interval of 96 ms in 21 gestures.
- Left: two more processes of each; Windows. **The app natively holds 19 of 20**, three processes the same day, all but the menu: [B-287](B-287-less-garbage-on-ios.md), [B-294](B-294-a-menu-opens-without-the-keyboard.md).
