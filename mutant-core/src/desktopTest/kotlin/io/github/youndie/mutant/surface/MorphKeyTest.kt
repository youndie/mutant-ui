package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.components.MutantChip
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-236: a body with a [MutantMorphKey] goes on from the one that had the key before it. */
class MorphKeyTest {
    private var on by mutableStateOf(false)

    @Composable
    private fun Small(
        state: BodyState = BodyState.Rest,
        source: MutableInteractionSource? = null,
    ) = MutantSurface(
        MutantBody.Btn,
        "small",
        Modifier.absoluteOffset(30.dp, 30.dp).size(90.dp, 48.dp),
        fill = MutantTheme.colors.primary,
        state = state,
        interactionSource = source,
    ) {}

    /** Its words are a white square at its middle. */
    @Composable
    private fun Large(
        fill: Color = MutantTheme.colors.primary,
        state: BodyState = BodyState.Rest,
    ) = MutantSurface(
        MutantBody.Btn,
        "large",
        Modifier.absoluteOffset(60.dp, 50.dp).size(200.dp, 120.dp),
        fill = fill,
        state = state,
    ) { Box(Modifier.absoluteOffset(90.dp, 50.dp).size(20.dp).background(Color.White)) }

    private fun stage(
        look: MorphLook = MorphLook(),
        clock: MutantClock = MutantClock(startMs = 5_000.0),
        content: @Composable () -> Unit,
    ) = MorphStage(clock, look) { MutantMorphGroup { Box(Modifier.fillMaxSize()) { content() } } }

    @Composable
    private fun Keyed(large: @Composable () -> Unit = { Large() }) {
        if (on) MutantMorphKey("k") { large() } else MutantMorphKey("k") { Small() }
    }

    /** The box of what is lime: the left, top, right and bottom of it. */
    private fun Shown.box(): List<Int> {
        val lime =
            px.indices.filter {
                val green = px[it] shr 8 and 255
                green > 200 && green > 3 * (px[it] and 255)
            }
        val xs = lime.map { it % MorphStage.WIDE }
        val ys = lime.map { it / MorphStage.WIDE }
        return if (lime.isEmpty()) emptyList() else listOf(xs.min(), ys.min(), xs.max(), ys.max())
    }

    private fun Shown.words() = this[160, 110] and 0xffffff == 0xffffff

    @Test
    fun `it goes from the one place to the other and is one piece all the way`() {
        for (browser in listOf(false, true)) {
            on = false
            stage(MorphLook(browser)) { Keyed() }.use { s ->
                var last = s.frames(20).box()
                on = true
                val first = s.frame().box()
                // In the browser the second is not built yet: the first stands as it was, and no stand-in shows.
                assertTrue(first.zip(last).all { (a, b) -> kotlin.math.abs(a - b) <= 6 }, "from $last to $first")
                var moving = 0
                repeat(30) {
                    if (browser) Thread.sleep(20)
                    val now = s.frame()
                    assertEquals(1, now.pieces(), "frame $it")
                    val box = now.box()
                    if (box[2] > last[2]) moving++
                    assertTrue(box[2] - last[2] <= 24, "frame $it goes from $last to $box")
                    last = box
                }
                assertTrue(moving >= 12, "it moved in $moving frames")
                assertTrue(last[2] in 255..268, "it ends at $last")
            }
        }
    }

    /** Beside one that takes the place of the other without a key: a body's looks go by its place in the composition too. */
    @Test
    fun `at the end the body is what it is without a key`() {
        fun last(content: @Composable () -> Unit): Shown {
            on = false
            return stage { content() }.use { s ->
                s.frames(8)
                on = true
                s.frames(50)
            }
        }
        val plain = last { if (on) Large() else Small() }
        assertEquals(0, last { Keyed() }.differs(plain))
    }

    @Test
    fun `its words come with it whole`() {
        on = false
        stage { Keyed() }.use { s ->
            s.frames(8)
            on = true
            repeat(20) { assertTrue(!s.frame().words(), "frame $it") }
            assertTrue(s.frames(3).words())
        }
    }

    @Test
    fun `a body whose own size changes goes to it`() {
        on = false
        stage {
            MutantMorphKey("k") { Lime("one", Modifier.absoluteOffset(30.dp, 30.dp), if (on) 220 else 90) }
        }.use { s ->
            val was = s.frames(8).box()
            on = true
            val first = s.frame().box()
            assertTrue(first[2] - was[2] <= 6, "from $was to $first")
            val then = s.frames(6).box()
            assertTrue(then[2] in was[2] + 30..was[2] + 115, "from $was to $then")
            assertTrue(s.frames(20).box()[2] >= was[2] + 125)
        }
    }

