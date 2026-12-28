package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.gen.FieldCache
import io.github.youndie.mutant.gen.MutantGenerator
import io.github.youndie.mutant.gen.Priming
import io.github.youndie.mutant.gen.Slot
import io.github.youndie.mutant.tokens.MutantBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * B-284: most of a body's first build starts at its first measure, which a lazy list makes some frames before the row shows,
 * and the body is the same one as if all of it had been built as it showed.
 */
@OptIn(ExperimentalTestApi::class)
class MeasuredAheadTest {
    /** A signature of a body [w] wide, its words at [zone]. */
    private fun signature(
        w: Double,
        zone: List<Double>?,
    ) = listOf("tape", "row", w, 64.0, 1.0, MutantBody.Card, listOf(14.0), zone, false, null)

    private val scope = CoroutineScope(Dispatchers.Default)

    private fun priming(cache: FieldCache = FieldCache()): Priming {
        val none = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        val slot = Slot(0.0, 0.0, 328.0, 64.0, 14.0, 20.0, .55, 1.0, false, 1.0, false, true, true, none, none)
        return Priming(MutantGenerator("tape").instance(slot, "row", still = true), cache)
    }

    @Test
    fun `what is filled before the words are placed is taken by the body whose words are`() {
        val held = HeldInstance()
        val cache = FieldCache()
        held.prime(signature(328.0, null), scope) { priming(cache) }
        val taken = assertNotNull(held.takePrimed(signature(328.0, listOf(8.0, 8.0, 100.0, 40.0))))
        assertSame(cache, taken.whole())
        assertNull(held.takePrimed(signature(328.0, null)), "taken once")
    }

    @Test
    fun `what is filled for another size is not`() {
        val held = HeldInstance()
        held.prime(signature(328.0, null), scope) { priming() }
        assertNull(held.takePrimed(signature(300.0, null)))
    }

    @Test
    fun `a row measured again for the same size is filled once`() {
        val held = HeldInstance()
        val filled = AtomicInteger()
        repeat(3) { held.prime(signature(328.0, null), scope) { priming().also { filled.incrementAndGet() } } }
        assertNotNull(held.takePrimed(signature(328.0, null))).whole()
        assertEquals(1, filled.get())
    }

    @Test
    fun `a fill no background thread comes to is made by the one that needs it`() {
        val cache = FieldCache()
        assertSame(cache, SharedFill { priming(cache) }.whole())
        val build = SharedBuild(null) { Thread.currentThread() }
        assertSame(Thread.currentThread(), build.here())
        assertSame(Thread.currentThread(), build.here(), "made once")
    }

    @Test
    fun `a build that fails says so to the frame that needs it`() {
        val fill = SharedFill { error("no such body") }
        assertFailsWith<IllegalStateException> { SharedBuild(fill) { it }.here() }
    }

    /** The body's pictures over its first second, placed [after] frames past its first measure. */
    private fun pictures(after: Int): List<List<Int>> {
        val shots = ArrayList<List<Int>>()
        runComposeUiTest {
            mainClock.autoAdvance = false
            val clock = MutantClock()
            var measured by mutableStateOf(false)
            var placed by mutableStateOf(false)
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalMutantTickWaits provides true,
                    LocalMutantBodyAsImage provides false,
                ) {
                    ProvideMutantClock(clock) {
                        androidx.compose.foundation.layout.Box(Modifier.size(360.dp, 140.dp).testTag("stage")) {
                            MutantSurface(
                                MutantBody.Card,
                                "card/b284",
                                Modifier
                                    .layout { m, c ->
                                        // Composed from the start, so that its clock runs the same whenever it is measured.
                                        val p = if (measured) m.measure(c) else null
                                        layout(328, 80) { if (placed) p?.place(0, 0) }
                                    }.size(328.dp, 80.dp),
                            ) {
                                BasicText("Кассета 07", Modifier.padding(16.dp).mutantCleanZone())
                            }
                        }
                    }
                }
            }
            repeat(10 - after) { mainClock.advanceTimeByFrame() }
            measured = true
            repeat(after) { mainClock.advanceTimeByFrame() }
            placed = true
            repeat(60) {
                mainClock.advanceTimeByFrame()
                if (it % 6 == 0) {
                    val px = onNodeWithTag("stage").captureToImage().toPixelMap()
                    shots += List(px.width * px.height) { i -> px[i % px.width, i / px.width].value.hashCode() }
                }
            }
        }
        return shots
    }

    @Test
    fun `a body measured some frames before it is placed is the body placed at once`() {
        val atOnce = pictures(after = 0)
        assertTrue(atOnce.first().toSet().size > 20, "a body is drawn")
        val ahead = pictures(after = 6)
        val off = atOnce.indices.map { n -> atOnce[n].indices.count { atOnce[n][it] != ahead[n][it] } }
        assertEquals(atOnce.map { 0 }, off, "pixels that differ in each picture")
    }
}
