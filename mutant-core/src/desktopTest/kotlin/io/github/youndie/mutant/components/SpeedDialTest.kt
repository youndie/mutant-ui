package io.github.youndie.mutant.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.qa.press
import io.github.youndie.mutant.surface.MorphStage
import io.github.youndie.mutant.surface.Shown
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-271: a FAB whose actions bud out of it, stand apart over it, and go back into it. */
@OptIn(ExperimentalTestApi::class)
class SpeedDialTest {
    private var open by mutableStateOf(false)
    private val picked = ArrayList<Int>()

    private val actions =
        listOf(
            MutantSpeedDialAction("Править", MutantIcons.Edit),
            MutantSpeedDialAction("Отдать", MutantIcons.Share),
            MutantSpeedDialAction("Найти", MutantIcons.Search),
        )

    private fun dial(
        reduceMotion: Boolean = false,
        back: NavigationEventDispatcherOwner? = null,
        test: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            val body = @Composable {
                MutantTheme(reduceMotion = reduceMotion) {
                    Box(Modifier.size(300.dp, 400.dp)) {
                        MutantSpeedDial(
                            open,
                            { open = it },
                            MutantIcons.Add,
                            "Добавить",
                            actions,
                            { picked += it },
                            Modifier.absoluteOffset(100.dp, 300.dp).testTag("dial"),
                        )
                    }
                }
            }
            if (back ==
                null
            ) {
                body()
            } else {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides back) { body() }
            }
        }
        mainClock.advanceTimeBy(200)
        test()
    }

    private fun ComposeUiTest.home() = mainClock.advanceTimeBy(HOME_MS)

    private fun ComposeUiTest.shown() =
        actions.sumOf { onAllNodesWithContentDescription(it.label).fetchSemanticsNodes().size }

    @Test
    fun `it takes the FAB's room alone, and its actions stand 64 dp apart over it, the first the nearest`() =
        dial {
            assertEquals(0, shown(), "closed")
            onNodeWithContentDescription("Добавить").performClick()
            assertTrue(open)
            home()
            onNodeWithTag("dial").assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp)
            val fab = onNodeWithContentDescription("Добавить").getUnclippedBoundsInRoot()
            assertEquals(300.dp, fab.top)
            for ((i, a) in actions.withIndex()) {
                val at = onNodeWithContentDescription(a.label).getUnclippedBoundsInRoot()
                assertEquals(fab.top - 64.dp * (i + 1), at.top, a.label)
                assertEquals(48.dp, at.bottom - at.top, a.label)
                assertEquals((fab.left + fab.right) / 2, (at.left + at.right) / 2, a.label)
            }
        }

    @Test
    fun `a picked action is told once and closes the dial, and one on its way or gone is none to press`() =
        dial {
            onNodeWithContentDescription("Добавить").performClick()
            mainClock.advanceTimeBy(100)
            onNodeWithContentDescription("Отдать").performClick()
            assertEquals(emptyList(), picked, "on its way")
            home()
            onNodeWithContentDescription("Отдать").performClick()
            assertEquals(listOf(1), picked)
            assertTrue(!open)
            mainClock.advanceTimeByFrame()
            assertEquals(0, shown(), "a reader hears nothing of one that goes")
            home()
            assertEquals(0, shown())
        }

    @Test
    fun `the keys walk along it, pick, and Escape closes it with focus back on the FAB`() =
        dial {
            press(Key.Tab)
            press(Key.Enter)
            assertTrue(open)
            home()
            press(Key.DirectionUp)
            onNodeWithContentDescription("Править").assertIsFocused()
            press(Key.DirectionUp)
            onNodeWithContentDescription("Отдать").assertIsFocused()
            press(Key.DirectionDown)
            onNodeWithContentDescription("Править").assertIsFocused()
            press(Key.Enter)
            assertEquals(listOf(0), picked)
            home()
            onNodeWithContentDescription("Добавить").assertIsFocused()
            press(Key.Enter)
            home()
            press(Key.DirectionUp)
            press(Key.Escape)
            assertTrue(!open)
            home()
            onNodeWithContentDescription("Добавить").assertIsFocused()
            assertEquals(listOf(0), picked)
        }

    @Test
    fun `closed, it leaves Escape and the arrows to what is around it`() {
        val heard = ArrayList<Key>()
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                MutantTheme {
                    Box(
                        Modifier.onKeyEvent {
                            if (it.type == KeyEventType.KeyDown) heard += it.key
                            false
                        },
                    ) {
                        MutantSpeedDial(open, { open = it }, MutantIcons.Add, "Добавить", actions, {})
                    }
                }
            }
            press(Key.Tab)
            heard.clear()
            val keys = listOf(Key.Escape, Key.DirectionUp, Key.DirectionDown)
            keys.forEach { press(it) }
            assertEquals(keys, heard)
        }
    }

    @Test
    fun `the FAB shows a plus while it is closed and a cross while it is open`() {
        MorphStage(MutantClock(startMs = 5_000.0)) {
            MutantSpeedDial(
                open,
                { open = it },
                MutantIcons.Add,
                null,
                emptyList(),
                {},
                Modifier.absoluteOffset(130.dp, 150.dp),
                key = "dial",
            )
        }.use { s ->
            // 6 dp over the middle a plus has its line, and 5 dp up and across a cross has its own.
            fun inked(p: Shown) = listOf(p[158, 172], p[163, 173]).map { it shr 8 and 255 < 90 }
            assertEquals(listOf(true, false), inked(s.frames(4)))
            open = true
            assertEquals(listOf(false, true), inked(s.frames(4)))
        }
    }

    @Test
    fun `the system's back closes it, and is let through while it is closed`() {
        var through = 0
        val input = DirectNavigationEventInput()
        val dispatcher = NavigationEventDispatcher { through++ }.apply { addInput(input) }
        val owner =
            object : NavigationEventDispatcherOwner {
                override val navigationEventDispatcher = dispatcher
            }
        dial(back = owner) {
            runOnUiThread { input.backCompleted() }
            assertEquals(1, through, "closed")
            onNodeWithContentDescription("Добавить").performClick()
            home()
            runOnUiThread { input.backCompleted() }
            assertTrue(!open)
            assertEquals(1, through, "open")
        }
    }

    @Test
    fun `a reader opens and closes it`() =
        dial {
            val fab = onNodeWithContentDescription("Добавить")
            fab.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Collapse))
            fab.performSemanticsAction(SemanticsActions.Expand)
            assertTrue(open)
            home()
            fab.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Expand))
            fab.performSemanticsAction(SemanticsActions.Collapse)
            assertTrue(!open)
        }

    @Test
    fun `under reduce motion the actions are there and gone at once`() =
        dial(reduceMotion = true) {
            onNodeWithContentDescription("Добавить").performClick()
            repeat(2) { mainClock.advanceTimeByFrame() }
            onNodeWithContentDescription("Найти").performClick()
            assertEquals(listOf(2), picked)
            repeat(2) { mainClock.advanceTimeByFrame() }
            assertEquals(0, shown())
        }

    @Test
    fun `at home the actions stand apart, and on their way they are of one piece with each other`() {
        MorphStage(MutantClock(startMs = 5_000.0)) {
            MutantSpeedDial(
                open,
                { open = it },
                MutantIcons.Add,
                null,
                actions.take(2),
                {},
                Modifier.absoluteOffset(130.dp, 150.dp),
                key = "dial",
            )
        }.use { s ->
            val page = s.frames(3)[2, 2]
            open = true
            // The rows between the first action and the FAB, and between the two: the page shows all across at home alone.
            val gaps = listOf(150 - 16 until 150, 150 - 80 until 150 - 64)
            val parted = { p: Shown ->
                gaps.map { g -> g.any { y -> (100..216).all { p[it, y] == page } } }
            }
            var joined = 0
            repeat(HOME_MS.toInt() / 16) { if (parted(s.settled()).any { !it }) joined++ }
            assertTrue(joined > 6, "joined for $joined frames")
            assertEquals(listOf(true, true), parted(s.settled()), "at home")
        }
    }

    private companion object {
        /** The last one's 80 ms and 330 on its way, and a tear's 240. */
        const val HOME_MS = 800L
    }
}
