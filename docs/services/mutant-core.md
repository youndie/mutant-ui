---
id: mutant-core
title: mutant-core
type: service
module: mutant-core
tech_stack: [Kotlin Multiplatform, Compose Multiplatform]
owner: unassigned
depends_on:
  - sborka (build conventions and the `wip` catalog)
publishes: []
---

# mutant-core

## 1. Responsibility

The library module: the generator port, the tokens, the theme, the body renderer and the
components — everything a consumer of mutant-ui depends on (research D1). It owns no data and has no
API beyond its Kotlin surface. It deliberately does **not** hold the sample, the design references,
or any Material artefact; and its generator package does not depend on Compose.

## 2a. Code anchors

| File | What is there |
|---|---|
| `mutant-core/build.gradle.kts` | targets, dependencies, ABI validation, the test inputs, the iOS metadata exception |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/` | the library's root package |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/` | the generator, Compose-free: `Instances.kt` (instance, drips, flow lines, mosaic, dead pixels), `Field.kt` (field, marching squares, outline; the grid grows where a contour reaches its edge, [B-97](../backlog/B-97-a-risen-sheet-tears-a-wedge.md)), `Frame.kt` (a frame as the engine draws it) ([B-03](../backlog/B-03-generator-port.md); on a running clock the webs between drips are steadied, [B-84](../backlog/B-84-drip-webs-flip-every-tick.md)), `Transitions.kt` (venom, pour, error blocks, [B-04](../backlog/B-04-transition-geometry.md)) |
| `mutant-core/src/commonTest/kotlin/io/github/youndie/mutant/gen/goldens/` | the generator's goldens, written by `scripts/gen-goldens.mjs` |
| `mutant-core/src/commonTest/kotlin/io/github/youndie/mutant/gen/GeneratorGoldenTest.kt` | the port held to the goldens on every target |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/clock/MutantClock.kt` | the kit clock, its provider and its readers ([B-07](../backlog/B-07-kit-clock.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/tokens/MutantTokens.kt` | the generated tokens: public `MutantColors` and `MutantPalettes`, internal type, grid, profiles, motion, genome ([B-08](../backlog/B-08-token-generator.md)) |
| `scripts/tokens.mjs` | writes them from `mutant-tokens.json` and the engine's `static K` and `TH`; `--check` in the gate |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/` | `MutantSurface` and the body renderer (`BodyDrawing.kt`): layers, speckle, clean zone, the held instance ([B-10](../backlog/B-10-mutant-surface.md)); since [B-147](../backlog/B-147-the-code-put-in-order.md) `MutantSurface.kt` holds the composable, and beside it `CleanZone.kt`, `BodyAhead.kt` (the held instance, the frames built ahead), `RasterisedBody.kt`, `BodyView.kt` (where a body stands against the window), `BodyHeat.kt` (the boil), `BodyMoves.kt` (pour and slide; since [B-171](../backlog/B-171-transitions-reversed-from-where-they-stand.md) a change mid-way goes on from the picture shown) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyStates.kt` | the states: boil fill, running mosaic, seek bands, error, brackets, the disabled and clean bodies ([B-11](../backlog/B-11-surface-states.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantKeyframeLoss.kt` | `MutantKeyframeLoss`, the keyframe loss under a screen's content; its plan is `gen/KeyframeLoss.kt` ([B-48](../backlog/B-48-keyframe-loss.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyTransitions.kt` | pour, slide, melt, the venom's goo and spring ([B-12](../backlog/B-12-transitions.md)); under the pause a running pour, slide and melt end and a released press cools at once, so lifting it replays nothing ([B-176](../backlog/B-176-the-pause-lifted-replays-nothing.md)); `tune-in` and leaving, `MutantTune` and the mosaics over a body's slot ([B-179](../backlog/B-179-bodies-tune-in-as-they-appear.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantAppear.kt` | `MutantAppear`, the public host that tunes its content in and steps it out, and `MutantTuned`, the host a component that keeps its own visibility draws through ([B-179](../backlog/B-179-bodies-tune-in-as-they-appear.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantMorphGroup.kt` | `MutantMorphGroup`, the public group whose bodies join where they come near: who stands beside whom, the frame a body shares with its neighbours, the join of a tick made ahead; when a pair catches and tears and its strand are `gen/Neck.kt` ([B-232](../backlog/B-232-the-life-of-a-neck.md)); the joined shape is `gen/Join.kt` ([B-233](../backlog/B-233-mutant-morph-group.md), [B-231](../backlog/B-231-the-joined-field.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantMorphKey.kt` | `MutantMorphKey`, the public key under which one body of a group becomes another: the shape between the two is `gen/Morph.kt` ([B-236](../backlog/B-236-one-body-becomes-another.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantBud.kt` | how the body of a `MutantAppear` in a group comes out of its neighbour and goes back into it: when it sets out, where from, where it is ([B-237](../backlog/B-237-bodies-bud-and-return.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MorphTurn.kt` | a body on its way: what it leaves to the next that has its key ([B-236](../backlog/B-236-one-body-becomes-another.md)), and every body whose size changes, stretched while the size moves and run to its own instance once that has stood for a tick ([B-225](../backlog/B-225-a-body-whose-size-moves.md)); its still layers and look |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantPlaceKey.kt` | `mutantPlaceKey`, a body's default key: its body type and its place in the composition ([B-206](../backlog/B-206-default-keys-by-place.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/icons/` | `MutantIcons` and `MutantIcon`; `MutantIconPaths.kt` is generated by `scripts/icons.mjs` ([B-14](../backlog/B-14-icons-illustrations-patterns.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantButton.kt` | `MutantButton`, `MutantOutlinedButton`, `MutantTextButton` ([B-15](../backlog/B-15-button.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantIconButton.kt` | `MutantIconButton`, `MutantFab`, `MutantExtendedFab` ([B-16](../backlog/B-16-icon-button-and-fab.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSpeedDial.kt` | `MutantSpeedDial`, `MutantSpeedDialAction`: a FAB whose actions bud out of it ([B-271](../backlog/B-271-speed-dial.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantChip.kt` | `MutantChip` ([B-17](../backlog/B-17-chip.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantCheckbox.kt` | `MutantCheckbox`, `MutantRadioButton`, the control row ([B-18](../backlog/B-18-checkbox-and-radio-button.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSwitch.kt` | `MutantSwitch` ([B-19](../backlog/B-19-switch.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSlider.kt` | `MutantSlider`, the v1 slider ([B-30](../backlog/B-30-slider.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantCarousel.kt` | `MutantCarousel`, `MutantCarouselItem` ([B-47](../backlog/B-47-carousel.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantDatePicker.kt` | `MutantDatePicker`, `MutantTimePicker` ([B-45](../backlog/B-45-date-and-time-pickers.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantDataTable.kt` | `MutantDataTable`, `MutantTableColumn`, `MutantTableCellStyle` ([B-46](../backlog/B-46-data-table.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSearchBar.kt` | `MutantSearchBar`, `MutantSearchSuggestions`, `MutantSearchResult`, `MutantSearchResultLoading` ([B-44](../backlog/B-44-search-bar.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSegmentedButton.kt` | `MutantSegmentedButton` ([B-31](../backlog/B-31-segmented-button.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/VenomRun.kt` | the venom window's run, shared by the segmented button and the menu ([B-31](../backlog/B-31-segmented-button.md), [B-33](../backlog/B-33-menu.md)); it takes hold and lets go over 80 ms each ([B-246](../backlog/B-246-the-venom-takes-hold-over-frames.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantMenu.kt` | `MutantMenu`, `MutantDropdown` ([B-33](../backlog/B-33-menu.md)); it tunes in and steps out in its popup ([B-247](../backlog/B-247-the-menu-tunes-in.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantNavigationDrawer.kt` | `MutantNavigationDrawer`, `MutantDrawerItem` ([B-34](../backlog/B-34-navigation-drawer.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantTooltip.kt` | `MutantTooltipBox` and its plate ([B-32](../backlog/B-32-tooltip.md)), kept inside the window and wrapped ([B-200](../backlog/B-200-the-tooltip-at-the-edges.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantBottomSheet.kt` | `MutantBottomSheet`, its window and tear line ([B-35](../backlog/B-35-bottom-sheet.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/PanelDrag.kt` | `PanelDrag` and `panelDrag`: the drawer and the sheet dragged by a finger or a mouse, their settle and close glides ([B-183](../backlog/B-183-the-drawer-and-the-sheet-follow-a-finger.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt` | `MutantPullToRefresh`, its tongue, pill and pull ([B-36](../backlog/B-36-pull-to-refresh.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantTextField.kt` | `MutantTextField` and its block caret ([B-20](../backlog/B-20-text-field.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantCard.kt` | `MutantCard`, `MutantCardTitle`, `MutantCardSubtitle` ([B-21](../backlog/B-21-card.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantCocoon.kt` | `MutantCocoon`, the skeleton, and `CocoonMosaic`, its blocks and flicker ([B-22](../backlog/B-22-skeleton-cocoon.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantTopAppBar.kt` | `MutantTopAppBar` ([B-23](../backlog/B-23-top-app-bar-and-tabs.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantTabs.kt` | `MutantTabs`, `MutantTab` and the bar's run ([B-23](../backlog/B-23-top-app-bar-and-tabs.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantNavigationBar.kt` | `MutantNavigationBar`, `MutantNavigationItem` and the pill ([B-24](../backlog/B-24-navigation-bar.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantListItem.kt` | `MutantListItem` ([B-25](../backlog/B-25-list-item-divider-badge.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantDivider.kt` | `MutantDivider`, the tracking divider the top app bar and lists use ([B-25](../backlog/B-25-list-item-divider-badge.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantBadge.kt` | `MutantBadge`, full and compact, the navigation bar's too ([B-25](../backlog/B-25-list-item-divider-badge.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSnackbar.kt` | `MutantSnackbar` and its ride in and out ([B-26](../backlog/B-26-snackbar.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantSnackbarDock.kt` | `MutantSnackbarDock`: the screen's foot that a snackbar and a FAB share, the one lifting the other ([B-272](../backlog/B-272-snackbar-under-a-fab.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantProgress.kt` | `MutantLinearProgress` (determinate and the running band), `MutantCircularProgress`, the reel ([B-27](../backlog/B-27-progress.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantDialog.kt` | `MutantDialog`, `MutantDialogAction`, the held screen and the window's own clock ([B-28](../backlog/B-28-dialog.md)); `DialogHand`: the window comes out of a body of the screen and goes back into it, over the two clocks ([B-274](../backlog/B-274-button-becomes-a-dialog.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantEmptyState.kt` | `MutantEmptyState`, an illustration with its title, text and action ([B-29](../backlog/B-29-empty-state.md)) |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/components/ComponentParity.kt` | the shared fixture holding a component's page cells: body outside the clean zone, content by its bare twin |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantDivider.kt` | the tracking divider |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/components/ButtonParityTest.kt` | every button cell against the page, body and label, both themes |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/type/MutantLine.kt` | `cssLine`: text on Blink's line box, the faces' metrics ([B-52](../backlog/B-52-display-text-against-chrome.md)) |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/type/TextFloorTest.kt` | the text probes against Chrome, held by their ink's extent |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/pattern/MutantPattern.kt` | the four patterns and `Modifier.mutantPattern` |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/illustration/MutantIllustration.kt` | the six illustrations, composed of bodies |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/DesignParity.kt` | a composable against a Chrome reference, the diff written to `build/parity/` |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantTape.kt` | the Tape: `Modifier.mutantTape()` over a screen, the band's place, the grain tile ([B-13](../backlog/B-13-tape.md)); the Tape over the kit's popups, `mutantTapeOver` ([B-197](../backlog/B-197-the-tape-over-every-layer.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/TestSeams.kt` | the body's and the Tape's parity overrides, switches and probes, for tests, benches and parity fixtures only, never for a consumer ([B-147](../backlog/B-147-the-code-put-in-order.md)) |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/BodyParityTest.kt` | the body against the Components page's resting and state cells and the spec page's transition and Tape frames, every body of a stage drawn |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/MutantTapeTest.kt` | the Tape's band cycle, scanlines, clean signal, pause, scene tick and density |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/TapeOverEveryLayerTest.kt` | the Tape's band and noise over an open menu and a tooltip's plate, in register with the window's, and running over an open dialog ([B-197](../backlog/B-197-the-tape-over-every-layer.md)) |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/TapeContrastTest.kt` | contrast under the Tape against the tokens' `contrast-after-tape` |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/VenomParityTest.kt` | the venom's goo against the engine's filter in Chrome |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/theme/MutantTheme.kt` | the public theme: palette, cassette, reduce motion, clean signal, text styles; the locals every body reads ([B-09](../backlog/B-09-theme.md)); `MutantScreenClock`, a screen's own clock, which a dialog, sheet or drawer inside holds alone ([B-90](../backlog/B-90-a-dialog-stops-the-whole-demo.md)) |
| `mutant-core/src/*Main/kotlin/io/github/youndie/mutant/theme/PlatformReduceMotion.*.kt` | the platform's reduce-motion setting per target |
| `mutant-core/api/` | the committed public API dump |
| `mutant-core/src/desktopTest/snapshots/design/` | the Chrome references and their `manifest.json`, rendered by `scripts/design-references.mjs` (`make references`) |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/gen/BodyFloorTest.kt` | the floor of the body: Chrome's outline against Compose's |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/type/MutantFonts.kt` | the two bundled families, loaded through compose resources |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/type/MutantTextStyles.kt` | the public type roles, `MutantTheme.textStyles`: display, OSD and text in the bundled faces, each line laid out as Chrome's ([B-55](../backlog/B-55-public-text-styles.md)) |
| `mutant-core/src/commonMain/composeResources/font/` | Handjet 400/600 and Rubik 400/500, static instances |
| `mutant-core/src/commonMain/composeResources/files/licences/` | the OFL text of each family |
| `scripts/fonts.py`, `scripts/fonts.lock` | fetch at a pinned google/fonts commit, check by SHA-256, cut the instances (`make fonts`) |
| `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/GeneratorBoundaryTest.kt` | holds the generator package free of Compose imports |
| `mutant-core/karma.config.d/mocha-timeout.js` | the browser tests' limits |
| `sample/` | the sample kit: `./gradlew :sample:run`, `:sample:wasmJsBrowserDistribution`; in the browser `?scene=<name>` opens one of B-72's scenes for B-73's recorder (`BenchScene.kt`), and `?scene=Morph` the stage where two bodies are dragged into each other (`morph/MorphScene.kt`, [B-239](../backlog/B-239-the-morph-in-the-sample.md)) |
| `scripts/frame-bench-browser.mjs`, `scripts/frame-profile-browser.mjs` | the sample's frame per scene in headless Chrome, and a scene's sampled profile ([B-73](../backlog/B-73-frame-cost-in-the-browser.md)); by hand, not in `make check`. `DIST=<dir>` measures another build. After a change to a `@JsFun` alone, rebuild with `:sample:compileProductionExecutableKotlinWasmJsOptimize --rerun`: the task stays up to date, and the bundle keeps the old JS |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantTape.kt` (`grainTile`) | at a whole density the Tape's grain is one fill repeating its tile, rasterised once, to the byte the strokes' own ([B-77](../backlog/B-77-the-tape-on-the-render-thread.md)); `:mutant-core:tapeRenderBench` measures each part of the Tape on the render thread |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/StripPicture.kt` | the keyframe loss's picture kept as strips, so a block is drawn from the strips it lies in, not from the whole picture ([B-88](../backlog/B-88-keyframe-loss-copies-the-whole-picture.md)); `:mutant-core:keyframeLossBench` measures a step on the JVM, and `?scene=DemoLibraryNoLoss` opens its control in the browser |
| `mutant-core/src/*Main/kotlin/io/github/youndie/mutant/surface/AheadDispatcher.*.kt` | where a body's builds off the frame run: `Dispatchers.Default`, and in the browser a task of its own each at `background` priority ([B-87](../backlog/B-87-ticks-on-the-one-thread.md)) |
| `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyView.kt` (`windowIn`, `BodyView.place`), `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/RasterisedBody.kt` (`rasterisedBody`) | a body's image drawn ahead covers the window and half a window around it, cut on the whole image's grid; scrolled past it, the body draws its vectors until the next tick ([B-86](../backlog/B-86-tall-body-rasterised-whole.md)); `:mutant-core:tallBodyBench` measures a tall body per tick |

## 3. How it is built

- sborka 0.5.0.135 conventions (`io.github.youndie.sborka.kmp`, `.lint`): explicit API, warnings as
  errors, the `wip` catalogue's Kotlin, Compose Multiplatform and AGP; JVM floor 25.
- Targets: `desktop` (JVM), `android` (`minSdk 24`, `compileSdk 37`, resources enabled), `iosArm64`,
  `iosSimulatorArm64`, `wasmJs` (browser, with an executable binary).
- `./gradlew check` is the code gate: tests on every target, ktlint, the ABI dump. A change to the
  public API is recorded with `./gradlew updateKotlinAbi` in the same commit.
- Built on the Mac (research D12); CI's `gradle` job runs the same `check` on `macos-latest`, only by hand since
  2026-12-23, while macOS runners are short; `publish` runs it on every push to `main`.
- `local.properties` with `sdk.dir` is needed in every checkout (git-ignored); without it Gradle
  stops at `compileAndroidMain` with "SDK location not found".

## 5. Quirks

- The shared iOS metadata compilation runs without warnings-as-errors: CMP 1.12 puts two lifecycle
  klibs with one `unique_name` on it. The per-target iOS compilations keep `-Werror`.
- A test that reads files (the generator sources, later the vendored design) declares them as test
  inputs in `mutant-core/build.gradle.kts`, or Gradle reports the previous run's verdict.
- The fonts are static instances on purpose: Rubik's variable default is 300, and a `wght`
  setting needs Android API 26. `./gradlew :mutant-core:bundleAndroidMainAar` carries all four
  files and both licences in its compose-resources assets.
- A generated golden file keeps each case in its own function: one static initialiser holding them all
  exceeded the JVM's 64 KB method limit (`MethodTooLargeException`).
- Classes nested in an `internal` sealed type must be `internal` themselves (so a sealed class, not an
  interface): declared public, the Compose compiler gives them public stability properties and the
  ABI dump changes.
- The generator's goldens are 1.9 MB of generated Kotlin with `@file:Suppress("ktlint")`; `make check`
  runs `scripts/gen-goldens.mjs --check` on them. Regenerate with `node scripts/gen-goldens.mjs`, never by hand.
- The references are rendered on this Mac in Chrome; the gate (`make check`, which CI runs on Linux)
  checks only their manifest — the sha256 of the pages, the generator, the engine, `support.js` and the
  fonts they came from. Chrome's own version is recorded, not checked.
- The kit clock asks for frames only while something reads it and it is neither paused nor frozen;
  readers observe its ticks, not its time, so a body recomposes 8 times a second, not 60. Outside any
  provider a body reads a frozen clock at 5000 ms, as the references are drawn.
- A UI test with a kit body on screen sets `mainClock.autoAdvance = false`: the theme's clock asks for frames for
  ever, and under auto-advance the test never goes idle (a minute, then a timeout). Consumers' tests too.
- Text the kit draws takes `cssLine(face, lineHeight)`: Compose ignores a line height equal to the size
  and centres unrounded metrics, so without it a Handjet label sits 2 px under Chrome's.
- `MutantSurface` passes its size down to its content (`propagateMinConstraints`): a part placed inside a
  body (an illustration's) takes `wrapContentSize(unbounded = true)` before its offset and size, or it
  fills the body — and so does its clean zone.
- A composable lambda that captures nothing becomes a public `ComposableSingletons` class in the ABI
  dump; the kit keeps such literals out of its files.
- The Tape's grain steps on the clock's scene tick, a fixed 125 ms (`MutantClock.sceneTick`), as the engine's
  `stageStep` does, not on the resting tick, whose rate the genome may change. Its tracking band and head noise move
  on every frame (`tapeMoment`, [B-136](../backlog/B-136-the-tape-band-on-every-frame.md)), so the Tape draws on every
  frame while the clock runs, over its content in a layer of its own. Under the theme's `steppedMotion` all of it steps
  with the grain, drawn at the tick's start, where the engine draws it at the first frame past it, within a frame of
  that.
- The Tape reads the clock's Tape time (`MutantClock.tapeMs`), which moves through a hold, so it runs while a dialog, a
  sheet or a drawer holds the screen; the bodies' time stands ([B-197](../backlog/B-197-the-tape-over-every-layer.md)).
  The kit's two popups, the menu and the tooltip, draw every Tape of the window they stand over over themselves
  (`mutantTapeOver`), in register: each `mutantTape()` registers its look and its place on the screen with the theme's
  `LocalMutantTapes`. A consumer's own `Popup` is not covered.
- `MutantSurface` builds its instance and the field's static layers in its draw cache on the main
  thread, so a body's first frame costs about ten times a warm one; ten bodies appearing together cost
  tens of ms ([B-50](../backlog/B-50-first-frame-off-the-frame.md)).
- The browser tests run under Mocha and Karma limits raised to 30 s and 60 s
  (`mutant-core/karma.config.d/mocha-timeout.js`): Mocha's 2 s turned plakat-ui's `main` red on a
  hosted runner.
