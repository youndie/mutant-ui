package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** B-225: a body whose size changes goes with it, and has an instance of its own once that has stood for a tick. */
class SizeRunTest {
    private var wide by mutableIntStateOf(200)
    private var tall by mutableIntStateOf(56)
    private var state by mutableStateOf(BodyState.Rest)
    private val drawn = LinkedHashSet<Instance>()

    /** A lime card at 20, 40; its words are a white square that keeps to its right side. */
    @Composable
    private fun Body(
        source: MutableInteractionSource? = null,
        focused: Boolean = false,
        name: String = "body",
        slide: SlideRequest? = null,
    ) = MutantSurface(
        MutantBody.Card,
        name,
        Modifier.absolutePadding(20.dp, 40.dp).requiredSize(wide.dp, tall.dp),
        fill = MutantTheme.colors.primary,
        interactionSource = source,
        focused = focused,
        slide = slide,
        state = state,
        probe = { drawn += it },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Box(
                Modifier
                    .absolutePadding(right = 14.dp)
                    .size(20.dp)
                    .mutantCleanZone()
                    .background(Color.White),
            )
        }
    }

    private fun stage(
        look: MorphLook = MorphLook(),
        clock: MutantClock = MutantClock(startMs = 5_000.0),
        content: @Composable () -> Unit = { Body() },
    ) = MorphStage(clock, look, content)

    /** The last column of lime, looked for across the body's middle, and the last row down it. */
    private fun Shown.right() = (0 until MorphStage.WIDE).last { x -> lime(x, 40 + tall / 2) }

    private fun Shown.bottom() = (0 until MorphStage.TALL).last { y -> lime(60, y) }

    private fun Shown.lime(
        x: Int,
        y: Int,
    ): Boolean {
        val c = this[x, y]
        return (c shr 8 and 255) > 180 && (c shr 8 and 255) > 3 * (c and 255)
    }

    /** How much of the words' square shows, px. */
    private fun Shown.white(): Int {
        val xs = 20 + wide - 34 until 20 + wide - 14
        val ys = 40 + tall / 2 - 10 until 40 + tall / 2 + 10
        return ys.sumOf { y -> xs.count { x -> this[x, y] and 0xffffff == 0xffffff } }
    }

    private val looks = listOf(MorphLook(), MorphLook(browser = true))

    @Test
    fun `dragged from 200 to 400 over 60 frames it is drawn from two instances`() {
        for (look in looks) {
            wide = 200
            drawn.clear()
            stage(look).use { s ->
                s.frames(12)
                assertEquals(1, drawn.size)
                repeat(60) {
                    wide = 200 + 200 * (it + 1) / 60
                    s.frames(1)
                }
                assertEquals(1, drawn.size, "while it moves, browser ${look.browser}")
                s.frames(40)
                assertEquals(listOf(200.0, 400.0), drawn.map { it.slot.w }, "browser ${look.browser}")
            }
        }
    }

    @Test
    fun `dragged slowly it waits for a tick of rest`() {
        for (look in looks) {
            wide = 120
            drawn.clear()
            stage(look).use { s ->
                s.frames(12)
                repeat(12) {
                    wide += 1
                    s.frames(4)
                }
                assertEquals(1, drawn.size, "browser ${look.browser}")
                s.frames(3)
                assertEquals(1, drawn.size, "browser ${look.browser}")
                s.frames(12)
                assertEquals(2, drawn.size, "browser ${look.browser}")
            }
        }
    }

    /** What is built as it rests may come at any frame of the next drag, and is gone over to then, too. */
    @Test
    fun `dragged on after a rest nothing of it leaps`() {
        for (look in looks) {
            for (rest in 7..11) {
                wide = 120
                stage(look).use { s ->
                    s.frames(12)
                    wide = 150
                    var before = s.frames(rest)
                    repeat(16) {
                        wide += 1
                        val now = s.frames(1)
                        val d = now.differs(before)
                        assertTrue(d < CUT, "$d px, frame $it, rest $rest, browser ${look.browser}")
                        before = now
                    }
                }
            }
        }
    }

    @Test
    fun `a change that is not of size alone is drawn in its frame`() {
        var turned by mutableStateOf(false)
        val changes =
            listOf<@Composable () -> Unit>(
                { Body(name = if (turned) "one" else "other") },
                { Body(slide = SlideRequest(turned, -40.0)) },
            )
        for ((i, change) in changes.withIndex()) {
            wide = 120
            turned = false
            drawn.clear()
            stage { change() }.use { s ->
                s.frames(12)
                wide = 160
                turned = true
                s.frames(1)
                assertEquals(listOf(120.0, 160.0), drawn.map { it.slot.w }, "change $i")
            }
        }
    }

    @Test
    fun `dragged it keeps to the edge and its words are whole`() {
        for (look in looks) {
            wide = 120
            stage(look).use { s ->
                s.frames(12)
                repeat(40) {
                    wide += 4
                    val now = s.frames(1)
                    val off = 20 + wide - now.right()
                    assertTrue(off in -2..6, "$off px short at frame $it, browser ${look.browser}")
                    assertEquals(400, now.white(), "at frame $it, browser ${look.browser}")
                }
            }
        }
    }

    @Test
    fun `at rest it is the body of its last size to the bit`() {
        fun last(content: () -> Unit): Shown {
            wide = 120
            return stage(MorphLook(asImage = false)).use { s ->
                s.frames(1)
                content()
                s.frames(9)
                repeat(20) {
                    if (wide < 240) wide += 6
                    s.frames(1)
                }
                s.frames(50)
            }
        }
        assertEquals(0, last {}.differs(last { wide = 240 }))
    }

    @Test
    fun `one change of size runs and its words come from under the edge`() {
        for (look in looks) {
            wide = 120
            stage(look).use { s ->
                var before = s.frames(12).right()
                val from = before
                wide = 240
                var seen = 0
                repeat(20) {
                    val now = s.frames(1)
                    val right = now.right()
                    // 2 of the way over 330 ms is the curve's fastest, dp a ms.
                    assertTrue(right - before in -1..14, "from $before to $right at frame $it")
                    // The words' middle row: nothing of them past the body.
                    val out =
                        (right + 6 until MorphStage.WIDE).count { x -> now[x, 40 + tall / 2] and 0xffffff == 0xffffff }
                    assertEquals(0, out, "words past the edge at frame $it")
                    if (it == 0) assertTrue(right - from <= 2)
                    before = right
                    seen = now.white()
                }
                assertTrue(before - from >= 116)
                assertEquals(400, seen)
            }
        }
    }

    @Test
    fun `turned back in the next frame it leaps nowhere`() {
        wide = 120
        stage().use { s ->
            s.frames(12)
            wide = 240
            var before = s.frames(2).right()
            wide = 120
            repeat(20) {
                val now = s.frames(1).right()
                assertTrue(abs(now - before) <= 14, "from $before to $now at frame $it")
                before = now
            }
            assertTrue(before in 130..142, "$before")
        }
    }

    @Test
    fun `a line more in a dragged body does not leap`() {
        wide = 220
        tall = 90
        stage().use { s ->
            var before = s.frames(12).bottom()
            repeat(40) {
                wide -= 3
                if (it == 15) tall = 130
                val now = s.frames(1)
                assertTrue(now.bottom() - before in -3..8, "from $before to ${now.bottom()} at frame $it")
                assertTrue(20 + wide - now.right() in -3..6, "${now.right()} for ${20 + wide} at frame $it")
                before = now.bottom()
            }
            assertTrue(before >= 165)
        }
        tall = 56
    }

    @Test
    fun `one that grows about its middle goes to both sides`() {
        wide = 100
        stage {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { Body() }
        }.use { s ->
            fun left(x: Shown) = (0 until MorphStage.WIDE).first { i -> x.lime(i, 40 + tall / 2) }
            val was = s.frames(12)
            wide = 200
            val first = s.frame()
            assertTrue(abs(left(first) - left(was)) <= 2 && abs(first.right() - was.right()) <= 2)
            val then = s.frames(6)
            assertTrue(left(was) - left(then) in 10..46 && then.right() - was.right() in 10..46)
        }
    }

    @Test
    fun `under reduce motion it has its size at once`() {
        wide = 120
        drawn.clear()
        stage(MorphLook(reduceMotion = true)).use { s ->
            s.frames(12)
            wide = 240
            assertTrue(20 + 240 - s.frame().right() in 0..6)
            assertEquals(2, drawn.size)
        }
    }

    private fun paused(
        look: MorphLook,
        content: @Composable () -> Unit = { Body() },
    ) = stage(
        MorphLook(browser = look.browser, reduceMotion = true, asImage = look.asImage),
        MutantClock(startMs = 5_000.0).apply { paused = true },
        content,
    )

    /** B-257: the first change cannot tell that it is the first of many, and is drawn as its own. */
    @Test
    fun `under the pause dragged from 200 to 400 over 60 frames it is drawn from two instances`() {
        for (look in looks) {
            wide = 200
            drawn.clear()
            paused(look).use { s ->
                s.frames(12)
                assertEquals(listOf(200.0), drawn.map { it.slot.w })
                drawn.clear()
                repeat(60) {
                    wide = 200 + 200 * (it + 1) / 60
                    val now = s.frames(1)
                    // The browser has the first one's own two frames late (B-162); past 300 the edge is out of the window.
                    if (20 + wide > 300 || (look.browser && it <= 2)) return@repeat
                    val off = 20 + wide - now.right()
                    assertTrue(off in -2..6, "$off px short at frame $it, browser ${look.browser}")
                }
                assertTrue(drawn.all { it.slot.w <= 203 }, "${drawn.map { it.slot.w }}, browser ${look.browser}")
                s.frames(40)
                val of = drawn.map { it.slot.w }.filter { it > 200 }
                assertEquals(listOf(203.0, 400.0), of, "browser ${look.browser}")
                assertFalse(s.asks(), "at rest, browser ${look.browser}")
            }
        }
    }

    @Test
    fun `under the pause one change is its own at once and asks for no more`() {
        wide = 120
        drawn.clear()
        paused(MorphLook()).use { s ->
            s.frames(12)
            assertFalse(s.asks())
            wide = 240
            val own = s.frame()
            assertEquals(listOf(120.0, 240.0), drawn.map { it.slot.w })
            assertEquals(0, s.frames(40).differs(own))
            assertFalse(s.asks())
        }
    }

    @Test
    fun `under the pause dragged slowly it waits for its frames of rest`() {
        for (look in looks) {
            wide = 120
            paused(look).use { s ->
                s.frames(12)
                wide += 1
                s.frames(10)
                drawn.clear()
                repeat(6) {
                    wide += 1
                    s.frames(10)
                }
                assertEquals(listOf(121.0), drawn.map { it.slot.w }, "browser ${look.browser}")
                s.frames(20)
                assertEquals(listOf(121.0, 127.0), drawn.map { it.slot.w }, "browser ${look.browser}")
            }
        }
    }

    /** Its neighbour, too: under the pause nothing draws it again by itself. */
    @Test
    fun `under the pause it comes to rest as after one change`() {
        val alone: @Composable () -> Unit = { Body() }
        val joined: @Composable () -> Unit = {
            MutantMorphGroup {
                Box(Modifier.fillMaxSize()) {
                    Body()
                    Lime("beside", Modifier.absolutePadding(left = 20.dp, top = 40.dp + tall.dp + 4.dp), 90)
                }
            }
        }
        // The neighbour drawn before it.
        val under: @Composable () -> Unit = {
            MutantMorphGroup {
                Box(Modifier.fillMaxSize()) {
                    Lime("beside", Modifier.absolutePadding(left = 20.dp, top = 40.dp + tall.dp + 4.dp), 90)
                    Body()
                }
            }
        }
        for (look in looks) {
            for ((i, content) in listOf(alone, joined, under).withIndex()) {
                fun last(steps: Int): Shown {
                    wide = 120
                    return paused(look, content).use { s ->
                        s.frames(12)
                        repeat(steps) {
                            wide += 60 / steps
                            s.frames(1)
                        }
                        s.frames(50)
                    }
                }
                assertEquals(0, last(20).differs(last(1)), "scene $i, browser ${look.browser}")
            }
        }
    }

    @Test
    fun `under the pause a success shows at once while it is dragged`() {
        wide = 120
        paused(MorphLook()).use { s ->
            s.frames(12)
            repeat(4) {
                wide += 4
                s.frames(1)
            }
            drawn.clear()
            state = BodyState.Success
            assertTrue(20 + wide - s.frame().right() in 0..6)
            assertEquals(listOf(wide.toDouble()), drawn.map { it.slot.w })
        }
        state = BodyState.Rest
    }

    @Test
    fun `under the pause its focus shows at once while it is dragged`() {
        wide = 120
        var focused by mutableStateOf(false)
        paused(MorphLook()) { Body(focused = focused) }.use { s ->
            s.frames(12)
            repeat(4) {
                wide += 4
                s.frames(1)
            }
            drawn.clear()
            focused = true
            s.frame()
            assertEquals(listOf(wide.toDouble()), drawn.map { it.slot.w })
        }
    }

    /** A still draws what it is given: nothing in it waits for a frame. */
    @Test
    fun `on a frozen clock each size is its own`() {
        wide = 120
        drawn.clear()
        stage(clock = MutantClock(startMs = 5_000.0, frozen = true)).use { s ->
            repeat(3) {
                s.frame()
                assertFalse(s.asks())
                wide += 10
            }
            assertEquals(listOf(120.0, 130.0, 140.0), drawn.map { it.slot.w })
        }
    }

    @Test
    fun `under the pause composed again between two sizes it stays stretched`() {
        wide = 120
        val sources = List(2) { MutableInteractionSource() }
        var turned by mutableIntStateOf(0)
        paused(MorphLook()) { Body(sources[turned % 2]) }.use { s ->
            s.frames(12)
            wide += 4
            s.frames(1)
            drawn.clear()
            repeat(6) {
                wide += 4
                s.frames(1)
                turned++
                s.frames(2)
            }
            assertEquals(listOf(124.0), drawn.map { it.slot.w })
        }
    }

    @Test
    fun `the pause lifted after a drag nothing is played`() {
        for (look in looks) {
            wide = 120
            val clock = MutantClock(startMs = 5_000.0).apply { paused = true }
            stage(look, clock).use { s ->
                s.frames(12)
                repeat(10) {
                    wide += 6
                    s.frames(1)
                }
                val rest = s.frames(50)
                clock.paused = false
                // Within the tick the pause stood at.
                assertEquals(0, s.frames(3).differs(rest), "browser ${look.browser}")
            }
        }
    }

    @Test
    fun `its state goes with it`() {
        wide = 120
        state = BodyState.Error
        stage { Body(focused = true) }.use { s ->
            // The brackets, 7 dp out of the slot: a column of a colour that is neither the ground's nor the body's.
            fun Shown.bracket(at: Int) = (at - 2..at + 2).any { x -> this[x, 40 + tall + 4] != this[300, 200] }
            s.frames(12)
            repeat(20) {
                wide += 4
                val now = s.frames(1)
                assertTrue(it < 6 || now.bracket(20 + wide + 7), "at frame $it")
            }
        }
        state = BodyState.Rest
    }

    @Test
    fun `pressed it is hot while it moves`() {
        wide = 120
        val source = MutableInteractionSource()
        stage { Body(source) }.use { s ->
            val cold = s.frames(12)[60, 60]
            runBlocking { source.emit(PressInteraction.Press(Offset(5f, 5f))) }
            s.frames(20)
            wide += 4
            assertTrue(s.frames(2)[60, 60] != cold)
        }
    }

    @Test
    fun `disabled on the way it is without signal at once`() {
        wide = 120
        stage().use { s ->
            s.frames(12)
            wide = 240
            s.frames(3)
            state = BodyState.Success
            assertTrue(20 + 240 - s.frame().right() in 0..6)
        }
        state = BodyState.Rest
    }

    /** B-256: given at once and dragged; its neighbour lies under it. */
    @Test
    fun `joined to a neighbour its size runs and the neck holds`() {
        // Over the words, whose square the side passes under.
        fun Shown.side() = (0 until MorphStage.WIDE).last { x -> lime(x, 40 + 14) }
        for (dragged in listOf(false, true)) {
            wide = 100
            drawn.clear()
            stage {
                MutantMorphGroup {
                    Box(Modifier.fillMaxSize()) {
                        Body()
                        Lime("beside", Modifier.absolutePadding(left = 20.dp, top = 40.dp + tall.dp + 4.dp), 90)
                    }
                }
            }.use { s ->
                s.frames(12)
                var last = s.frame().side()
                for (i in 1..50) {
                    wide = if (dragged) min(160, 100 + 3 * i) else 160
                    val now = s.frame()
                    assertEquals(1, now.pieces(), "frame $i, dragged $dragged")
                    assertTrue(
                        now.side() - last in -4..12,
                        "frame $i goes from $last to ${now.side()}, dragged $dragged",
                    )
                    last = now.side()
                }
                assertTrue(20 + 160 - last in -3..6, "it ends at $last")
            }
        }
    }

    private companion object {
        /** Between what a tick on the way changes, 2 330 px at most, and what another body in its place does, 3 110. */
        const val CUT = 2_700
    }
}
