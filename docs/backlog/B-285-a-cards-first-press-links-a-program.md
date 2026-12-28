---
id: B-285
title: "A card's first press links a GPU program"
status: done
priority: P3
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-285 — A card's first press links a GPU program

`node scripts/gpu-programs.mjs` finds one program linked inside a gesture where [B-227](B-227-gpu-programs-before-the-gesture.md) left none: `8fae3d74`, in the first press of a card or, on a slower page, of
the list item after it. It fills a path's wedges into the stencil and has an empty fragment shader, so it links in 0.6 to 0.9 ms on the M1, and `COLD=1`, which marks a program by its
colour, cannot make it new. What it costs where compiling is slowest, through Direct3D, is not known ([B-254](B-254-the-warm-up-on-windows.md)).

- **To find first**: which draw it is, and since which commit. The steps' paths go through the atlas or the CPU; this one goes to neither.
- **The decision.** A step of `ProgramWarmUp` for it, as for the rest.
- AC: `scripts/gpu-programs.mjs` finds no program linked inside a gesture and exits 0; no step links one that nobody draws with.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.kt`, `scripts/gpu-programs.mjs`

## Found and mended, 2026-12-28

**It is any small contour in a frame that draws few.** Skia puts small paths into an atlas and fills it by one of two programs: this one where all that is in the atlas comes to fifty verbs or fewer. While the
page of bodies opens, its bodies are in the atlas with the steps' contours, and there are never so few; the first press, on a page at rest, is the first such frame. So no kind of drawing was missing from
the steps, only the quiet.

- The last step, one small contour, is drawn for thirty frames: on the M1 the program comes some ten frames after the other steps are done, 0.5 to 0.9 s before the press. In four runs of the changed page no
  program is linked inside a gesture; of `main`, one in each of two. The page links the same 63 as before.
- Tried and dropped: a contour drawn without smoothing, which goes past the atlas. One run of it read 0, by chance, the page having been quiet for a frame while it opened; two more read 1, and it linked a
  program nobody else draws with. One run is no reading here.
- In one of those two runs of `main` the body's own program off the pixel grid came at the first venom instead of while the page opened. It was not seen again.
- Not looked for: since which commit. Not measured: Windows, [B-254](B-254-the-warm-up-on-windows.md).

- [x] `scripts/gpu-programs.mjs` finds no program linked inside a gesture and exits 0 (`logs/b-285/`)
- [x] no step links one that nobody draws with