    @Test
    fun `without a key, with another or out of its frame nothing runs`() {
        fun first(content: @Composable () -> Unit): List<Int> {
            on = false
            return stage { content() }.use { s ->
                s.frames(8)
                on = true
                s.frame().box()
            }
        }
        val whole = first { if (on) Large() else Small() }
        assertTrue(whole[2] >= 255, "$whole")
        assertEquals(whole, first { if (on) MutantMorphKey("k") { Large() } else Small() })
        assertEquals(whole, first { if (on) MutantMorphKey("k") { Large() } else MutantMorphKey("other") { Small() } })
        // One that comes ten frames after the other left.
        var later by mutableStateOf(false)
        on = false
        stage {
            if (later) {
                MutantMorphKey("k") { Large() }
            } else if (!on) {
                MutantMorphKey("k") { Small() }
            }
        }.use { s ->
            s.frames(8)
            on = true
            s.frames(10)
            later = true
            assertTrue(s.frame().box()[2] >= 255)
        }
    }

    @Test
    fun `the key is not that of a body inside`() {
        on = false
        stage {
            if (on) {
                MutantMorphKey("k") { Large() }
            } else {
                MutantMorphKey("k") {
                    MutantSurface(MutantBody.Card, "outer", Modifier.absoluteOffset(20.dp, 20.dp).size(150.dp, 90.dp)) {
                        Small()
                    }
                }
            }
        }.use { s ->
            s.frames(8)
            on = true
            // It comes from the card, which is not lime where the small body stood on it.
            val first = s.frame()
            assertTrue(first[100, 60] shr 8 and 255 < 90 && !first.words())
        }
    }

    @Test
    fun `nor of one in a group of its own inside`() {
        on = false
        stage {
            MutantMorphKey("k") {
                MutantSurface(MutantBody.Card, "outer", Modifier.absoluteOffset(10.dp, 10.dp).size(280.dp, 150.dp)) {
                    MutantMorphGroup {
                        Box {
                            if (on) {
                                Lime("in", Modifier.absoluteOffset(30.dp, 40.dp), 200)
                            } else {
                                Lime("in", Modifier.absoluteOffset(30.dp, 40.dp), 90)
                            }
                        }
                    }
                }
            }
        }.use { s ->
            val was = s.frames(8)
            assertTrue(was[220, 70] shr 8 and 255 < 90)
            on = true
            assertTrue(s.frame()[220, 70] shr 8 and 255 > 200, "it has its size at once")
        }
    }

    @Test
    fun `its dead pixels come at the middle and whole`() {
        on = false
        stage {
            if (on) {
                MutantMorphKey("k") {
                    MutantSurface(MutantBody.Card, "sq", Modifier.absoluteOffset(20.dp, 20.dp).size(280.dp, 180.dp)) {}
                }
            } else {
                MutantMorphKey("k") { Small() }
            }
        }.use { s ->
            fun Shown.blue() = px.count { (it and 255) > 120 && (it shr 16 and 255) < 90 && (it shr 8 and 255) < 110 }
            s.frames(8)
            on = true
            val seen = List(40) { s.frame().blue() }
            assertTrue(seen.last() > 20, "$seen")
            // 165 ms is the tenth frame, and a tick at rest is a twelfth of a second.
            assertTrue(seen.take(9).all { it <= 4 }, "$seen")
            assertTrue(seen[16] > seen.last() / 2, "$seen")
        }
    }

    @Test
    fun `under reduce motion, a standing clock or without slime it stands at once`() {
        fun first(
            look: MorphLook = MorphLook(),
            clock: MutantClock = MutantClock(startMs = 5_000.0),
            large: @Composable () -> Unit = { Large() },
        ): Shown {
            on = false
            return stage(look, clock) { Keyed(large) }.use { s ->
                s.frames(8)
                on = true
                s.frame()
            }
        }
        assertTrue(first(MorphLook(reduceMotion = true)).words())
        assertTrue(first(clock = MutantClock(startMs = 5_000.0, frozen = true)).words())
        assertTrue(first { Large(state = BodyState.Success) }.words())
        assertTrue(!first().words())
    }

