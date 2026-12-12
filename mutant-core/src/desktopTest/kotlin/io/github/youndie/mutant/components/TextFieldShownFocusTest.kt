package io.github.youndie.mutant.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A focus the caller only shows, by emitting a `FocusInteraction` into the field's interaction source (the sample's
 * focused specimen, a fixture), is a picture of focus: the field draws focused and nothing else happens. The state-based
 * field of Compose 1.13 takes its focus from the interactions it collects, so with the caller's source it took the
 * shown focus for its own and brought its cursor into view, scrolling the page to a field below the fold. The real
 * focus still brings it into view, as the value-based field did.
 */
@OptIn(ExperimentalTestApi::class)
class TextFieldShownFocusTest {
    /** The page's scroll a second after [focus], with the field 900 dp down a page 300 dp tall. */
    private fun scrollAfter(focus: ComposeUiTest.(MutableInteractionSource, FocusRequester) -> Unit): Int {
        var at = -1
        runComposeUiTest {
            mainClock.autoAdvance = false
            val scroll = ScrollState(0)
            val source = MutableInteractionSource()
            val requester = FocusRequester()
            setContent {
                MutantTheme {
                    Column(Modifier.size(400.dp, 300.dp).verticalScroll(scroll)) {
                        Spacer(Modifier.height(900.dp))
                        TextFieldBody(
                            "Ночной эфир",
                            {},
                            Modifier.width(300.dp),
                            prefix = null,
                            placeholder = null,
                            enabled = true,
                            isError = false,
                            keyboardOptions = KeyboardOptions.Default,
                            key = "shown-focus",
                            interactionSource = source,
                            focusRequester = requester,
                        )
                        Spacer(Modifier.height(900.dp))
                    }
                }
            }
            mainClock.advanceTimeBy(100)
            focus(source, requester)
            mainClock.advanceTimeBy(1_000)
            at = scroll.value
        }
        return at
    }

    @Test
    fun `a focus shown through the interaction source does not scroll the page to the field`() {
        val at = scrollAfter { source, _ -> assertTrue(source.tryEmit(FocusInteraction.Focus())) }
        assertEquals(0, at, "the page's scroll")
    }

    @Test
    fun `the field's own focus brings it into view`() {
        val at = scrollAfter { _, requester -> runOnIdle { requester.requestFocus() } }
        assertTrue(at > 0, "the page scrolled to the focused field: $at")
    }
}
