package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.tokens.MutantBody
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-237: in a group a body that comes buds from its neighbour, and one that goes returns into it. */
class MorphBudTest {
    private var on by mutableStateOf(false)
    private var clicks = 0

    /** A 56 dp body in the middle, one of [Place]s round it, each with a white square for its words. */
    private class Place(
        val x: Int,
        val y: Int,
        val w: Int = 48,
        val state: BodyState = BodyState.Rest,
    ) {
        /** Its words' middle. */
        val wordsX = x + w / 2
        val wordsY = y + SMALL / 2
    }

    @Composable
    private fun Split(
        places: List<Place>,
        from: Any? = "one",
        first: @Composable () -> Unit = { Lime("one", Modifier.absoluteOffset(130.dp, 90.dp), ONE, ONE) },
    ) = Box(Modifier.fillMaxSize()) {
        MutantMorphKey("one") { first() }
        for ((i, p) in places.withIndex()) {
            MutantAppear(on, Modifier.absoluteOffset(p.x.dp, p.y.dp), from) {
                Lime("bud$i", Modifier.clickable { clicks++ }, p.w, SMALL, p.state) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .absoluteOffset((p.w / 2 - 6).dp, (SMALL / 2 - 6).dp)
                                .size(12.dp)
                                .mutantCleanZone()
                                .background(Color.White),
                        )
                    }
                }
            }
        }
    }

    private fun stage(
        places: List<Place>,
        look: MorphLook = MorphLook(),
        from: Any? = "one",
        grouped: Boolean = true,
    ): MorphStage {
        on = false
        return MorphStage(MutantClock(startMs = 5_000.0), look) {
            if (grouped) MutantMorphGroup { Split(places, from) } else Split(places, from)
        }
    }

    /** Whether its words are there, whole: no highlight is as large. */
    private fun Shown.words(p: Place) =
        listOf(-5, 0, 4).all { x ->
            listOf(-5, 0, 4).all { y -> this[p.wordsX + x, p.wordsY + y] and 0xffffff == 0xffffff }
        }

    private fun limeAt(argb: Int) = (argb shr 8 and 255).let { it > 200 && it > 3 * (argb and 255) }

    /** The rightmost lime in the rows of [p]. */
    private fun Shown.right(p: Place): Int =
        (MorphStage.WIDE - 1 downTo 0).first { x -> (p.y..p.y + SMALL).any { limeAt(this[x, it]) } }

    @Test
    fun `one body splits into four and takes them back`() {
        for (browser in listOf(false, true)) {
            val alone = stage(emptyList(), MorphLook(browser)).use { s -> List(FRAMES) { s.settled() } }
            stage(FOUR, MorphLook(browser)).use { s ->
                var pieces = 1
                val film =
                    List(FRAMES) {
                        if (it == START) on = true
                        if (it == BACK) on = false
                        s.settled()
                    }
                // Nothing is to be seen of it as it sets out: it starts well inside.
                assertEquals(0, film[START].differs(alone[START]), "the first frame, browser $browser")
                // A strand as thin as a pixel is lost for a frame between two columns: torn is what stays so for two.
                val counts = film.map { it.pieces() }.zipWithNext { a, b -> minOf(a, b) }
                for (i in START until BACK) {
                    val now = counts[i]
                    assertTrue(now in pieces..pieces + 1, "frame $i: $pieces pieces, then $now")
                    pieces = now
                }
                // Two are beside it, within the spacing, and stay; two are further and tear off.
                assertEquals(3, pieces, "all home")
                for (i in BACK until counts.size) {
                    val now = counts[i]
                    assertTrue(now <= pieces, "frame $i, on the way back: $pieces pieces, then $now")
                    pieces = now
                }
                assertEquals(0, film.last().differs(alone.last()), "all back, it is what it was, browser $browser")
            }
        }
    }

    @Test
    fun `its words come once it is home and all of a cascade by 500 ms`() {
        val places = List(8) { i -> Place(8 + i % 6 * 52, if (i < 6) 10 else 180) }
        stage(places).use { s ->
            s.frames(8)
            on = true
            val home = IntArray(places.size) { -1 }
            for (f in 0..40) {
                val now = s.frame()
                for ((i, p) in places.withIndex()) if (home[i] < 0 && now.words(p)) home[i] = f
            }
            val ms = home.map { it * 16 }
            assertTrue(ms.first() in 320..352, "the first is home after its 330 ms: $ms")
            for (i in 1..3) assertTrue(ms[i] - ms[i - 1] in 32..48, "40 ms apart: $ms")
            assertTrue(ms.max() <= 512, "the last by 500 ms: $ms")
        }
    }

    /** B-259: the browser builds the four in any order, and the first built was the first to go. */
    @Test
    fun `in the browser too they set out in the order they are laid out`() {
        repeat(4) { visit ->
            // As on a first visit: nothing of them is kept, each is to be built.
            BodyPool.clear()
            stage(FOUR, MorphLook(browser = true)).use { s ->
                repeat(8) { s.settled() }
                on = true
                val film = List(40) { s.settled() }
                val home = FOUR.map { p -> film.indexOfFirst { it.words(p) } * 16 }
                assertTrue(home.first() > 0, "visit $visit: the first comes home: $home")
                for ((a, b) in home.zipWithNext()) assertTrue(b - a in 32..48, "visit $visit, 40 ms apart: $home")
            }
        }
    }

    /** Compose tells of bodies as deep as each other in the order of their hashes, another in every run (B-271). */
    @Test
    fun `they set out in the order they stand in the composition, in whatever order they are placed`() {
        repeat(6) { visit ->
            on = false
            MorphStage(MutantClock(startMs = 5_000.0)) {
                MutantMorphGroup {
                    Layout({
                        MutantMorphKey("one") { Lime("one", width = ONE, height = ONE) }
                        for (i in 0..2) Box(Modifier.size(SMALL.dp)) { Bud(i) }
                    }) { all, c ->
                        val p = all.map { it.measure(c.copy(minWidth = 0, minHeight = 0)) }
                        layout(c.maxWidth, c.maxHeight) {
                            p[0].place(130, 180)
                            for (i in 3 downTo 1) p[i].place(130 + (ONE - SMALL) / 2, 180 - 58 * i)
                        }
                    }
                }
            }.use { s ->
                s.frames(8)
                on = true
                val film = List(40) { s.settled() }
                val home =
                    (1..3).map { i ->
                        film.indexOfFirst { it[158, 180 - 58 * i + SMALL / 2] and 0xffffff == 0xffffff } * 16
                    }
                assertTrue(home.first() > 0, "visit $visit: the first comes home: $home")
                for ((a, b) in home.zipWithNext()) assertTrue(b - a in 32..48, "visit $visit, 40 ms apart: $home")
            }
        }
    }

    @Composable
    private fun Bud(i: Int) =
        MutantAppear(on, from = "one") {
            Lime("bud$i", width = SMALL, height = SMALL) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .absoluteOffset(16.dp, 16.dp)
                            .size(12.dp)
                            .mutantCleanZone()
                            .background(Color.White),
                    )
                }
            }
        }

    @Test
    fun `turned back at any moment it goes on from where it is`() {
        val p = Place(250, 96)
        for (turn in listOf(3, 9, 15)) {
            stage(listOf(p)).use { s ->
                s.frames(8)
                on = true
                val out = List(turn) { s.frame().right(p) }
                on = false
                val back = List(6) { s.frame().right(p) }
                on = true
                val again = List(30) { s.frame().right(p) }
                val all = out + back + again
                for ((a, b) in all.zipWithNext()) assertTrue(abs(b - a) <= STEP, "turned at $turn, $a then $b: $all")
                assertTrue(back.last() < out.last() || turn == 3, "it goes back: $all")
                assertTrue(again.last() >= p.x + p.w - 2, "and comes home: $all")
            }
        }
    }

    @Test
    fun `within the spacing it stays joined and further off it tears`() {
        for ((gap, pieces) in listOf(8 to 1, 14 to 1, 40 to 2, 70 to 2)) {
            stage(listOf(Place(186 + gap, 94))).use { s ->
                s.frames(8)
                on = true
                assertEquals(pieces, s.frames(50).pieces(), "$gap dp off")
            }
        }
    }

    /** What comes with [places] in a group, [n] frames of it, is what it is in none. */
    private fun tunes(
        what: String,
        place: Place,
        from: Any?,
        n: Int = 13,
    ) {
        fun film(grouped: Boolean) =
            stage(listOf(place), from = from, grouped = grouped).use { s ->
                s.frames(8)
                on = true
                List(n) { s.frame() }
            }
        val without = film(false)
        for ((i, f) in film(true).withIndex()) assertEquals(0, f.differs(without[i]), "$what, frame $i")
    }

    @Test
    fun `with no neighbour in reach it tunes in`() {
        tunes("30 dp off", Place(216, 94), from = null)
        tunes("a name nobody has", Place(200, 94), from = "none")
        tunes("over its neighbour", Place(150, 94), from = "one")
        // Its first picture is a mosaic: that of the slot.
        tunes("without slime", Place(200, 94, state = BodyState.Disabled), from = "one")
    }

    @Test
    fun `the nearest in reach is taken where none is named`() {
        val p = Place(200, 94)
        stage(listOf(p), from = null).use { s ->
            s.frames(8)
            on = true
            val first = s.frame()
            assertTrue(!limeAt(first[p.x + 30, p.y + 8]), "no mosaic in its place")
            assertTrue(s.frames(12).right(p) in 200..246, "it is on its way")
        }
    }

    /** B-256: it joins its neighbours on its way, but it does not stand still for another to come out of. */
    @Test
    fun `beside one that becomes another it tunes in`() {
        val p = Place(200, 94)
        on = false
        var next by mutableStateOf(false)
        MorphStage(MutantClock(startMs = 5_000.0)) {
            MutantMorphGroup {
                Split(listOf(p)) {
                    val at = Modifier.absoluteOffset(130.dp, 90.dp)
                    if (next) Lime("next", at, ONE, ONE) else Lime("one", at, ONE, ONE)
                }
            }
        }.use { s ->
            s.frames(8)
            next = true
            s.frames(5)
            on = true
            val first = s.frame()
            // Out of its neighbour it would show nothing at its far side yet; a mosaic fills the slot.
            val far =
                (p.x + 30 until p.x + 48).sumOf { x -> (p.y until p.y + SMALL).count { first[x, it] != first[2, 2] } }
            assertTrue(far > 18 * SMALL / 2, "$far px of a mosaic at its far side")
        }
    }

    @Test
    fun `composed together with its neighbour it does not bud`() {
        fun film(grouped: Boolean): List<Shown> {
            on = true
            return MorphStage(MutantClock(startMs = 5_000.0)) {
                val p = listOf(Place(200, 94))
                if (grouped) MutantMorphGroup { Split(p) } else Split(p)
            }.use { s -> List(10) { s.frame() } }
        }
        val without = film(false)
        for ((i, f) in film(true).withIndex()) assertEquals(0, f.differs(without[i]), "frame $i")
    }

    @Test
    fun `under reduce motion it is there at once and gone at once`() {
        val p = Place(200, 94)
        stage(listOf(p), MorphLook(reduceMotion = true)).use { s ->
            s.frames(8)
            on = true
            assertTrue(s.frame().words(p))
            on = false
            assertTrue(s.frame().right(p) < p.x + 8)
        }
    }

    /** Up and to the left of its neighbour, where a row would have it drawn before that one. */
    @Test
    fun `the seam stays where it is as the body comes home`() {
        MorphStage(MutantClock(startMs = 5_000.0)) {
            MutantMorphGroup {
                Box(Modifier.fillMaxSize()) {
                    Lime("one", Modifier.absoluteOffset(130.dp, 90.dp), ONE, ONE)
                    MutantAppear(on, Modifier.absoluteOffset(76.dp, 96.dp)) {
                        MutantSurface(MutantBody.Btn, "red", Modifier.size(48.dp, 44.dp), fill = Color.Red) {}
                    }
                }
            }
        }.use { s ->
            s.frames(8)
            on = true
            val film = List(30) { s.frame() }
            val moved = film.zipWithNext { a, b -> b.differs(a, xs = 118..138, ys = 100..136, over = 60) }
            // From the 19th frame on it stands but for its last dp: a tick of the boil moves 50 px of the seam, a leap of it 170.
            assertTrue(moved.drop(18).max() < 100, "$moved")
        }
    }

    @Test
    fun `a pause on its way ends the way`() {
        val p = Place(200, 94)
        stage(listOf(p)).use { s ->
            s.frames(8)
            on = true
            s.frames(6)
            s.clock.paused = true
            assertTrue(s.frame().words(p), "paused")
            s.clock.paused = false
            for (i in 0 until 6) assertTrue(s.frame().words(p), "frame $i after it")
            on = false
            s.frames(6)
            s.clock.paused = true
            assertTrue(s.frame().right(p) < p.x + 8, "paused as it goes")
            s.clock.paused = false
            assertTrue(s.frame().right(p) < p.x + 8, "after it")
        }
    }

    @Test
    fun `it takes a press once it is home`() {
        val p = Place(250, 96)
        stage(listOf(p)).use { s ->
            s.frames(8)
            on = true
            s.frames(6)
            s.click(p.wordsX, p.wordsY)
            s.frames(3)
            assertEquals(0, clicks, "on its way")
            s.frames(20)
            s.click(p.wordsX, p.wordsY)
            s.frames(3)
            assertEquals(1, clicks, "home")
            on = false
            s.frames(3)
            s.click(p.wordsX, p.wordsY)
            s.frames(3)
            assertEquals(1, clicks, "going")
        }
    }

    @Test
    fun `taken out of the composition it is gone in one frame`() {
        val p = Place(250, 96)
        var there by mutableStateOf(true)
        on = false
        MorphStage(MutantClock(startMs = 5_000.0)) {
            MutantMorphGroup { Split(if (there) listOf(p) else emptyList()) }
        }.use { s ->
            s.frames(8)
            on = true
            s.frames(30)
            there = false
            assertTrue(s.frame().right(p) < p.x)
        }
    }

    /** A body on its way is drawn from its neighbour's edge on: what is of the neighbour stands under it untouched. */
    @Test
    fun `it never covers the neighbour it comes out of`() {
        val p = Place(250, 96)
        val alone = stage(emptyList()).use { s -> List(40) { s.frame() } }
        stage(listOf(p)).use { s ->
            for (i in 0 until 40) {
                if (i == 8) on = true
                val inside = s.frame().differs(alone[i], xs = 138..172, ys = 98..138, over = 8)
                assertEquals(0, inside, "frame $i")
            }
        }
    }

    private companion object {
        const val ONE = 56
        const val SMALL = 44

        val FOUR = listOf(Place(200, 96), Place(60, 30), Place(134, 160), Place(210, 20, w = 100))

        const val START = 10
        const val BACK = 55
        const val FRAMES = 110

        /** The furthest an edge goes in 16 ms, px: 2 × 125 dp / 330 ms, and the boil. */
        const val STEP = 15
    }
}
