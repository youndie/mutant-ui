---
id: B-287
title: "The collector does not take frames on an iPhone"
status: done
priority: P0
size: L
stage: stage-7-smooth
blocked_by: []
---

# B-287 — The collector does not take frames on an iPhone

At 120 Hz an iPhone 17 holds 4 kinds of 20 ([B-219](B-219-the-baseline-on-every-platform.md)). In seven of ten intervals over 1.5 T the main thread did nothing for a frame, and it is
Kotlin/Native's collector that takes them. It runs some 540 times a visit, seven a second, and the pauses it reports come to 0.4 ms each: what it takes is more than what it reports.

| Version, three visits each | Collections a visit | Intervals over 1.5 T with an idle thread |
|---|---|---|
| `98a4236a`, 23 December | 160 | 12 |
| `41b01cce`, the last good one | 148 | 14 |
| `f9a98c64`, the bench lets go of its pages | 541 | 77 |
| `78526ee5`, three times over | 534 | 89 |
| `78526ee5`, the app's `GC.minHeapBytes` at 128 MB | 81 | 8 |

Where it runs seldom, in the first two versions and in the last, 97 to 100 % of these intervals lie within 60 ms of a collection, where chance would put a quarter or less. At seven a second nearly any
interval does, so there it is the count that says it: they go with the collections, version by version (`logs/b-219/beside-a-collection.py`).

**It is not a regression of the kit's.** Until [B-276](B-276-the-bench-lets-go-of-a-played-page.md) the bench kept every page it had played, and with a heap that large the collector ran seldom. A consumer's app has
no such leak, so the reading of 23 December flattered the kit. With the larger floor 15 kinds of 20 are held, over three visits, and the thread's own long frames halve as well.

**The simulator counts the same collections**, on an M1 with iOS 27.0, at 60 Hz: 500 to 506 a visit by default and 81 to 82 with the larger floor. So the work is measured there
(`scripts/sim-bench.sh motion`), and the phone reads the result. It shows the lost frames only faintly: 24 to 32 such intervals a visit against 15 to 18, in three runs of two visits and two. By default 98 to 100 % of
them lie beside a collection; with the larger floor 17 to 31 %, about what chance gives, so those are the simulator's own. It holds 17 or 18 kinds of 20 where the phone holds 4: no verdict is read there. Its first
run after a boot is thrown away, the Mac being busy with the boot itself. Logs in `logs/b-287/`.

- **The decision to test.** The kit throws away less: a body's field, its layers and its outline are new arrays on every tick, 0.9 MB for a card by [B-06](B-06-frame-cost.md)'s estimate, and each body has a
  use for the same ones again at the next. [B-281](B-281-less-garbage-on-the-jvm.md) asks it for the JVM; the arrays are the same, so whichever comes first reads the other.
- **The app's setting is the app's.** `GC.minHeapBytes` is one line in a consumer's `main` and costs it memory. The kit does not set it; whether the sample does and the README names it is decided once it is
  known what is left without it.
- **To find first**: what is allocated, by size and by place, over one visit; and what the collector does to the main thread beside its pauses.
- Not tried: marking in one thread (`kotlin.native.binary.gcMarkSingleThreaded`): the build with it in `gradle.properties` came out the same to the byte.
- Rejected: a simpler picture while things move. The owner, 2026-12-27: not for now.

- AC:
  - on the simulator, by default: no more than 130 collections a visit, a quarter of today's
  - on the iPhone 17, three runs of eleven visits with the default collector: no more than a quarter of the collections there too, and the kinds held named
  - no golden moves
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Field.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Frame.kt`,
  `sample/src/iosMain/kotlin/io/github/youndie/mutant/sample/IosMotionHost.kt`

## Iteration 1, 2026-12-28: the walk of the contour

**What was allocated**, by a flight recording of one visit on the M1's JVM without a window: 7.3 GB, of which 5.5 were the scratch arrays of the marching squares. For each line of each frame of each body
they were made anew, five of them as long as the grid or longer, and let go at once. A card made 2.3 MB a tick, where its field is 83 KB.

- **A line is walked in two rows.** A point on an edge is met again only by the cells beside it, so the edges of the row above and of the row below are all there is to remember, and the rest is as long as the
  line. The order of the points is the one it was, so the paths are the engine's to the byte (`GeneratorExactnessTest`). What is left of the arrays is kept for the next line, on any thread.
- **Smaller ones with it**: a list for each column of a field, two copies of each loop on its way to a path, and an array of two in the hypotenuse, which is asked for at every node.
- `FrameGarbageTest` holds a tick to its field and 100 KB beside it; before, a card made 2.3 MB and fails it. A card makes 153 KB, a drawer 349.
- The visit makes 0.88 GB, most of what is left being the fields themselves.

**On the simulator**, three visits: **40 collections a visit, from 500**, and 25 ms of pauses from 172. It is half of what the larger heap floor gave, with the app's default. The long intervals with an idle
thread are as many as with that floor, 15, and 7 % of them lie beside a collection, as many as chance puts there.

- [x] on the simulator, by default: 40 collections a visit
- [x] on the iPhone 17: below
- [x] no golden moved

## On the iPhone, 2026-12-29: 19 kinds of 20

Three processes of eleven visits at `ae02cb3d`, iPhone 17, iOS 27.2.1, 120 Hz, on a charger, the floor holding in all (`logs/b-287/2026-12-29-iphone-17-*`), beside the first of the three before this item:

| a visit | `78526ee5`, 28 December | now |
|---|---|---|
| collections | 512 | **49** |
| their pauses | 214 ms | 43 to 46 ms |
| intervals over 1.5 T | 129 | **5 to 6** |
| of them with an idle thread, the collector's | 96 | **0** |
| kinds held | 4 of 20 | **19 of 20** |

- **The nineteen miss 0 to 0.28 %**, the three processes alike, the first at fair heat and the others at nominal.
- **The one that is left is the menu**, 1.01 % missed but a frame of 25 ms or more at each opening. It is not the collector's: [B-294](B-294-a-menu-opens-without-the-keyboard.md).
- The collections are a tenth of what they were, where a quarter was asked for, with the app's own collector as it comes: neither the sample nor the README names `GC.minHeapBytes`.

- [x] on the iPhone 17, three runs: 49 collections a visit from 512, 19 kinds of 20 held