    @Test
    fun `a fill that differs pours down as it goes`() {
        val dark = Color(0xFF24304C)
        on = false
        stage { Keyed { Large(dark) } }.use { s ->
            s.frames(8)
            on = true
            assertTrue(s.frame().box().isNotEmpty())
            val half = s.frames(12)
            val top = half[160, 60] shr 8 and 255
            assertTrue(top < 90, "the new fill is at the top, $top")
            assertTrue(half[160, 150] shr 8 and 255 > 200, "the old one below it")
            assertEquals(emptyList(), s.frames(40).box())
        }
    }

    @Test
    fun `turned back it goes on from what it shows`() {
        for (at in 1..19 step 3) {
            on = false
            stage { Keyed() }.use { s ->
                s.frames(8)
                on = true
                val was = s.frames(at).box()
                on = false
                val now = s.frame().box()
                val off = was.zip(now).maxOf { (a, b) -> kotlin.math.abs(a - b) }
                assertTrue(off <= 20, "turned at $at it goes from $was to $now")
                assertTrue(now[2] <= was[2], "turned at $at it goes on from $was to $now")
                assertTrue(s.frames(30).box()[2] <= 126)
            }
        }
    }

    @Test
    fun `a pressed body's heat goes over to the one it becomes`() {
        val source = MutableInteractionSource()
        val press = PressInteraction.Press(Offset.Zero)
        on = false
        stage {
            if (on) MutantMorphKey("k") { Large() } else MutantMorphKey("k") { Small(source = source) }
        }.use { s ->
            s.frames(8)
            runBlocking { source.emit(press) }
            val hot = s.frames(20)[70, 60]
            runBlocking { source.emit(PressInteraction.Release(press)) }
            on = true
            val first = s.frame()[80, 65]
            val cool = s.frames(45)[100, 100]

            fun red(px: Int) = px shr 16 and 255
            assertTrue(kotlin.math.abs(red(hot) - red(first)) <= 12, "from ${red(hot)} to ${red(first)}")
            assertTrue(kotlin.math.abs(red(cool) - red(hot)) > 20, "it cools: ${red(hot)}, ${red(cool)}")
        }
    }

    /** B-232's rule, by the picture: it catches where that comes into reach, and tears where that leaves it. */
    @Test
    fun `it catches on its way and tears on its way back`() {
        on = false
        stage {
            Lime("beside", Modifier.absoluteOffset(60.dp, 176.dp), 200, 40)
            Keyed()
        }.use { s ->
            s.frames(8)
            on = true
            val there = List(40) { s.frame().pieces() }
            assertEquals(2, there.first())
            val caught = there.indexOf(1)
            assertTrue(caught in 5..25 && there.drop(caught).all { it == 1 }, "$there")
            on = false
            val back = List(50) { s.frame().pieces() }
            assertEquals(1, back.first())
            val torn = back.indexOf(2)
            assertTrue(torn in 1..15 && back.drop(torn).all { it == 2 }, "$back")
        }
    }

    /** Two 4 dp apart, the second 70 dp wide or, once [on], 130. With [both] the first goes on from another too. */
    @Composable
    private fun Beside(both: Boolean) {
        MutantMorphKey("first") {
            val at = Modifier.absoluteOffset(20.dp, 60.dp)
            if (both && on) Lime("other", at, 90) else Lime("beside", at, 90)
        }
        MutantMorphKey("second") {
            val at = Modifier.absoluteOffset(114.dp, 60.dp)
            if (on) Lime("wide", at, 130) else Lime("small", at, 70)
        }
    }

    /** B-256: a neck is of the key, so it neither tears nor catches when one body becomes another. */
    @Test
    fun `it keeps its neck as it becomes another, and its neighbour's too`() {
        for (browser in listOf(false, true)) {
            for (both in listOf(false, true)) {
                for (turnedAt in listOf(1, 7, 14, 40)) {
                    on = false
                    stage(MorphLook(browser)) { Beside(both) }.use { s ->
                        assertEquals(1, s.frames(30).pieces())
                        on = true
                        repeat(turnedAt) {
                            if (browser) Thread.sleep(10)
                            assertEquals(1, s.frame().pieces(), "frame $it, both $both, browser $browser")
                        }
                        on = false
                        repeat(40) {
                            if (browser) Thread.sleep(10)
                            assertEquals(1, s.frame().pieces(), "$it back from $turnedAt, both $both, browser $browser")
                        }
                    }
                }
            }
        }
    }

