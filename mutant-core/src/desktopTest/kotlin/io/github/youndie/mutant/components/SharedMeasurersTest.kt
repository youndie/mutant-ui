package io.github.youndie.mutant.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.youndie.mutant.surface.onUiThread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** B-260: the labels' shared layouts go with the window they were laid out in. */
class SharedMeasurersTest {
    private fun key(density: Float = 1f) =
        MeasurerKey(resolver, LocaleList("en"), Density(density), LayoutDirection.Ltr)

    private lateinit var resolver: FontFamily.Resolver

    /** The measurers a scene some other test left open still uses. */
    private val others: Int

    init {
        window({
            resolver = LocalFontFamilyResolver.current
            MutantText(AnnotatedString("one"))
        })
        others = SharedMeasurers.size - 1
    }

    private val kept: Int get() = SharedMeasurers.size - others

    private fun window(
        content: @Composable () -> Unit,
        body: (ImageComposeScene) -> Unit = { it.render(0) },
    ) = onUiThread {
        val scene = ImageComposeScene(200, 100, Density(1f), content = content)
        try {
            body(scene)
        } finally {
            scene.close()
        }
    }

    @Test
    fun `a closed window leaves one measurer at most`() {
        repeat(6) {
            window({
                Column {
                    MutantText(AnnotatedString("one"))
                    MutantText(AnnotatedString("two"))
                }
            })
            assertEquals(1, kept, "after window $it")
        }
    }

    @Test
    fun `two windows open keep theirs, and each its own to the end`() {
        val label = @Composable { MutantText(AnnotatedString("one")) }
        window(label) { a ->
            a.render(0)
            repeat(4) { window(label) }
            // The open one's, and the last closed one's.
            assertEquals(2, kept)
        }
    }

    @Test
    fun `a zoomed window lets go of the sizes it went through`() {
        var zoom by mutableStateOf(1f)
        val wide = ArrayList<Int>()
        window({
            CompositionLocalProvider(LocalDensity provides Density(zoom)) {
                MutantText(AnnotatedString("one"), onTextLayout = { wide += it.size.width })
            }
        }) { w ->
            for (i in 0..8) {
                zoom = 1f + i / 8f
                w.render(i * 16_000_000L)
            }
            assertEquals(2, kept)
            assertTrue(wide.last() > 1.8 * wide.first(), "laid out at the size of now: $wide")
        }
    }

    @Test
    fun `a screen with no label between two finds the first one's again`() {
        var shown by mutableStateOf(true)
        val seen = ArrayList<Any>()
        window({
            if (shown) MutantText(AnnotatedString("one"), onTextLayout = { seen += it.multiParagraph })
        }) { w ->
            w.render(0)
            shown = false
            w.render(16_000_000)
            shown = true
            w.render(32_000_000)
        }
        // The layout itself, not one like it.
        assertEquals(2, seen.size)
        assertSame(seen[0], seen[1])
    }

    @Test
    fun `labels share one until the last has left`() {
        val first = SharedMeasurers.Use(key())
        val second = SharedMeasurers.Use(key())
        assertSame(first.measurer, second.measurer)
        first.onForgotten()
        // Another comes and goes: this one is still in use.
        SharedMeasurers.Use(key(2f)).onForgotten()
        SharedMeasurers.Use(key(3f)).onForgotten()
        assertSame(second.measurer, SharedMeasurers.Use(key()).also { it.onForgotten() }.measurer)
        second.onForgotten()
        SharedMeasurers.Use(key(2f)).onForgotten()
        assertNotSame(second.measurer, SharedMeasurers.Use(key()).also { it.onForgotten() }.measurer)
    }

    @Test
    fun `one taken up again stays while others go`() {
        val first = SharedMeasurers.Use(key())
        first.onForgotten()
        val again = SharedMeasurers.Use(key())
        assertSame(first.measurer, again.measurer)
        SharedMeasurers.Use(key(2f)).onForgotten()
        val beside = SharedMeasurers.Use(key())
        assertSame(again.measurer, beside.measurer)
        beside.onForgotten()
        again.onForgotten()
    }

    @Test
    fun `a label that never came leaves nothing`() {
        repeat(4) { SharedMeasurers.Use(key(1f + it)).onAbandoned() }
        assertEquals(1, kept)
    }
}
