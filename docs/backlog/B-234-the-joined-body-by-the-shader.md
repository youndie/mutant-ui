---
id: B-234
title: "A joined body drawn by the shader"
status: open
priority: P1
size: M
stage: stage-8-morph
blocked_by: [B-233]
---

# B-234 — A joined body drawn by the shader

In the browser the CPU is the page's one thread and a joined pair changes its contour on every frame of a move. The
shader already reads a body's field as a texture and marches the cells around each pixel, so two fields at two offsets
are two reads and one smooth minimum: moving a body then changes a uniform and builds nothing.

- **The decision.** The body's shader takes up to four fields, their offsets and the neck's strands as uniforms. A larger
  cluster is drawn by paths. The distance near the contour is exact for one body because its cells are marched; for a
  join it comes from the joined values of the same cells, so the outline keeps its width through the neck. B-230 tried both:
  the smooth minimum of two pixel distances tears the neck's edge, the join at the nodes is 0.098 % off the paths at worst.
- It runs where [B-230](B-230-two-bodies-as-one-field.md) chose it: the browser, and iOS and Android 13 if
  [B-224](B-224-the-shader-on-ios-and-android.md) brings the shader there.
- Channels become numbers only through `c5`, `c6`, `c8` (B-167).

- From [B-233](B-233-mutant-morph-group.md): in the browser a body in reach of another is drawn by paths until this is built, whether a
  neck stands or not; each body draws its own side, over its neighbour's by `k / 4 + 2` dp.
- From [B-232](B-232-the-life-of-a-neck.md): the strands are two capsules a pair, each with its two radii, blended over 4 dp after
  the drips with no noise, and a pair's share of the radius, 0…1, is a uniform too.
- Read first: what the neck's pixels cost the GPU, five texels for one, in Chrome on the Mac and on the Pixel 6a. B-230 did
  not. If it misses the bar, the browser joins by paths.
- The small holes between drips, which the paths drop and the shader draws, are to be the same in both. In a group they are
  shut in the field itself ([B-231](B-231-the-joined-field.md)), so a field drawn from there has none.
- What B-231 joins is more than two fields: the bodies without drips, the drips over them, the noise, the give of a web and
  the mosaic's melting. The shader takes either those layers or the joined values, uploaded; the second breaks "no texture
  between ticks". Settle it before building.
- From [B-235](B-235-two-looks-in-one-body.md): the later body of a pair ends at the seam, half the difference of the two distances and a
  wave, but only where the earlier one's fill lies under it; the outline's width, the shadow's clip and the red's line are
  each one more value at a node there, and here one more expression a pixel.
- The reading asked for above needed the phone; it is below (2026-12-28).

