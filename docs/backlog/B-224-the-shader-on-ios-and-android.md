---
id: B-224
title: "The body shader on iOS and on Android 13 and later"
status: open
priority: P2
size: M
stage: stage-7-smooth
blocked_by: [B-219]
---

# B-224 — The body shader on iOS and on Android 13 and later

`bodyShaderSupported` is false on iOS and Android because B-110's spike was not written for them, not because it was
measured: Compose on iOS is Skia, with the same runtime effects the browser uses, and Android has `RuntimeShader` from
API 33. Android held 60 frames a second by paths at rest (B-138); an iPhone at 120 Hz is unmeasured, and the morph
([B-230](B-230-two-bodies-as-one-field.md)) redraws its contour on every frame.

- **The decision waits for the baseline.** Built where [B-219](B-219-the-baseline-on-every-platform.md) or B-230 shows
  paths missing the bar, and dropped where they hold it. The default changes on a host only with its own A/B.
- Android below 13 keeps its paths, so on Android both ways stay for good.
- Rejected: turning it on everywhere for one code path: on the desktop it moves the goldens for no gain (D23).

- AC: the A/B on the iPhone 17 and the Pixel 6a, paths against the shader, on the red gestures and at rest, one rotation;
  a default per host with its number; the outlines looked at on both phones.
- Anchors: `mutant-core/src/iosMain/kotlin/io/github/youndie/mutant/surface/BodyShader.ios.kt`,
  `mutant-core/src/androidMain/kotlin/io/github/youndie/mutant/surface/BodyShader.android.kt`
