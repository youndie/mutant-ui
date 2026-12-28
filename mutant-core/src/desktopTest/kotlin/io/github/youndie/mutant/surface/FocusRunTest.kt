package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.gen.MutantGenerator
import io.github.youndie.mutant.gen.Slot
import io.github.youndie.mutant.theme.LocalMutantSteppedMotion
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import io.github.youndie.mutant.tokens.MutantPalettes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** B-243: focus has its brackets in its own frame, and the body calms over 330 ms. */
class FocusRunTest {
    private var focused by mutableStateOf(false)
    private var wide by mutableIntStateOf(WIDE)
    private var calm by mutableStateOf(1.0)

    /** A lime card at 20, 40 with a white square for its words. */
    @Composable
    private fun Body() =
        MutantSurface(
            MutantBody.Card,
            "focus",
            Modifier.absolutePadding(20.dp, 40.dp).requiredSize(wide.dp, HIGH.dp),
            fill = MutantTheme.colors.primary,
            focused = focused,
            calm = calm,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(20.dp).mutantCleanZone().background(Color.White))
            }
        }

    private val clock = MutantClock(startMs = 5_000.0)

    private fun stage(
        look: MorphLook,
        on: Boolean = false,
        content: @Composable () -> Unit = { Body() },
    ): MorphStage {
        focused = on
        wide = WIDE
        return MorphStage(clock, look, content)
    }

    private val looks = listOf(MorphLook(), MorphLook(browser = true))

    /** The brackets' pixels, 7 dp out of the slot. */
    private fun Shown.brackets() = px.count { it and 0xffffff == FOCUS }

    /** The pixels that differ in the drips under the slot, and in the body above them. */
    private fun Shown.drips(other: Shown) = differs(other, 30 until 20 + wide - 10, 40 + HIGH + 10 until 90 + HIGH, 40)

    private fun Shown.inside(
        other: Shown,
        over: Int,
    ) = differs(other, 30 until 20 + wide - 10, 56 until 40 + HIGH - 8, over)

    private fun Shown.words() =
        (50 + HIGH / 2 - 20 until 50 + HIGH / 2).sumOf { y ->
            (10 + wide / 2 until 30 + wide / 2).count { x -> this[x, y] and 0xffffff == 0xffffff }
        }

    @Test
    fun `the brackets are whole in its first frame and gone in the first without it`() {
        for (look in looks) {
            stage(look).use { s ->
                assertEquals(0, s.frames(12).brackets())
                focused = true
                val first = s.frame().brackets()
                assertTrue(first > 100, "$first px, browser ${look.browser}")
                assertEquals(first, s.frames(40).brackets(), "browser ${look.browser}")
                focused = false
                assertEquals(0, s.frame().brackets(), "browser ${look.browser}")
            }
        }
    }

    /** In the first frame the drips hang as they did; ten frames on they are on their way; then they stand. */
    @Test
    fun `the drips draw up over the slide's time`() {
        for (look in looks) {
            stage(look).use { s ->
                val was = s.frames(12)
                focused = true
                val first = s.frame()
                assertTrue(first.drips(was) < FRAME, "${first.drips(was)} px at once, browser ${look.browser}")
                val mid = s.frames(8)
                val end = s.frames(40)
                assertTrue(end.drips(was) > 200, "${end.drips(was)} px in all, browser ${look.browser}")
                assertTrue(mid.drips(was) > 60, "${mid.drips(was)} px by the middle, browser ${look.browser}")
                assertTrue(mid.drips(end) > 60, "${mid.drips(end)} px left at the middle, browser ${look.browser}")
            }
        }
    }

    /** On a phone each took milliseconds of the frame a carousel's next card came in, for two cards at once (B-286). */
    @Test
    fun `a body going over to another wear builds no frame in the frame`() {
        for (rest in 12..19) {
            stage(MorphLook()).use { s ->
                s.frames(rest)
                val before = s.builtHere
                for (to in listOf(.5, 1.0)) {
                    calm = to
                    s.frames(30)
                    assertEquals(before, s.builtHere, "calm $to after $rest frames")
                }
            }
        }
    }

    /** The flow lines and the speckle have no way between: they are the old ones until a tick, whenever the focus comes. */
    @Test
    fun `what has no way between changes on a tick`() {
        for (look in looks) {
            for (rest in 12..19) {
                stage(look).use { s ->
                    var before = s.frames(rest)
                    var tick = clock.restTimeMs()
                    focused = true
                    var most = 0
                    repeat(16) {
                        val now = s.frames(1)
                        // The speckle is faint; the browser's shader and its paths differ by more at an edge.
                        val changed = now.inside(before, if (look.browser) 40 else 4)
                        val on = clock.restTimeMs() != tick
                        if (!on) {
                            assertTrue(
                                changed < 10,
                                "$changed px at frame $it after $rest, browser ${look.browser}",
                            )
                        }
                        most = maxOf(most, changed)
                        before = now
                        tick = clock.restTimeMs()
                    }
                    assertTrue(most > 100, "$most px after $rest, browser ${look.browser}")
                }
            }
        }
    }

    @Test
    fun `at both ends it is the body that never moved to the bit`() {
        fun last(
            on: Boolean,
            change: Boolean,
        ): Shown {
            val clock = MutantClock(startMs = 5_000.0)
            focused = on != change
            wide = WIDE
            return MorphStage(clock, MorphLook(asImage = false)) { Body() }.use { s ->
                s.frames(12)
                focused = on
                s.frames(50)
            }
        }
        for (on in listOf(true, false)) {
            assertEquals(0, last(on, change = true).differs(last(on, change = false)), "focused $on")
        }
    }

    @Test
    fun `the words are whole in every frame`() {
        for (look in looks) {
            stage(look).use { s ->
                val whole = s.frames(12).words()
                assertEquals(400, whole)
                for (on in listOf(true, false)) {
                    focused = on
                    repeat(26) { assertEquals(whole, s.frames(1).words(), "focused $on at frame $it") }
                }
            }
        }
    }

    /** Tab held down: focus is gone again before the calm body is built, and it does not come for nobody. */
    @Test
    fun `gone again at once it leaves the body as it was`() {
        for (look in looks) {
            for (held in 1..3) {
                stage(look).use { s ->
                    val was = s.frames(12)
                    focused = true
                    var before = was
                    repeat(held) { before = s.frame() }
                    var tick = clock.restTimeMs()
                    focused = false
                    repeat(30) {
                        val now = s.frames(1)
                        // The browser draws a tick a frame or more late.
                        val still = !look.browser && clock.restTimeMs() == tick
                        val d = now.drips(before)
                        assertTrue(d < if (still) FRAME else TICK, "$d px at frame $it, held $held")
                        before = now
                        tick = clock.restTimeMs()
                    }
                }
            }
        }
    }

    @Test
    fun `under reduce motion and in steps it is one frame`() {
        val stepped = @Composable { CompositionLocalProvider(LocalMutantSteppedMotion provides true) { Body() } }
        val ways = listOf(MorphLook(reduceMotion = true) to @Composable { Body() }, MorphLook() to stepped)
        for ((i, way) in ways.withIndex()) {
            stage(way.first, content = way.second).use { s ->
                val was = s.frames(12)
                focused = true
                val first = s.frame()
                assertTrue(first.drips(was) > 200, "${first.drips(was)} px, way $i")
                assertTrue(first.brackets() > 100)
            }
        }
    }

    @Test
    fun `in a group with nobody near it goes the same way`() {
        stage(MorphLook(), content = { MutantMorphGroup { Body() } }).use { s ->
            val was = s.frames(12)
            focused = true
            assertTrue(s.frame().drips(was) < FRAME)
            assertTrue(s.frames(40).drips(was) > 200)
        }
    }

    @Test
    fun `with another size at once it goes to both`() {
        for (look in looks) {
            stage(look).use { s ->
                val was = s.frames(12)
                focused = true
                wide = WIDE + 60
                val first = s.frame()
                assertTrue(first.brackets() > 100)
                assertTrue(first.drips(was) < FRAME, "${first.drips(was)} px at once, browser ${look.browser}")
                val end = s.frames(60)
                stage(look, on = true).use { t ->
                    wide = WIDE + 60
                    assertEquals(end.brackets(), t.frames(60).brackets())
                }
            }
        }
    }

    @Test
    fun `the drips of another size are other drips`() {
        fun card(
            w: Double,
            h: Double,
            calm: Double,
        ): Instance {
            val no = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
            return MutantGenerator("5").instance(
                Slot(0.0, 0.0, w, h, 10.0, 24.0, .55, 1.0, false, calm, false, true, true, no, no),
                "card",
            )
        }
        val was = card(200.0, 90.0, 1.0)
        val drips = MorphDrips(was, was.drips)
        assertNotNull(drips.towards(card(200.0, 90.0, .3), .5))
        for ((w, h) in listOf(200.5 to 90.0, 200.0 to 91.0)) {
            val other = card(w, h, 1.0)
            assertEquals(was.drips.size, other.drips.size)
            assertNull(drips.towards(other, .5), "$w by $h")
        }
    }

    private companion object {
        const val WIDE = 200
        const val HIGH = 90
        val FOCUS =
            MutantPalettes.Efir.focus.value
                .let { (it shr 32).toInt() and 0xffffff }

        /** What of the 247 px under the slot a frame of the way changes at most, and, over that, a tick of the boil. */
        const val FRAME = 60
        const val TICK = 220
    }
}