- AC:
  - against the paths, a pair at eight gaps in both themes is within the body shader's own parity line, 0.5 %
  - ~~a move of a joined pair uploads no texture between ticks (counted)~~ (2026-12-28: it uploads its joined values, see below)
  - on the Pixel 6a in Chrome a pair under a finger holds B-245's bar; the outlines looked at on the phone
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyShader.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyShaderField.kt`

## The reading asked for first, 2026-12-28: the GPU can

B-230's shader, two fields and the join at the nodes of the nearer one's grid, in a page of its own, on two real fields. Forty draws of a pair at 2.625 pixels a dp and a read of one pixel that waits for them, the median of eight
rounds (`logs/b-234/`). Without the still layers and the flow lines, and in full precision throughout, where the kit's shader has halves.

| ms a draw | Pixel 6a, Mali-G78 | M1 |
|---|---|---|
| a card alone, for the scale of it | 1.09 | 0.77 |
| a snackbar alone; a round button alone | 0.83; 0.35 | 0.76; 0.25 |
| the two, out of reach | 1.38 | 0.82 |
| **the two, 8 dp apart; touching** | **2.54; 2.16** | 2.55; 2.59 |
| two chips, 2 dp apart; 8 | 0.91; 0.97 | 0.79; 0.83 |

- **A pair costs the phone's GPU about a millisecond more than its two bodies apart**, of the 16.7 a frame has. By paths the same moment takes the page's one thread 25 to 30 ms at the 95th percentile
  ([B-283](B-283-the-demo-of-joining-bodies.md)). So the browser joins by the shader.
- **What it does not tell**: the phone may clock its GPU higher under forty draws in a row than under one a frame. That is read again in the kit itself.

## Settled before building, 2026-12-28: the shader is given the joined values

The demo's library in headless Chrome on the M1, at the Pixel's size, sampled every 200 µs with the names kept (`logs/b-234/`): the round button's actions let out and back six times, 8.7 s.

| ms of the page's thread | the actions, out and back | the library at rest |
|---|---|---|
| the join: its values | some 1 600 | 353 with its lines |
| the join: lines marched, smoothed and made into paths | some 260 | |
| Skia playing the page back, mostly paths | 773 | **1 197** |
| Skia's flush | 409 | 290 |
| the fields and brushes of all bodies, a tick | 1 086 | 670 |

- **A joined body that stands is dear too**: the filter's four chips are one piece, and Skia cuts their paths into triangles on every frame of a page where nothing moves. The shader takes that away, whoever
  computes the values.
- **The decision: the joined values, uploaded.** What [B-231](B-231-the-joined-field.md) joins is the bodies without drips, every drip run over them again, strands, clean zones that keep the join out, seams and outlines that thin on the way
  to them. In the shader that is a loop over some twenty capsules at each of up to thirty-six nodes a pixel, and a second copy of rules the paths, iOS and Android keep. From the same values both ways draw one shape.
- **So the second criterion goes**: a move of a joined pair uploads its values on every frame. A body's texture is 14 to 21 thousand nodes of two bytes. What it costs is read when built, and on the phone.
- Rejected: all of it in the shader, as above; the smooth minimum of two fields alone, which is what was timed on the GPU: it is not the shape the kit draws.

## Iteration 1, 2026-12-28: the values, cheaper

The values are the page's to compute either way, so they came first. What a node asks of the strands, the zones and the drips is sorted out once a row of nodes; and what it reads of each body it reads from an object and not from numbers in
arrays, which wasm checks by a call each. **The join takes 1 229 ms of the same run from 1 931**, and on the JVM about a tenth less.

- The lines are the ones they were, to the tenth of a dp: compared with the join as it was on 700 random groups of two to six bodies, 2 708 of them joined, with strands, pulls, zones, seams, buds and errors. The copy it was compared with is not
  kept; the goldens are.


## Iteration 2, 2026-12-28: a body that stands, by the shader

`JOINED_SKSL` is the body's shader with three more textures on the body's own grid: the joined shape for the highlight, what a shadow does not fall on, and, in one, how far a node is past the fill's end and how wide the outline is there. It
draws what [B-235](B-235-two-looks-in-one-body.md)'s paths do: an outline that ends round where the fill ends inside the shape and thins to its neighbour's, a highlight that keeps to its side of the seam, no shadow on a neighbour.

- **Against the paths**, a card and a round button at eight gaps, from 20 dp into each other to out of reach, in both themes, at 1 and 2.625 pixels a dp: 0.21 % of the pixels at most differ by more than 32 levels, bare or with every
  decoration, where the line is 0.5 and 0.8 (`JoinShaderParityTest`). Two lime bodies come to 0.28 %.
- **What it takes away**, headless Chrome on the M1, 8.7 s of the demo each:

| ms of the page's thread | before this item | now |
|---|---|---|
| the library at rest | 3 288 | **2 088** |
| the round button's actions, out and back six times | 5 909 | **4 628** |
| the search, out and back six times | 4 805 | **4 182** |

- **Still by paths**: a body on its way, out of another, into another or to another size, and those that were by paths before: a press, a pour, a slide, a focus ([B-223](B-223-a-hot-and-a-pouring-body-by-the-shader.md)). The search has the focus while it is
  open, so it gains the least.
- **Its programs are linked as the page loads**, four of them, where a page has a group: in none of the demo's gestures is one linked.
- `BodyShaderPrecisionTest` holds the new shader to the channels' rule too.
- **Two of `MorphGroupTest`'s expectations moved with it.** The browser drew a joined pair by paths, so the test asked its picture to be the paths' to the bit; now it is held to what a body alone is there, under 10 px over 90 levels. And whether a
  strand still holds was a count of pieces, which a strand 1.5 px thick is at the edge of: in the browser every frame of a catch and of a tear is compared with the paths' instead, 3 px apart at most between the bodies.
- **Looked at on the Pixel 6a**, 2026-12-28: the chips, the open dial, the message and its button, the dialog. Every outline, seam and shadow is there, as by paths (B-167).
- **On the phone its first form lost to the paths.** In turn, each run begun at 30 to 34 °C: by paths the demo ran at 60 frames a second, by the shader at 54 and at 38, the page's thread with less to do and the GPU with too much. A pixel by a line read each
  node of the grid for every cell it is a corner of, a hundred reads for thirty-six nodes, and once more for the ink.
- **Now every node is read once**, a row at a time, by the shader of a body alone too, and the ink's end is looked for only where a mark says it may be. On the Pixel's GPU, ms a draw (`logs/b-234/2026-12-28-shaders-gpu-pixel-6a.log`):

| | alone, before | now | joined, before | now |
|---|---|---|---|---|
| a chip | 0.46 | 0.49 | 0.83 | **0.54** |
| a round button | 0.69 | 0.46 | 1.07 | **0.55** |
| a snackbar | 1.42 | 1.03 | 1.96 | **1.48** |
| a card | 1.36 | 1.19 | 2.14 | **1.50** |

- **And the demo in the Pixel's Chrome**, the paths and the shader in turn, three runs each from 32 to 35 °C, twelve of a gesture a run (`logs/b-234/2026-12-29-pixel-6a-demo-in-turn.log`), intervals missed:

| | by paths | by the shader |
|---|---|---|
| the round button's actions, out | 15 to 21 % | **6 to 8 %** |
| and back | 6 to 10 % | 4 to 7 % |
| the search, out | 15 to 38 % | **6 to 10 %** |
| and back | 15 to 32 % | **7 to 8 %** |

  Its frames come at 60 a second in all three. The bar, 2 %, is not reached: one long frame a gesture is left, 50 to 87 ms at the median, and the bodies on their way.
- **Found on the way**: a node within half a step of a line was on one side of it here and on the other in the texture. A pixel far from every mark takes its side from one node now, so the marks are made from the values as the texture holds them.

- [x] against the paths, a pair at eight gaps in both themes is within the body shader's own parity line, 0.5 %
- [ ] on the Pixel 6a in Chrome a pair under a finger holds B-245's bar; the outlines looked at on the phone: done

## Iteration 3, 2026-12-29: a focus, and what is packed

Where the page's thread went by then, headless Chrome on the M1, the search out and back six times and the round button's actions the same:

- **A body with the focus was still drawn by paths**, for its four brackets, and while the search is open that is the widest body of the page: 986 ms of 4 253 went to playing it back. The brackets stand outside the outline and over all of it, so they are drawn over the shader's body.
  `BodyShaderParityTest` holds three focused bodies to the line of any other. It is the focus of [B-223](B-223-a-hot-and-a-pouring-body-by-the-shader.md)'s list.
- **A field is packed for its texture with less asked of every node**, by a joined body on every frame of a neighbour's move: 379 ms of the actions' run, from 483.

| ms of the page's thread in 8.7 s | before this iteration | now |
|---|---|---|
| the search, out and back six times | 4 253 | **3 647** |
| the round button's actions | 4 867 | 4 748 |

**What is left of a move**, the actions' run: the joined values 900 ms, Skia playing the moving bodies' paths some 400, their lines 270, the values packed 380. So a body on its way by the shader would save some 670 and cost the packing of its own, and its mosaic and dead pixels, which move with it,
would have to be made into an image on every frame. Whether that pays is to be read on the phone first, and the joined values are the larger part.

- [ ] on the Pixel 6a in Chrome a pair under a finger holds B-245's bar: 3.5 to 5.6 % missed, where the bar is 2

**On the phone**, 2026-12-29, and a correction. The recorder of the demo's gestures, a script beside the repository, lost a frame whenever the page had no moment between two of them, and read three frames of 25 ms as one of 75. So the table of iteration 2 is wrong in its numbers, "one long frame a gesture" among them;
the motion bench counts in another way and is not touched. Read again by one that loses none (`logs/b-234/demo-frames.mjs.txt`), each run begun with a cool case
([B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)), two runs a build, twelve of a gesture a run, intervals of over 25 ms:

| | by paths | by the shader | and with this iteration |
|---|---|---|---|
| the round button's actions, out | 19.3 and 19.4 % | 6.3 and 4.1 % | **4.4 and 4.0 %** |
| and back | 6.5 and 6.9 | 3.7 and 3.9 | **4.0 and 3.9** |
| the search, out | 16.6 and 16.0 | 6.5 and 7.6 | **5.6 and 4.0** |
| and back | 13.9 and 14.5 | 6.7 and 5.1 | **3.5 and 3.7** |
| frames a second over the run | 54 | 58 | **59** |

- **On a hot phone too the shader is the better**: at a case of 44 °C and the GPU at 202 MHz the demo runs at 31 to 33 frames a second by it and at 26 to 27 by paths.
- **What is left** is two or three frames of 25 to 35 ms a gesture: in the first 200 ms, where the move begins, and, of the search, about 550 ms in, where it ends.

## Iteration 4, 2026-12-29: the join made cheaper, and not taken

**Where a late frame's time goes**, the round button's actions coming out in the Pixel's Chrome, by a trace with the functions' names, the 23 frames of over 20 ms in the first 350 ms of four gestures: 24.0 ms a frame.

| ms a frame | |
|---|---|
| the joined values of the bodies (`FieldJoin.fields`) | **7.7** |
| Skia, the pictures played back and sent to the GPU | 4.4 |
| the lines drawn from the values, the frames of the bodies on their way, what is beside each | 4.0 |
| Compose: the composition, the layout | 1.7 |
| the rest, scattered | 6.2 |

**What was tried**: a node that lies under the body it comes out of is not worked out (5 000 of 8 000 dear ones as the actions set out), a neighbour's row is found once a row, a strand is asked for only near one, and arrays are copied where they were filled.
In headless Chrome on the M1 the join came to some four fifths of its time. Held to the old one at every node of the demo's joins and of every joined test, it gave the same values to the bit wherever anything shows.

**On the phone it does not show**, runs begun at a case of 35.5 °C, twelve of a gesture a run, intervals missed (`logs/b-234/2026-12-29-pixel-6a-demo-join-where-it-shows.log`):

| | `main`, two runs | with it, three |
|---|---|---|
| the round button's actions, out | 3.5 and 4.9 % | 2.3, 4.2 and 4.3 % |
| and back | 2.1 and 1.4 | 2.5, 4.4 and 3.5 |
| the search, out | 4.7 and 4.4 | 4.2, 5.7 and 3.9 |
| and back | 3.2 and 3.3 | 3.3, 3.2 and 4.1 |

- **Not taken**, the owner's word: 1 to 2 ms of a frame of 24 do not bring it under 16.7, and the code is a hundred lines longer. The change is kept as `logs/b-234/2026-12-29-join-where-it-shows.patch.txt`, with its test.
- **So the bar is not reached by any one part made cheaper.** A late frame has 7 ms too many, and only the join is as large as that. What would take it away whole is the join worked out on the GPU, from the neighbours' own textures: a large change, and the phone's GPU is what a hot phone has least of
  ([B-211](B-211-two-levels-of-frame-work-in-the-phones-chrome.md)).
- Tried and wrong: a tighter rule for a neighbour too far to be felt. It leaves out as many nodes again, moves what is told of the fill's end, and saves nothing to be measured.
