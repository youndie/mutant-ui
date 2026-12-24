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
- The reading asked for above needs the phone, so the item waits for it (2026-12-24).

- AC:
  - against the paths, a pair at eight gaps in both themes is within the body shader's own parity line, 0.5 %
  - a move of a joined pair uploads no texture between ticks (counted)
  - on the Pixel 6a in Chrome a pair under a finger holds B-245's bar; the outlines looked at on the phone
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyShader.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyShaderField.kt`
