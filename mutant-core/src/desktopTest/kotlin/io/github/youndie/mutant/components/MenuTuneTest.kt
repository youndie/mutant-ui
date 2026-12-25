package io.github.youndie.mutant.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.surface.onUiThread
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** B-247: a menu tunes in and steps out, and neither holds up a press or a key. Density 1: a dp is a pixel. */
@OptIn(ExperimentalTestApi::class)
class MenuTuneTest {
    private val items = listOf("SP", "LP", "EP")
    private var open by mutableStateOf(false)
    private val picked = mutableListOf<Int>()
    private var dismissed = 0
    private var beside = 0

    private fun ComposeUiTest.stage(reduceMotion: Boolean = false) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                MutantTheme(reduceMotion = reduceMotion) {
                    Box(Modifier.size(400.dp, 300.dp)) {
                        MutantButton("Скорость", { open = !open }, Modifier.testTag("anchor"))
                        MutantButton("Рядом", { beside++ }, Modifier.offset(260.dp, 120.dp).testTag("beside"))
                        MutantMenu(open, {
                            dismissed++
                            open = false
                        }, items, 1, { picked += it })
                    }
                }
            }
        }
        mainClock.advanceTimeByFrame()
    }

    private fun ComposeUiTest.rows(): Int = onAllNodes(isRoot()).fetchSemanticsNodes().size - 1

    /** Opens the menu and stands [frames] after the first one it shows. */
    private fun ComposeUiTest.opened(frames: Int = 0) {
        open = true
        repeat(1 + frames) { mainClock.advanceTimeByFrame() }
        assertEquals(1, rows(), "the menu's popup")
    }

    @Test
    fun `a press in the menu's first frame chooses its row`() =
        runComposeUiTest {
            stage()
            opened()
            onNodeWithText("EP").performClick()
            assertEquals(listOf(2), picked)
        }

    @Test
    fun `Escape and a press outside close it at any step, once, and the keys are back in the next frame`() {
        // The first frames, each of the two mosaics, and the menu itself.
        for (frames in listOf(2, 9, 17, 30)) {
            for (escape in listOf(true, false)) {
                open = false
                dismissed = 0
                runComposeUiTest {
                    stage()
                    onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.Tab) }
                    mainClock.advanceTimeByFrame()
                    onNodeWithTag("anchor").assertIsFocused()
                    opened(frames)
                    if (escape) {
                        onAllNodes(isRoot())[1].performKeyInput { pressKey(Key.Escape) }
                    } else {
                        onAllNodes(isRoot())[0].performTouchInput { click(Offset(390f, 290f)) }
                    }
                    assertEquals(false, open, "$frames frames in, escape $escape")
                    mainClock.advanceTimeByFrame()
                    onNodeWithTag("anchor").assertIsFocused()
                    // Pressed again as it leaves, it asks for nothing more.
                    onAllNodes(isRoot())[0].performTouchInput { click(Offset(390f, 290f)) }
                    onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.Escape) }
                    assertEquals(1, dismissed, "$frames frames in, escape $escape")
                }
            }
        }
    }

    @Test
    fun `leaving, it chooses nothing, is not read, and a press beside it goes through`() =
        runComposeUiTest {
            stage()
            opened(30)
            open = false
            mainClock.advanceTimeByFrame()
            assertEquals(1, rows(), "it is still leaving")
            onNodeWithText("EP").assertDoesNotExist()
            onAllNodes(isRoot())[0].performTouchInput { click(Offset(100f, 140f)) }
            onNodeWithTag("beside").performClick()
            assertEquals(emptyList(), picked)
            assertEquals(1, beside)
        }

    @Test
    fun `it is gone 160 ms after it closes, and at once under reduce motion`() {
        runComposeUiTest {
            stage()
            opened(30)
            open = false
            mainClock.advanceTimeByFrame()
            mainClock.advanceTimeBy(144)
            assertEquals(1, rows(), "144 ms on")
            mainClock.advanceTimeBy(32)
            assertEquals(0, rows(), "176 ms on")
        }
        open = false
        runComposeUiTest {
            stage(reduceMotion = true)
            opened()
            open = false
            mainClock.advanceTimeByFrame()
            assertEquals(0, rows(), "under reduce motion")
        }
    }

    @Test
    fun `opened again as it leaves, its chosen row takes the keys again`() =
        runComposeUiTest {
            stage()
            opened(30)
            onNodeWithText("LP").assertIsFocused()
            open = false
            repeat(3) { mainClock.advanceTimeByFrame() }
            open = true
            repeat(3) { mainClock.advanceTimeByFrame() }
            onNodeWithText("LP").assertIsFocused()
            onAllNodes(isRoot())[1].performKeyInput { pressKey(Key.Escape) }
            assertEquals(1, dismissed)
        }

    /** A menu open from its first frame, its pictures and its rows in a test's hands. */
    private inner class Film : AutoCloseable {
        var on by mutableStateOf(true)
        var rows by mutableStateOf(items)
        private var frame = 0
        private val scene =
            onUiThread {
                ImageComposeScene(260, 230, Density(1f)) {
                    MutantTheme {
                        Box(Modifier.size(260.dp, 230.dp).background(MutantTheme.colors.background)) {
                            MutantMenu(on, {}, rows, if (rows.isEmpty()) -1 else 1, {}, key = "m")
                        }
                    }
                }
            }

        /** The picture [frames] on, at 60 Hz: how many colours it has and a digest of it. */
        fun after(frames: Int): Pair<Int, Int> =
            onUiThread {
                repeat(frames - 1) { scene.render(frame++ * FRAME) }
                val shot = scene.render(frame++ * FRAME).toComposeImageBitmap().toPixelMap()
                shot.buffer.toHashSet().size to shot.buffer.contentHashCode()
            }

        override fun close() = onUiThread { scene.close() }
    }

    @Test
    fun `it comes by the 16 dp mosaic and the 8 dp one, and goes by the 8 dp one`() =
        Film().use { film ->
            val coarse = film.after(3)
            assertEquals(coarse, film.after(3), "the first step stands")
            val fine = film.after(4)
            assertEquals(fine, film.after(3), "the second step stands")
            val menu = film.after(20)
            film.on = false
            assertEquals(fine, film.after(3), "it leaves by the second step's picture")
            val none = film.after(8)
            assertEquals(1, none.first, "colours left of it, the ground's aside")
            assertEquals(4, setOf(coarse, fine, menu, none).size)
        }

    @Test
    fun `closed as its rows go, it leaves with the rows it had`() =
        Film().use { film ->
            val fine = film.after(10)
            film.after(20)
            film.on = false
            film.rows = emptyList()
            assertEquals(fine, film.after(3))
        }

    @Test
    fun `new rows given while it is open are shown`() =
        runComposeUiTest {
            var rows by mutableStateOf(items)
            mainClock.autoAdvance = false
            setContent { MutantTheme { MutantMenu(true, {}, rows, 1, {}) } }
            mainClock.advanceTimeByFrame()
            rows = listOf("NTSC")
            mainClock.advanceTimeByFrame()
            onNodeWithText("NTSC").assertExists()
            onNodeWithText("SP").assertDoesNotExist()
        }

    private companion object {
        const val FRAME = 16_666_667L
    }
}
