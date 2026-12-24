package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.components.MutantIconButton
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** B-233: a group changes the picture alone: its bodies are laid out, read, focused and pressed as without it. */
@OptIn(ExperimentalTestApi::class)
class MorphGroupLayoutTest {
    private class Seen(
        val nodes: List<Pair<String, Rect>>,
        val presses: List<String>,
    )

    private fun seen(grouped: Boolean): Seen {
        val presses = ArrayList<String>()
        var nodes = emptyList<Pair<String, Rect>>()
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MutantTheme {
                        ProvideMutantClock(MutantClock(5_000.0, frozen = true)) {
                            Box(Modifier.size(320.dp, 120.dp).testTag("stage")) {
                                val row = @Composable {
                                    Row(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
                                        MutantIconButton(MutantIcons.Close, "Закрыть", { presses += "close" })
                                        MutantButton("Да", { presses += "yes" })
                                        MutantButton("Нет", { presses += "no" })
                                    }
                                }
                                if (grouped) MutantMorphGroup(content = row) else row()
                            }
                        }
                    }
                }
            }
            val stage = onNodeWithTag("stage")
            val out = ArrayList<Pair<String, Rect>>()

            fun walk(n: SemanticsNode) {
                val said =
                    n.config.getOrNull(SemanticsProperties.Text).toString() +
                        n.config.getOrNull(SemanticsProperties.ContentDescription)
                out += said to n.boundsInRoot
                n.children.forEach(::walk)
            }
            walk(stage.fetchSemanticsNode())
            nodes = out
            // Every other point of the row's middle, the gaps where the necks are among them.
            for (x in 16 until 300 step 3) {
                presses += "$x"
                stage.performTouchInput { click(Offset(x.toFloat(), 44f)) }
            }
        }
        return Seen(nodes, presses)
    }

    @Test
    fun `a group moves no body, tells a reader nothing and takes no press`() {
        val alone = seen(false)
        val grouped = seen(true)
        assertEquals(alone.nodes, grouped.nodes)
        assertEquals(alone.presses, grouped.presses)
    }
}