    /** Between two frames it asks for no draw: a group that woke itself hung every test that waits for idle. */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `on its way it is idle between two frames`() {
        on = false
        var draws = 0
        runDesktopComposeUiTest(MorphStage.WIDE, MorphStage.TALL) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    // A hang cannot be interrupted, a throw can be read.
                    LocalMutantFrameProbe provides { _, _, _ -> check(++draws < MOST_DRAWS) { "it draws for ever" } },
                ) {
                    MutantTheme { MutantMorphGroup { Beside(both = false) } }
                }
            }
            mainClock.advanceTimeBy(300)
            on = true
            repeat(12) {
                mainClock.advanceTimeByFrame()
                draws = 0
                waitForIdle()
            }
        }
    }

    /** Drawn out past where a pair catches, a strand holds a body that has come in this frame only if it was the old one's. */
    @Test
    fun `a strand drawn out goes over to the next body`() {
        for (both in listOf(false, true)) {
            for (gap in listOf(20, 23)) {
                on = false
                var apart by mutableIntStateOf(4)
                stage {
                    MutantMorphKey("first") {
                        val at = Modifier.absoluteOffset(20.dp, 60.dp)
                        if (both && on) Lime("other", at, 90) else Lime("beside", at, 90)
                    }
                    MutantMorphKey("second") {
                        val at = Modifier.absoluteOffset((110 + apart).dp, 60.dp)
                        if (on) Lime("wide", at, 130) else Lime("small", at, 70)
                    }
                }.use { s ->
                    s.frames(20)
                    for (g in 5..gap) {
                        apart = g
                        s.frame()
                    }
                    assertEquals(1, s.frames(20).pieces(), "$gap dp apart")
                    on = true
                    repeat(40) { assertEquals(1, s.frame().pieces(), "frame $it, $gap dp apart, both $both") }
                }
            }
        }
    }

    /** The body that leaves and the one that comes differ in all a neck is made by: outline, corners, shadow, fill, drawn first. */
    @Test
    fun `in the frame it becomes another nothing of the pair changes`() {
        val dark = Color(0xFF24304C)
        val was = MutantBody.Btn.profile.with(radius = 26.0, outline = 6.0)
        for ((x, y) in listOf(116 to 60, 106 to 112)) {
            for (first in listOf(false, true)) {
                on = false
                val beside = @Composable {
                    val at = Modifier.absoluteOffset(20.dp, 60.dp).size(90.dp, 56.dp)
                    MutantSurface(MutantBody.Btn, "beside", at, fill = dark) {}
                }
                stage {
                    if (!first) beside()
                    MutantMorphKey("k") {
                        val at = Modifier.absoluteOffset(x.dp, y.dp).size(80.dp, 56.dp)
                        val lime = MutantTheme.colors.primary
                        if (on) {
                            MutantSurface(MutantBody.Btn, "next", at, fill = lime) {}
                        } else {
                            MutantSurface(MutantBody.Btn, "was", at, fill = lime, shadow = Color.Black, profile = was) {
                            }
                        }
                    }
                    if (first) beside()
                }.use { s ->
                    s.frames(20)
                    // Just past a tick, so that the two frames are of one.
                    val tick = s.clock.restTimeMs()
                    while (s.clock.restTimeMs() == tick) s.frame()
                    val before = s.frame()
                    on = true
                    val changed = s.frame().differs(before, over = 24)
                    assertTrue(changed <= 8, "$changed px, at $x, $y, the neighbour drawn last: $first")
                }
            }
        }
    }

    @Test
    fun `a neighbour does not reach for one that is not there yet`() {
        fun beside(
            keyed: Boolean,
            from: Double,
        ): List<Shown> {
            on = false
            return stage(clock = MutantClock(startMs = from)) {
                // Not by an offset, under which it would stand still (B-255).
                Lime("beside", Modifier.absolutePadding(264.dp, 80.dp), 50, 48)
                if (keyed) Keyed()
            }.use { s ->
                s.frames(8)
                on = true
                List(12) { s.frame() }
            }
        }
        for (from in listOf(5_000, 5_300)) {
            val (a, b) = listOf(true, false).map { beside(it, from.toDouble()) }
            for (i in a.indices) {
                for (y in 60 until 150) {
                    for (x in 248 until 320) assertEquals(b[i][x, y], a[i][x, y], "from $from, frame $i at $x, $y")
                }
            }
        }
    }

    @Test
    fun `a chip stands in a group`() {
        stage { MutantChip("Шум", true, {}) }.use { assertTrue(it.frames(3).box().isNotEmpty()) }
    }

    private companion object {
        /** Between the few that a frame's end asks for and those of a loop. */
        const val MOST_DRAWS = 200
    }
}
