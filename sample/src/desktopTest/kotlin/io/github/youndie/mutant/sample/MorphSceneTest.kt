package io.github.youndie.mutant.sample

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import io.github.youndie.mutant.sample.morph.MorphPair
import io.github.youndie.mutant.sample.morph.MorphScene
import io.github.youndie.mutant.sample.morph.MorphWords
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-239: `?scene=Morph`'s stage on a phone's width: two bodies go with the finger and the mouse, join and tear as the
 * sliders say, and the switches mirror and still it. Each pair in each palette is written to `build/morph/` to be looked at.
 */
@OptIn(ExperimentalTestApi::class)
class MorphSceneTest {
    private val words = MorphWords(russian = false)

    /** A phone's window by default, so the page has something to scroll. */
    private fun scene(
        tall: Int = 844,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(390, tall) {
        mainClock.autoAdvance = false
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f)) { MorphScene(words) } }
        mainClock.advanceTimeBy(600)
        block()
    }

    private fun ComposeUiTest.box(tag: String): Rect =
        onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Drags the second body until it stands [gap] dp to the right of the first and level with it. */
    private fun ComposeUiTest.bring(
        gap: Int,
        mouse: Boolean = false,
    ) {
        val a = box("morph-first")
        val b = box("morph-second")
        val by = Offset(a.right + gap - b.left, a.center.y - b.center.y)
        val body = onNodeWithTag("morph-second", useUnmergedTree = true)
        val steps = 8
        if (mouse) {
            body.performMouseInput {
                moveTo(center)
                press()
                repeat(steps) { moveBy(by / steps.toFloat()) }
                release()
            }
        } else {
            body.performTouchInput {
                down(center)
                repeat(steps) { moveBy(by / steps.toFloat()) }
                up()
            }
        }
        mainClock.advanceTimeBy(600)
        val now = box("morph-second")
        assertEquals(gap.toFloat(), now.left - a.right, 1f, "the body went as far as the hand")
        assertEquals(a.center.y, now.center.y, 1f, "and level with the other")
    }

    private fun ComposeUiTest.ground(): PixelMap = onNodeWithTag("morph-ground").captureToImage().toPixelMap()

    /** Whether something of the two is in every column between them. */
    private fun ComposeUiTest.joined(): Boolean {
        val stage = box("morph-ground")
        val a = box("morph-first").translate(-stage.topLeft)
        val b = box("morph-second").translate(-stage.topLeft)
        val px = ground()
        val bare = px[1, 1]
        return (a.right.toInt()..b.left.toInt()).all { x ->
            (a.top.toInt()..a.bottom.toInt()).any { px[x, it] != bare }
        }
    }

    /** Whether there is slime half-way between the two: the outlines and the focus' amber corners fill 14 dp. */
    private fun ComposeUiTest.strand(): Boolean {
        val stage = box("morph-ground")
        val a = box("morph-first").translate(-stage.topLeft)
        val x = ((a.right + box("morph-second").left - stage.left) / 2).toInt()
        val px = ground()
        return (a.top.toInt()..a.bottom.toInt()).any { px[x, it].green > .9f }
    }

    private fun ComposeUiTest.slide(
        tag: String,
        to: Int,
    ) {
        onNode(
            (hasAnyAncestor(hasTestTag(tag)) or hasTestTag(tag)) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress),
        ).performSemanticsAction(SemanticsActions.SetProgress) { check(it(to.toFloat())) }
        mainClock.advanceTimeBy(600)
    }

    private fun ComposeUiTest.press(label: String) {
        onNode(hasText(label) and hasAnyAncestor(hasTestTag("morph-switches"))).performClick()
        mainClock.advanceTimeBy(600)
    }

    @Test
    fun `a finger and a mouse draw two bodies into one and apart again`() {
        for (mouse in listOf(false, true)) {
            scene {
                val top = box("morph-stage").top
                bring(40, mouse)
                assertTrue(!joined(), "40 dp apart")
                bring(10, mouse)
                assertTrue(joined(), "10 dp apart")
                bring(24, mouse)
                assertTrue(joined(), "held at 24")
                bring(28, mouse)
                assertTrue(!joined(), "torn at 28")
                assertEquals(top, box("morph-stage").top, "the page did not scroll with it")
            }
        }
    }

    @Test
    fun `the body moves with the hand from its first move and lives on wherever it is left`() =
        scene {
            val from = box("morph-second")
            onNodeWithTag("morph-second", useUnmergedTree = true).performTouchInput {
                down(center)
                moveBy(Offset(-3f, 0f))
            }
            mainClock.advanceTimeByFrame()
            assertEquals(-3f, box("morph-second").left - from.left, "under the slop")
            onNodeWithTag("morph-second", useUnmergedTree = true).performTouchInput {
                repeat(10) { moveBy(Offset(-100f, -60f)) }
                up()
            }
            mainClock.advanceTimeBy(600)
            val stage = box("morph-ground")
            assertEquals(stage.topLeft, box("morph-second").topLeft, "held in the stage")
            // A body taken for one off the screen would stand still for good (B-87, B-255).
            val was = ground()
            mainClock.advanceTimeBy(1_000)
            val now = ground()
            val at = box("morph-second").translate(-stage.topLeft)
            val moved =
                (at.left.toInt() until at.right.toInt()).sumOf { x ->
                    (at.top.toInt() until at.bottom.toInt() + 16).count { was[x, it] != now[x, it] }
                }
            assertTrue(moved > 0, "it boils where it was left")
            // Taken again from where it stands, not from where the hand had got to past the edge.
            bring(40)
        }

    @Test
    fun `the slider sets the spacing of the pair on the stage`() =
        scene {
            bring(26)
            assertTrue(!joined(), "at 16 it is apart at 26")
            slide("morph-spacing", 30)
            bring(26)
            assertTrue(joined(), "at 30 it catches at 26")
        }

    @Test
    fun `the row's gap is its slider's and its widest stays on the phone`() =
        scene(1_400) {
            fun of(name: String) =
                onNode(hasContentDescription(name) and hasAnyAncestor(hasTestTag("morph-row")))
                    .fetchSemanticsNode()
                    .boundsInRoot

            fun between() =
                onNode(hasText(words.record) and hasAnyAncestor(hasTestTag("morph-row")))
                    .fetchSemanticsNode()
                    .boundsInRoot
                    .let {
                        listOf(it.left - of(words.play).right, of(words.newRecording).left - it.right)
                    }
            assertEquals(listOf(4f, 4f), between())
            // Past the range's end: as far as it goes.
            slide("morph-gap", 99)
            assertEquals(listOf(40f, 40f), between())
            assertEquals(56f, of(words.newRecording).width, "the last one is not squeezed")
            assertTrue(of(words.newRecording).right <= 374f, "inside the page's edge")
        }

    @Test
    fun `right to left the two stand mirrored`() =
        scene {
            val a = box("morph-first")
            val b = box("morph-second")
            press(words.rightToLeft)
            assertEquals(390 - a.right, box("morph-first").left, 1f)
            assertEquals(390 - b.right, box("morph-second").left, 1f)
            assertEquals(a.top, box("morph-first").top)
        }

    @Test
    fun `under reduce motion a pair is one in the next frame and else on its way`() {
        for (still in listOf(false, true)) {
            scene {
                if (still) press(words.reduceMotion)
                bring(20)
                assertTrue(!joined())
                onNodeWithTag("morph-second", useUnmergedTree = true).performTouchInput {
                    down(center)
                    moveBy(Offset(-6f, 0f))
                }
                mainClock.advanceTimeByFrame()
                assertEquals(still, strand(), "14 dp apart, a frame on, reduce motion $still")
            }
        }
    }

    /** B-273: by the button and by the chip; closed by Escape and by the keyboard's search. */
    @Test
    fun `the search's field has the focus once it is open and its button once it is closed`() =
        scene(1_400) {
            val icon = onNode(hasContentDescription(words.findRecording))
            val field = onNode(hasSetTextAction())
            for (close in listOf<ComposeUiTest.() -> Unit>(
                { onNode(isFocused()).performKeyInput { pressKey(Key.Escape) } },
                { field.performImeAction() },
            )) {
                icon.assertIsNotFocused().performClick()
                mainClock.advanceTimeBy(600)
                field.assertIsFocused().performTextInput("a")
                assertEquals(328f, box("morph-search").width)
                close()
                mainClock.advanceTimeBy(600)
                icon.assertIsFocused()
                field.assertDoesNotExist()
                // Off it again, for the next round.
                onNode(hasText(words.same)).requestFocus()
                mainClock.advanceTimeByFrame()
            }
            onNode(hasText(words.findRecording) and hasClickAction()).performClick()
            mainClock.advanceTimeBy(600)
            field.assertIsFocused()
        }

    @Test
    fun `every pair stands on the stage in both palettes`() =
        scene(1_400) {
            File("build/morph").mkdirs()
            for (palette in listOf(words.themeEfir, words.themeKopiya)) {
                press(palette)
                for (pair in MorphPair.entries) {
                    val label =
                        when (pair) {
                            MorphPair.Same -> words.same
                            MorphPair.Card -> words.card
                            MorphPair.Outlined -> words.outlined
                            MorphPair.Fab -> words.fab
                            MorphPair.Loading -> words.loading
                            MorphPair.Error -> words.error
                            MorphPair.Disabled -> words.disabled
                        }
                    onNode(hasText(label)).performClick()
                    mainClock.advanceTimeBy(600)
                    bring(9)
                    assertEquals(pair != MorphPair.Disabled, joined(), "$palette, $pair: 9 dp apart")
                    val shot = onNodeWithTag("morph-ground").captureToImage().toAwtImage()
                    ImageIO.write(shot, "png", File("build/morph/$palette-$pair.png"))
                }
                val all = onNodeWithTag("morph-stage").captureToImage().toAwtImage()
                ImageIO.write(all, "png", File("build/morph/$palette.png"))
                // Back to the pair it opens with, for the other palette.
                onNode(hasText(words.same)).performClick()
                mainClock.advanceTimeBy(600)
            }
        }

    @Test
    fun `the header's switch mirrors the pages`() {
        val settings = SampleSettings(group = SpecGroup.Containment)
        runDesktopComposeUiTest(1_280, 900) {
            mainClock.autoAdvance = false
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f)) { MutantUiSample(settings) } }
            mainClock.advanceTimeBy(600)
            val head = box("head-Card")
            onNode(hasText(SampleStrings(SampleLanguage.English).rightToLeft)).performClick()
            mainClock.advanceTimeBy(600)
            assertTrue(settings.rightToLeft)
            assertTrue(abs(1_280 - head.left - box("head-Card").right) <= 1, "the head is at the other side")
        }
    }
}
