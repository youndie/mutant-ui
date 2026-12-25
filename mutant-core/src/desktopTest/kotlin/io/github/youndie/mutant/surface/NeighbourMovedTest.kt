package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-263: a body that the layout moves because one it is joined to changed goes with that one. */
class NeighbourMovedTest {
    private var on by mutableStateOf(false)
    private var by by mutableIntStateOf(0)
    private var clicks = 0

    private fun stage(
        browser: Boolean = false,
        reduceMotion: Boolean = false,
        content: @Composable () -> Unit,
    ): MorphStage {
        on = false
        by = 0
        return MorphStage(MutantClock(startMs = 5_000.0), MorphLook(browser, reduceMotion = reduceMotion)) { content() }
    }

    /** Three in a row 4 dp apart; the first is [LESS] wide, then [MORE]. The last has a white square 10 dp from its left. */
    @Composable
    private fun Three(
        keyed: Boolean = false,
        among: Arrangement.Horizontal = Arrangement.Start,
        two: Boolean = false,
    ) = MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp)) {
        Row(
            Modifier.fillMaxWidth().offset {
                androidx.compose.ui.unit
                    .IntOffset(by, 0)
            },
            Arrangement.spacedBy(4.dp, if (among == Arrangement.End) Alignment.End else Alignment.Start),
        ) {
            val wide = if (on) MORE else LESS
            if (!keyed) {
                Lime("first", width = wide)
            } else if (on) {
                MutantMorphKey("k") { Lime("other", width = MORE) }
            } else {
                MutantMorphKey("k") { Lime("first", width = LESS) }
            }
            Lime("second", width = if (two && on) 80 else 60)
            Lime("third", width = 60) {
                Box(Modifier.clickable { clicks++ }) {
                    Box(Modifier.absoluteOffset(10.dp, 18.dp).size(12.dp).background(Color.White))
                }
            }
        }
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

    /** The left end of the white square. */
    private fun Shown.words(): Int = (0 until MorphStage.WIDE).first { x -> this[x, 84] and 0xffffff == 0xffffff }

    @Test
    fun `a row of three stays one piece and leaps nowhere`() {
        val wrong = ArrayList<String>()
        for (browser in listOf(false, true)) {
            for (keyed in listOf(false, true)) {
                for (among in listOf(Arrangement.Start, Arrangement.End)) {
                    for (two in listOf(false, true)) {
                        for (turnedAt in if (browser) listOf(9, 40) else listOf(1, 7, 14, 40)) {
                            val name = "browser $browser, keyed $keyed, $among, two $two, turned at $turnedAt"
                            stage(browser) { Three(keyed, among, two) }.use { s ->
                                var last = s.frames(30)
                                assertEquals(1, last.pieces(), name)
                                val was = last.ends().let { (l, r) -> r - l }
                                for (i in 1..turnedAt + 40) {
                                    on = i <= turnedAt
                                    val now = if (browser) s.settled() else s.frame()
                                    if (now.pieces() != 1) wrong += "$name, frame $i: ${now.pieces()} pieces"
                                    val (l, r) = last.ends()
                                    val (l1, r1) = now.ends()
                                    val word = now.words() - last.words()
                                    if (abs(l1 - l) > MOST || abs(r1 - r) > MOST || abs(word) > MOST) {
                                        wrong += "$name, frame $i: from $l–$r to $l1–$r1, the words by $word"
                                    }
                                    last = now
                                    if (i == 40 && turnedAt == 40) {
                                        val more = now.ends().let { (l, r) -> r - l } - was
                                        val by = MORE - LESS + if (two) 20 else 0
                                        if (abs(more - by) > 3) wrong += "$name: wider by $more, not $by"
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size}:\n" + wrong.take(40).joinToString("\n"))
    }

    @Test
    fun `its words go with it and at the end it is where it is laid out`() {
        stage { Three() }.use { s ->
            var last = s.frames(30)
            val off = last.ends().second - last.words()
            on = true
            var moving = 0
            repeat(30) {
                val now = s.frame()
                assertTrue(abs(now.ends().second - now.words() - off) <= 3, "frame $it: the words leave the body")
                if (now.words() != last.words()) moving++
                last = now
            }
            assertTrue(moving >= 12, "it moved in $moving frames")
            assertEquals(8 + MORE + 4 + 60 + 4 + 10, last.words())
        }
    }

    @Test
    fun `it is pressed where it is laid out from the first frame`() {
        clicks = 0
        stage { Three() }.use { s ->
            s.frames(30)
            on = true
            s.frame()
            s.click(8 + MORE + 4 + 60 + 4 + 15, 84)
            assertEquals(1, clicks)
        }
    }

    @Test
    fun `with nobody changing it is where it is laid out at once`() {
        stage {
            MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Not a body: nothing it is joined to changes.
                    Box(Modifier.size(if (on) 40.dp else 0.dp, 56.dp))
                    Lime("second", width = 60)
                    Lime("third", width = 60) {
                        Box(Modifier.absoluteOffset(10.dp, 18.dp).size(12.dp).background(Color.White))
                    }
                }
            }
        }.use { s ->
            val was = s.frames(30).words()
            on = true
            assertEquals(was + 40, s.frame().words())
        }
    }

    /** The last stands too far from the first for a neck, in its reach and out of it. */
    @Test
    fun `one that is not joined is where it is laid out at once`() {
        for (gap in listOf(20, 40)) {
            stage {
                MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                        Lime("first", width = if (on) 100 else 60)
                        Lime("third", width = 60) {
                            Box(Modifier.absoluteOffset(10.dp, 18.dp).size(12.dp).background(Color.White))
                        }
                    }
                }
            }.use { s ->
                val was = s.frames(30).words()
                on = true
                assertEquals(was + 40, s.frame().words(), "$gap dp apart")
            }
        }
    }

    @Test
    fun `where the gaps change and nobody does it is where it is laid out at once`() {
        stage {
            MutantMorphGroup(Modifier.absoluteOffset(8.dp, 60.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(if (on) 9.dp else 4.dp)) {
                    Lime("first", width = 60)
                    Lime("second", width = 60)
                    Lime("third", width = 60) {
                        Box(Modifier.absoluteOffset(10.dp, 18.dp).size(12.dp).background(Color.White))
                    }
                }
            }
        }.use { s ->
            val was = s.frames(30).words()
            on = true
            assertEquals(was + 10, s.frame().words())
        }
    }

    /** What moves them all in the frame of the change, a scroll or a parent, moves their pictures at once. */
    @Test
    fun `what moves them all is not run after`() {
        stage { Three() }.use { s ->
            val was = s.frames(30).words()
            on = true
            by = 6
            assertTrue(abs(s.frame().words() - (was + 6)) <= 1, "it went from $was")
        }
    }

    @Test
    fun `under reduce motion it is there at once`() {
        stage(reduceMotion = true) { Three() }.use { s ->
            s.frames(30)
            on = true
            assertEquals(8 + MORE + 4 + 60 + 4 + 10, s.frame().words())
        }
    }

    /** Which of the bodies a frame draws first is not the same from run to run, and shows in nothing. */
    @Test
    fun `it is the same picture whichever is drawn first`() {
        for (keyed in listOf(false, true)) {
            val runs =
                List(8) {
                    stage { Three(keyed, two = true) }.use { s ->
                        s.frames(30)
                        List(54) { i ->
                            on = i < 14
                            s.frame()
                        }
                    }
                }
            for (r in runs) for (i in r.indices) assertEquals(0, r[i].differs(runs[0][i]), "frame $i, keyed $keyed")
        }
    }

    /** One over the other: a body that grows down carries the one under it. */
    @Test
    fun `a column goes down as a row goes along`() {
        stage {
            MutantMorphGroup(Modifier.absoluteOffset(8.dp, 8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Lime("first", width = 90, height = if (on) 110 else 50)
                    Lime("second", width = 90, height = 50)
                }
            }
        }.use { s ->
            fun Shown.end() = (0 until MorphStage.TALL).last { y -> lime(24, y) && lime(80, y) }
            var last = s.frames(30).end()
            for (i in 1..80) {
                on = i <= 40
                val now = s.frame()
                assertEquals(1, now.pieces(), "frame $i")
                assertTrue(abs(now.end() - last) <= MOST, "frame $i: from $last to ${now.end()}")
                last = now.end()
            }
        }
    }

    private companion object {
        const val LESS = 60
        const val MORE = 140

        /** The fastest an end goes in a frame of 16 ms, 80 dp over 330 ms, and what a tick of the boil does to it. */
        const val MOST = 14
    }
}
