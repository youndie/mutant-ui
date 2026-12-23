---
id: B-214
title: "The first keyframe loss stops the page while Skia compiles its programs"
status: done
priority: P2
size: S
stage: stage-6-later
blocked_by: []
---

# B-214 — The first keyframe loss stops the page while Skia compiles its programs

The owner, in chat on 2026-12-18: right before the keyframe loss plays, the whole interface freezes for a fraction of a
second — only the first loss after the page opens, in the browser on a loaded Windows machine, on the Pages sheet
(`youndie.github.io/mutant-ui`).

- **The cause, measured.** Not the main thread: on an idle Mac the first loss's frame takes 36–54 ms (later ones 7–11).
  It is the GPU. A clip that is not a rectangle Skia makes a mask of, and every kind of draw under it (a fill, an image, a
  path through the path atlas, the body's shader) takes a GPU program of its own, linked lazily at the frame's flush and
  never again. B-48's loss draws its bodies under B-163's cut, a band 10⁵ px wide less its blocks, masked on the CPU; a
  body's mosaic clips by its contour less its squares, masked through the atlas. Counted by hooking WebGL's
  `linkProgram` in a real-GPU Chrome window, programs linked after the page settled:
  - the sheet: 7 in one frame 4.5 s after load (a mosaic, as the first loss is due; they compile with the loss's start
    switched off as well);
  - `?scene=app` (B-213): 4 in the first loss's frame — the bodies' SDF shader (B-131), their still layers' image, and
    the two drawn under the cut's CPU mask.

  An idle Mac links one in about 2 ms; under load, 100–400 ms each: stalls of 450–517 ms at the first loss on
  `?scene=app` and of 1016 ms on the sheet, measured on this Mac with other sessions' builds running. Chrome on Windows
  compiles through ANGLE's D3D back end, slower again.
- **The decision and its reason.** Compile them while the page loads, in the browser only (`warmsClipPrograms`; the
  desktop's goldens are drawn without it):
  - `warmClipPrograms` (`ClipWarmUp.kt`; since [B-227](B-227-gpu-programs-before-the-gesture.md) `ProgramWarmUp`, a step a
    frame): once a page, the first body whose 128 px square from its corner is wholly in
    the window draws each kind once under both clips (a rectangle less blocks, through the atlas; a band 10⁵ px wide less
    blocks, on the CPU), into a layer composited at 1/255;
  - `MoshScene.warmUp`: a scene draws its own bodies that meet the next loss's band under that band's cut, with the band
    drawn as the loss draws it, into a layer at 1/255 — at the first draw where every body has drawn, and again as the
    pieces are prepared ahead (B-159), while the scene is in the window.
  Either changes a pixel by one level at most, once, in a frame of the page's load or of B-159's lead.
- **Rejected:** a warm-up out of the window (Skia drops a layer that lies wholly off the target with everything in it,
  which compiles nothing — and so does a loss there, which is why the sheet's off-screen loss specimen compiles when it
  is scrolled to); the generic warm-up alone (it cannot draw the bodies' own shader under the cut: four programs stayed at
  `?scene=app`'s first loss); a stencil clip on the window's target (no program it compiled was among those left).

- AC:
  - no program links in the first loss's frame on `?scene=app`
  - on the sheet, fewer programs link after the page settles, none of them a loss's
  - the desktop's goldens do not move
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/ClipWarmUp.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantKeyframeLoss.kt`

## Result, 2026-12-18

On `fix/b-214-the-first-loss-compiles-ahead`, on this Mac (Chrome, ANGLE on Metal), the sample's production wasm
against `origin/main`'s, interleaved, three rounds; programs linked from 3 s after load to 11 s:

| page | main | this branch |
|---|---|---|
| sheet | 7, 7, 7 (at 4.5–5.5 s) | 2, 2, 2 |
| `?scene=app` | 4, 4, 9 | 0, 0, 2 |

The two left on the sheet are a stencil-and-cover fill (a stencil-only fragment program and the tessellation vertex
programs), drawn by something of the sheet other than a loss or a mosaic: a stencil clip on the window's target did not
compile them. The two in `?scene=app`'s third round came at 5.0 and 5.2 s, after the loss's frame, on a machine at a load
average of 268. Scrolled to the sheet's loss specimen, main linked 2 programs at its first loss and the branch none.

AC:

- [x] no program links in the first loss's frame on `?scene=app` — 0 in each round
- [x] on the sheet, fewer programs link after the page settles, none of them a loss's — 7 to 2, the 2 a stencil fill
- [x] the desktop's goldens do not move — `warmsClipPrograms` is `false` off the browser; `./gradlew check` green
