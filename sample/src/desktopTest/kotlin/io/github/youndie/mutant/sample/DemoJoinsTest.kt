package io.github.youndie.mutant.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** B-283: what joins in the demo does what it says there, in the app and not on a stage of its own. */
@OptIn(ExperimentalTestApi::class)
class DemoJoinsTest {
    private val s = SampleStrings(SampleLanguage.English)

    private fun app(
        reduceMotion: Boolean = false,
        direction: LayoutDirection = LayoutDirection.Ltr,
        block: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalLayoutDirection provides direction) {
                MutantTheme(reduceMotion = reduceMotion) {
                    Box { DemoScreenFrame(DemoScreen.Library, s, keyframeLoss = false) }
                }
            }
        }
        settle()
        block()
    }

    private fun ComposeUiTest.settle() = mainClock.advanceTimeBy(1_000)

    private fun ComposeUiTest.shown(text: String) =
        onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun ComposeUiTest.press(name: String) {
        onNodeWithContentDescription(name).performClick()
        settle()
    }

    @Test
    fun `the library's button lets its actions out, and one puts a tape in the queue and can be undone`() {
        val ways =
            listOf(false to LayoutDirection.Ltr, true to LayoutDirection.Ltr, false to LayoutDirection.Rtl)
        for ((reduceMotion, direction) in ways) {
            app(reduceMotion, direction) {
                assertEquals(0, onAllNodesWithContentDescription(s.putInQueue).fetchSemanticsNodes().size)
                press(s.add)
                for (action in listOf(s.newRecording, s.putInQueue, s.copyToBlank)) {
                    onNodeWithContentDescription(action).assertIsDisplayed()
                }
                press(s.putInQueue)
                assertEquals(1, shown(s.queued), "it is said")
                assertEquals(1, shown("4"), "and counted on the bar")
                onNodeWithText(s.undo, useUnmergedTree = true).performClick()
                settle()
                assertEquals(0, shown(s.queued))
                assertEquals(1, shown("3"), "undone")
            }
        }
    }

    @Test
    fun `a message goes by itself after four seconds`() =
        app {
            press(s.add)
            press(s.copyToBlank)
            assertEquals(1, shown(s.copyStarted))
            assertEquals(0, shown(s.undo), "there is nothing to undo")
            mainClock.advanceTimeBy(4_000)
            settle()
            assertEquals(0, shown(s.copyStarted))
        }

    @Test
    fun `the library's search opens out of its icon with the focus in it, filters, and goes back`() {
        for (byKey in listOf(false, true)) {
            app(direction = if (byKey) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                press(s.findRecording)
                val field = onNode(hasSetTextAction())
                field.assertIsFocused()
                field.performTextInput("tuesday")
                settle()
                assertEquals(0, shown(s.untitled), "what does not match is not shown")
                assertEquals(1, shown(s.nightTuesday))
                if (byKey) {
                    field.performKeyInput { pressKey(Key.Escape) }
                    settle()
                } else {
                    press(s.close)
                }
                onNodeWithContentDescription(s.findRecording).assertIsDisplayed().assertIsFocused()
                assertEquals(1, shown(s.untitled), "closed, it filters nothing")
            }
        }
    }

    @Test
    fun `the words of the filter's chips and of the tape's controls stand whole, in both languages`() {
        for (language in SampleLanguage.entries) {
            val w = SampleStrings(language)
            for ((screen, words) in mapOf(
                DemoScreen.Library to listOf(w.all, w.recordings, w.noise, w.favourites),
                DemoScreen.Recording to listOf(w.listen, w.toQueue),
            )) {
                runComposeUiTest {
                    mainClock.autoAdvance = false
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(1f)) {
                            MutantTheme(reduceMotion = false) { DemoScreenFrame(screen, w, keyframeLoss = false) }
                        }
                    }
                    settle()
                    for (word in words) {
                        val lines = ArrayList<TextLayoutResult>()
                        val node =
                            onAllNodes(hasText(word) and hasAnyAncestor(hasClickAction()), useUnmergedTree = true)
                        node.onFirst().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
                            assertTrue(read(lines))
                        }
                        assertFalse(lines.single().isLineEllipsized(0), "«$word» is cut")
                    }
                }
            }
        }
    }

    @Test
    fun `the queue's button puts the next tape in`() =
        app {
            onNodeWithText(s.queue).performClick()
            settle()
            assertEquals(0, shown(s.untitled))
            press(s.putInQueue)
            assertEquals(1, shown(s.untitled))
            assertEquals(1, shown(s.queued))
        }

    @Test
    fun `the erase dialog comes out of its button and gives the focus back to it`() =
        app {
            onNodeWithText(s.find).performClick()
            settle()
            onNode(hasText(s.testCard) and isToggleable()).performClick()
            settle()
            val erase = onNode(hasText(s.eraseSelected(1)) and hasClickAction())
            erase.performSemanticsAction(SemanticsActions.OnClick)
            settle()
            assertEquals(1, shown(s.eraseQuestion))
            onNodeWithText(s.cancel, useUnmergedTree = true).performClick()
            settle()
            assertEquals(0, shown(s.eraseQuestion))
            erase.assertIsFocused()
        }
}
