package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-268: a body that buds in a joined row, or goes back, opens and closes its room as it goes. */
class PushedByBudTest {
    private var on by mutableStateOf(false)
    private var by by mutableIntStateOf(0)

    private fun stage(
        browser: Boolean = false,
        shown: Boolean = false,
        content: @Composable () -> Unit,
    ): MorphStage {
        on = shown
        by = 0
        return MorphStage(MutantClock(startMs = 5_000.0), MorphLook(browser)) { content() }
    }

    /** 80, 70 and 80 dp in a row, 4 dp apart; the middle one comes and goes. The last has a white square 10 dp from its left. */
    @Composable
    private fun Three(among: Alignment.Horizontal = Alignment.Start) =
        MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp)) {
            Row(Modifier.fillMaxWidth().offset { IntOffset(by, 0) }, Arrangement.spacedBy(4.dp, among)) {
                Lime("first", width = 80)
                MutantAppear(on) { Lime("middle", width = MIDDLE) }
                Last()
            }
        }

    @Composable
    private fun Last() =
        Lime("third", width = 80) {
            Box(Modifier.absoluteOffset(10.dp, 18.dp).size(12.dp).background(Color.White))
        }

    /** The left and right ends of what is lime, a third of the way down the bodies. */
    private fun Shown.ends(): Pair<Int, Int> {
        val lime = (0 until MorphStage.WIDE).filter { x -> (68..100).any { y -> lime(x, y) } }
        return lime.min() to lime.max()
    }

    private fun Shown.lime(
        x: Int,
        y: Int,
    ): Boolean {
        val green = this[x, y] shr 8 and 255
        return green > 200 && green > 3 * (this[x, y] and 255)
    }

    /** The left end of the white square, which no tile of a mosaic is as wide as. */
    private fun Shown.words(): Int =
        (0 until MorphStage.WIDE - SQUARE).first { x ->
            (x until x + SQUARE).all { this[it, 84] and 0xffffff == 0xffffff }
        }

    /** What is wrong in [frames] of [this], shown as [on] says in each: a leap of an end or the words, or a row in pieces. */
    private fun MorphStage.wrong(
        name: String,
        browser: Boolean,
        frames: Int,
        most: Int = MOST,
        on: (Int) -> Boolean,
    ): List<String> {
        val wrong = ArrayList<String>()
        var last = settled()
        for (i in 1..frames) {
            this@PushedByBudTest.on = on(i)
            val now = if (browser) settled() else frame()
            if (now.pieces() != 1) wrong += "$name, frame $i: ${now.pieces()} pieces"
            val (l, r) = last.ends()
            val (l1, r1) = now.ends()
            val word = now.words() - last.words()
            if (abs(l1 - l) > most || abs(r1 - r) > most || abs(word) > most) {
                wrong += "$name, frame $i: from $l–$r to $l1–$r1, the words by $word"
            }
            last = now
        }
        return wrong
    }

    /** But for what is in two in one frame alone: a strand as thin as a pixel is lost for one between two columns. */
    private fun List<String>.torn(): List<String> {
        val frame = Regex("frame (\\d+): 2 pieces")

        fun of(w: String) = frame.find(w)?.let { it.groupValues[1].toInt() }
        val at = mapNotNull(::of).toSet()
        return filterNot { w -> of(w)?.let { it - 1 !in at && it + 1 !in at } == true }
    }

    private fun check(wrong: List<String>) =
        assertTrue(wrong.isEmpty(), "${wrong.size}:\n" + wrong.take(60).joinToString("\n"))

    @Test
    fun `a row of three opens for the middle one and closes after it`() {
        val wrong = ArrayList<String>()
        for (browser in listOf(false, true)) {
            for (among in listOf(Alignment.Start, Alignment.CenterHorizontally, Alignment.End)) {
                for (turnedAt in listOf(1, 7, 14, 45)) {
                    stage(browser) { Three(among) }.use { s ->
                        s.frames(30)
                        wrong +=
                            s.wrong("browser $browser, $among, turned at $turnedAt", browser, turnedAt + 45) {
                                it <= turnedAt
                            }
                    }
                }
            }
        }
        check(wrong)
    }

    /** Bodies of [wide] in a row, each there as [there] says of it and of [on]; those that ever are not come by a [MutantAppear]. */
    @Composable
    private fun Of(
        wide: List<Int>,
        spacing: Int = 16,
        there: (Int) -> Boolean,
        appears: (Int) -> Boolean,
    ) = MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp), spacing.dp) {
        Row(Modifier.offset { IntOffset(by, 0) }, Arrangement.spacedBy(4.dp)) {
            for ((i, w) in wide.withIndex()) {
                if (appears(i)) MutantAppear(there(i)) { Lime("body$i", width = w) } else Lime("body$i", width = w)
            }
            Last()
        }
    }

    @Test
    fun `with another spacing and another width it is one piece too`() {
        val wrong = ArrayList<String>()
        for (spacing in listOf(10, 24)) {
            for (middle in listOf(30, 120)) {
                stage { Of(listOf(60, middle), spacing, { on }, { it == 1 }) }.use { s ->
                    s.frames(30)
                    wrong += s.wrong("spacing $spacing, $middle wide", false, 80, MORE) { it <= 40 }.torn()
                }
            }
        }
        check(wrong)
    }

    /**
     * B-269: the one comes out of the first and the other out of the last. The row is of [wide] and the last, 80 dp: the first is there
     * in the frames of [first] and the second in those of [second].
     */
    private fun two(
        wide: List<Int>,
        browser: Boolean,
        first: IntRange,
        second: IntRange,
        most: Int = MOST,
    ): List<String> {
        var two by mutableStateOf(false)
        return stage(browser) { Of(wide, there = { if (it == 1) on else two }, appears = { it > 0 }) }.use { s ->
            s.frames(30)
            s.wrong("$wide, browser $browser, $first and $second", browser, max(first.last, second.last) + 45, most) {
                two = it in second
                it in first
            }
        }
    }

    @Test
    fun `two that come out of both sides and go together or one by one never part the row`() {
        val wrong = ArrayList<String>()
        for (browser in listOf(false, true)) {
            for (later in listOf(0, 3, 10, 30)) {
                wrong += two(listOf(50, 40, 40), browser, 1..45, 1 + later..45 + later)
                if (later > 0) wrong += two(listOf(50, 40, 40), browser, 1 + later..45 + later, 1..45)
            }
        }
        check(wrong)
    }

    @Test
    fun `two that come out of both sides and turn on their way never part the row`() {
        val wrong = ArrayList<String>()
        for (browser in listOf(false, true)) {
            for (at in listOf(5, 12)) wrong += two(listOf(50, 40, 40), browser, 1..at, 1..at)
            wrong += two(listOf(50, 40, 40), browser, 1..45, 1..8)
        }
        check(wrong)
    }

    @Test
    fun `two of other widths that come out of both sides never part the row`() {
        val wrong = ArrayList<String>()
        for (wide in listOf(listOf(40, 80, 60), listOf(50, 24, 60), listOf(40, 120, 24))) {
            for (later in listOf(0, 3, 5)) wrong += two(wide, false, 1..45, 1 + later..45 + later, MORE).torn()
            wrong += two(wide, false, 1..12, 1..12, MORE).torn()
        }
        check(wrong)
    }

    @Test
    fun `one that came later closes with the others`() {
        var two by mutableStateOf(false)
        stage { Of(listOf(50, 40, 40), there = { if (it == 1) on else two }, appears = { it > 0 }) }.use { s ->
            s.frames(30)
            check(
                s.wrong("the second later", false, 170) {
                    two = it > 40
                    it <= 90
                },
            )
        }
    }

    /** Its coming moved nobody yet, so nothing tells what its room's going will do: those after it go once it is gone. */
    @Test
    fun `one that came before the last leaves no leap behind`() {
        var last by mutableStateOf(false)
        stage {
            MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Lime("first", width = 80)
                    MutantAppear(on) { Lime("middle", width = MIDDLE) }
                    if (last) Last()
                }
            }
        }.use { s ->
            s.frames(30)
            on = true
            s.frames(30)
            last = true
            val was = s.frames(30).words()
            check(s.wrong("the last later", false, 60) { false }.filterNot { "pieces" in it })
            assertEquals(was - MIDDLE - 4, s.frame().words())
            assertEquals(1, s.frame().pieces())
        }
    }

    /** It was of the row as the middle one came; what is no longer joined to it does not go with it. */
    @Test
    fun `one taken away from the row since stands as the middle one goes`() {
        var away by mutableStateOf(0)
        stage {
            MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Lime("first", width = 60)
                    MutantAppear(on) { Lime("middle", width = 40) }
                    Box(Modifier.offset { IntOffset(away, 0) }) { Last() }
                }
            }
        }.use { s ->
            s.frames(30)
            on = true
            s.frames(40)
            away = 70
            val was = s.frames(30).words()
            on = false
            val film = List(40) { s.frame().words() }
            assertEquals(setOf(was, was - 44), film.toSet())
        }
    }

    @Test
    fun `without a MutantAppear they are moved at once`() {
        stage { Of(if (on) listOf(80, MIDDLE) else listOf(80), there = { true }, appears = { false }) }.use { s ->
            val was = s.frames(30).words()
            on = true
            assertEquals(was + MIDDLE + 4, s.frame().words())
            s.frames(30)
            on = false
            assertEquals(was, s.frame().words())
        }
    }

    /** Its host and all go in the middle of the way, by the application's hand. */
    @Test
    fun `taken out on its way it leaves no leap behind`() {
        var there by mutableStateOf(true)
        stage { Of(if (there) listOf(80, MIDDLE) else listOf(80), there = { on }, appears = { it == 1 }) }.use { s ->
            val was = s.frames(30).words()
            check(
                s
                    .wrong("taken out", false, 50) {
                        there = it < 9
                        it < 9
                    }.filterNot { "pieces" in it },
            )
            assertEquals(was, s.frame().words())
        }
    }

    /** What moves them all in the frame it comes or its room goes, a scroll or a parent, moves their pictures at once. */
    @Test
    fun `what moves them all is not run after`() {
        stage { Three() }.use { s ->
            val was = s.frames(30).words()
            on = true
            by = 9
            assertEquals(was + 9, s.frame().words())
            s.frames(30)
            on = false
            // Its room goes in the frame it does, 330 ms on.
            val film =
                List(30) {
                    by = 9 + 3 * it
                    s.frame().words()
                }
            for ((a, b) in film.zipWithNext()) assertTrue(abs(b - a - 3) <= MOST, "$film")
            for ((a, b) in film.takeLast(8).zipWithNext()) assertTrue(abs(b - a - 3) <= 1, "$film")
            assertEquals(was + by, s.frames(20).words())
        }
    }

    @Test
    fun `a pause ends it where the layout has them`() {
        stage { Three() }.use { s ->
            val was = s.frames(30).words()
            on = true
            s.frames(6)
            s.clock.paused = true
            assertEquals(was + MIDDLE + 4, s.frame().words(), "as it comes")
            s.clock.paused = false
            assertEquals(was + MIDDLE + 4, s.frame().words(), "after it")
            s.frames(10)
            on = false
            s.frames(6)
            s.clock.paused = true
            assertEquals(was, s.frame().words(), "as it goes")
            s.clock.paused = false
            assertEquals(was, s.frame().words(), "gone")
        }
    }

    @Test
    fun `a column opens as a row does`() {
        stage {
            MutantMorphGroup(Modifier.absoluteOffset(8.dp, 8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Lime("first", width = 90, height = 50)
                    MutantAppear(on) { Lime("middle", width = 90, height = 60) }
                    Lime("third", width = 90, height = 50)
                }
            }
        }.use { s ->
            fun Shown.end() = (0 until MorphStage.TALL).last { y -> lime(24, y) && lime(80, y) }
            var last = s.frames(30).end()
            val was = last
            for (i in 1..90) {
                on = i <= 45
                val now = s.frame()
                assertEquals(1, now.pieces(), "frame $i")
                assertTrue(abs(now.end() - last) <= MOST, "frame $i: from $last to ${now.end()}")
                last = now.end()
                if (i == 45) assertTrue(abs(last - was - 64) <= 3, "open: from $was to $last")
            }
        }
    }

    /** Bodies laid out by themselves, not in a row: nothing moves them, and nothing stands off its slot. */
    @Test
    fun `one that takes no room moves nobody`() {
        stage {
            MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp)) {
                Box {
                    Lime("first", width = 80)
                    MutantAppear(on, Modifier.absoluteOffset(84.dp)) { Lime("middle", width = MIDDLE) }
                    Box(Modifier.absoluteOffset(158.dp)) { Last() }
                }
            }
        }.use { s ->
            val was = s.frames(30).words()
            for (i in 1..90) {
                on = i <= 45
                assertEquals(was, s.frame().words(), "frame $i")
            }
        }
    }

    private companion object {
        const val MIDDLE = 70
        const val SQUARE = 11

        /** The fastest an end goes in a frame of 16 ms, 74 dp over 330 ms, and what a tick of the boil does to it. */
        const val MOST = 13

        /** The same of 124 dp. */
        const val MORE = 19
    }
}
