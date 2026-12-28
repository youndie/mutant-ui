package io.github.youndie.mutant.surface

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import io.github.youndie.mutant.tokens.MutantPalettes
import kotlinx.coroutines.runBlocking
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-233: what a [MutantMorphGroup] has to stand with. The bodies are lime: one piece of it is one body. */
class MorphGroupTest {
    /** Two bodies, the second [gap] dp from the first's end by [move], in a group or not. */
    @Composable
    private fun Pair(
        grouped: Boolean = true,
        spacing: Dp = 16.dp,
        second: BodyState = BodyState.Rest,
        move: Modifier,
    ) {
        val both = @Composable {
            Box(Modifier.fillMaxSize()) {
                Lime("a", Modifier.absoluteOffset(30.dp, 40.dp))
                Lime("b", Modifier.absoluteOffset(120.dp, 40.dp).then(move), state = second)
            }
        }
        if (grouped) MutantMorphGroup(spacing = spacing, content = both) else both()
    }

    /** The picture of two bodies [gap] dp apart under a clock that stands. */
    private fun pair(
        gap: Double,
        grouped: Boolean = true,
        look: MorphLook = MorphLook(),
        spacing: Dp = 16.dp,
        second: BodyState = BodyState.Rest,
    ): Shown =
        MorphStage(look = look) {
            Pair(grouped, spacing, second, Modifier.offset { IntOffset(gap.roundToInt(), 0) })
        }.use { it.frames(2) }

    @Test
    fun `two bodies brought together are one and apart again two`() {
        for (browser in listOf(false, true)) {
            var gap by mutableIntStateOf(40)
            MorphStage(look = MorphLook(browser)) { Pair(move = Modifier.offset { IntOffset(gap, 0) }) }.use { stage ->
                val apart = stage.frames(2)
                assertEquals(2, apart.pieces(), "40 dp apart")
                var joinedFrom = -1
                for (g in 39 downTo 0) {
                    gap = g
                    val pieces = stage.frame().pieces()
                    if (pieces == 1 && joinedFrom < 0) joinedFrom = g
                    if (joinedFrom >= 0) assertEquals(1, pieces, "$g dp apart, one since $joinedFrom")
                }
                assertEquals(15, joinedFrom, "one body from the first gap under the spacing")
                for (g in 1..40) {
                    gap = g
                    // They hold on to 1.6 of it (B-232).
                    assertEquals(if (g < 26) 1 else 2, stage.frame().pieces(), "$g dp apart, on the way back")
                }
                assertEquals(0, stage.frame().differs(apart), "back where it was, the picture is what it was")
            }
        }
    }

    @Test
    fun `apart in a group a body draws what it draws outside one`() {
        val alone = pair(40.0, grouped = false)
        assertEquals(0, pair(40.0).differs(alone))
        // The browser's shader draws the holes under 5 dp that the paths leave out; in a group they are shut in the field,
        // so there it is nearer to the paths than outside one.
        val browser = pair(40.0, look = MorphLook(browser = true)).differs(alone, over = 90)
        assertTrue(browser < BY_SHADER, "$browser px of the browser's")
    }

    /** In the frame a pair joins or parts in, each body is what it is alone but by the neck. */
    @Test
    fun `where a pair is joined nothing changes but the neck`() {
        for (gap in listOf(20, 16, 13, 10, 6)) {
            val joined = pair(gap.toDouble())
            val alone = pair(gap.toDouble(), grouped = false)
            // The same lines, marched from another point: their edges round apart by a few levels in places.
            val left = joined.differs(alone, xs = 0..95, over = 24)
            val right = joined.differs(alone, xs = (120 + gap + 25) until MorphStage.WIDE, over = 24)
            assertEquals(0, left + right, "$gap dp apart: $left and $right px")
            // B-234: the browser's shader, to the line a body alone is held to above.
            val browser = pair(gap.toDouble(), look = MorphLook(browser = true)).differs(joined, over = 90)
            assertTrue(browser < BY_SHADER, "$browser px of the browser's, $gap dp apart")
        }
    }

    @Test
    fun `a pair moved by its layout, an offset or a layer is joined in that very frame`() {
        var by by mutableFloatStateOf(40f)
        val ways =
            mapOf<String, @Composable () -> Modifier>(
                "layout" to { Modifier.absoluteOffset(by.dp) },
                "offset" to { Modifier.offset { IntOffset(by.roundToInt(), 0) } },
                "layer" to { Modifier.graphicsLayer { translationX = by } },
            )
        for ((name, way) in ways) {
            by = 40f
            MorphStage { Pair(move = way()) }.use { stage ->
                assertEquals(2, stage.frames(2).pieces(), name)
                for (gap in listOf(6, 0, 9, 30, 4)) {
                    by = gap.toFloat()
                    assertEquals(0, stage.frame().differs(pair(gap.toDouble())), "$name, $gap dp apart")
                }
            }
        }
    }

    @Test
    fun `a body turned or scaled by a layer stands by itself`() {
        for (layer in listOf(Modifier.graphicsLayer { rotationZ = 2f }, Modifier.graphicsLayer { scaleX = 1.05f })) {
            fun at(grouped: Boolean) =
                MorphStage { Pair(grouped, move = Modifier.offset(6.dp).then(layer)) }.use { it.frames(2) }
            assertEquals(0, at(true).differs(at(false)))
        }
    }

    @Test
    fun `a scroll moves a joined pair as it is and draws nothing again`() {
        val scroll = ScrollState(0)
        MorphStage {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Box(Modifier.height(240.dp)) { Pair(move = Modifier.offset(6.dp)) }
                Box(Modifier.height(600.dp))
            }
        }.use { stage ->
            val before = stage.frames(2)
            assertEquals(1, before.pieces())
            val draws = stage.draws
            runBlocking { scroll.scrollTo(23) }
            val after = stage.frame()
            assertEquals(draws, stage.draws, "bodies drawn again")
            var wrong = 0
            for (y in 0 until 200) for (x in 0 until MorphStage.WIDE) if (after[x, y] != before[x, y + 23]) wrong++
            assertEquals(0, wrong)
        }
    }

    @Test
    fun `a list's bodies join as they come and part as they go`() {
        fun list(state: LazyListState) =
            MorphStage {
                MutantMorphGroup {
                    LazyColumn(
                        Modifier.absoluteOffset(20.dp, 20.dp).size(200.dp, 150.dp),
                        state,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(12) { Lime("row/$it", width = 180, height = 48) }
                    }
                }
            }
        val state = LazyListState()
        list(state).use { stage ->
            stage.frames(2)
            for (at in listOf(0 to 30, 1 to 10, 5 to 0, 6 to 40, 2 to 5, 0 to 0)) {
                runBlocking { state.scrollToItem(at.first, at.second) }
                val shown = stage.frame()
                val fresh = list(LazyListState(at.first, at.second)).use { it.frames(2) }
                assertEquals(0, shown.differs(fresh), "scrolled to $at, against a list opened there")
                assertEquals(1, shown.pieces(1_500), "scrolled to $at")
            }
        }
    }

    @Test
    fun `a clip between two bodies parts them and one round both does not`() {
        fun at(
            grouped: Boolean,
            clip: Modifier,
            round: Modifier = Modifier,
        ) = MorphStage {
            val both = @Composable {
                Box(round) {
                    Box(clip) { Lime("a", Modifier.absoluteOffset(30.dp, 40.dp)) }
                    Lime("b", Modifier.absoluteOffset(126.dp, 40.dp))
                }
            }
            if (grouped) MutantMorphGroup(content = both) else both()
        }.use { it.frames(2) }
        // A box that ends where the first body does, as a list's edge.
        val edge = Modifier.size(122.dp, 200.dp).clipToBounds()
        assertEquals(1, at(true, Modifier.size(122.dp, 200.dp)).pieces(), "no clip")
        assertEquals(0, at(true, edge).differs(at(false, edge)), "a clip round one of them")
        assertEquals(1, at(true, Modifier, Modifier.size(300.dp, 200.dp).clipToBounds()).pieces(), "a clip round both")
    }

    @Test
    fun `bodies off the window tick no more and are joined when they show again`() {
        val scroll = ScrollState(0)
        MorphStage(MutantClock()) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Box(Modifier.height(240.dp)) { Pair(move = Modifier.offset(6.dp)) }
                Box(Modifier.height(2_000.dp))
            }
        }.use { stage ->
            assertEquals(1, stage.frames(40).pieces())
            runBlocking { scroll.scrollTo(1_000) }
            stage.frames(3)
            val draws = stage.draws
            stage.frames(60)
            assertEquals(draws, stage.draws, "draws of bodies off the window")
            // One of the two on the window's edge, the other past the reach under it.
            runBlocking { scroll.scrollTo(0) }
            assertEquals(1, stage.frame().pieces())
        }
    }

    @Test
    fun `a body on the window joins one that is off it as it did when both showed`() {
        val scroll = ScrollState(0)
        MorphStage(MutantClock()) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                MutantMorphGroup {
                    Column(Modifier.padding(start = 20.dp), Arrangement.spacedBy(6.dp)) {
                        Lime("tall/a", width = 120, height = 100)
                        Lime("tall/b", width = 120, height = 160)
                    }
                }
                Box(Modifier.height(2_000.dp))
            }
        }.use { stage ->
            stage.frames(40)
            // The first is 90 px over the window's top and draws no more; the second's top edge is still in reach of it.
            runBlocking { scroll.scrollTo(190) }
            assertEquals(1, stage.frames(30).pieces())
            runBlocking { scroll.scrollTo(60) }
            assertEquals(1, stage.frame().pieces(), "in the frame the first shows again")
        }
    }

    @Test
    fun `a pair taken back from the pool is joined in its first frame`() {
        var shown by mutableStateOf(true)
        MorphStage(look = MorphLook(pool = true)) { if (shown) Pair(move = Modifier.offset(6.dp)) }.use { stage ->
            val before = stage.frames(2)
            shown = false
            assertEquals(0, stage.frames(2).pieces())
            shown = true
            assertEquals(0, stage.frame().differs(before))
        }
    }

    @Test
    fun `a member that comes or goes joins and parts in its frame`() {
        var second by mutableStateOf(false)
        MorphStage {
            MutantMorphGroup {
                Box(Modifier.fillMaxSize()) {
                    Lime("a", Modifier.absoluteOffset(30.dp, 40.dp))
                    if (second) Lime("b", Modifier.absoluteOffset(126.dp, 40.dp))
                }
            }
        }.use { stage ->
            val alone = stage.frames(2)
            second = true
            assertEquals(0, stage.frame().differs(pair(6.0)))
            second = false
            assertEquals(0, stage.frame().differs(alone))
        }
    }

    @Test
    fun `a clock that is held, paused or frozen keeps a pair joined and still`() {
        for (stand in listOf<MutantClock.() -> Unit>({ holds = 1 }, { paused = true })) {
            val clock = MutantClock()
            var gap by mutableIntStateOf(6)
            MorphStage(clock) { Pair(move = Modifier.offset { IntOffset(gap, 0) }) }.use { stage ->
                stage.frames(40)
                clock.stand()
                val stood = stage.frames(3)
                assertEquals(1, stood.pieces())
                assertEquals(0, stage.frames(30).differs(stood), "a still clock, another picture")
                // And it still follows what moves it.
                gap = 40
                assertEquals(2, stage.frame().pieces())
                gap = 6
                assertEquals(1, stage.frame().pieces())
            }
        }
        // Composed under a clock that stands already.
        MorphStage(MutantClock(startMs = 2_000.0).apply { paused = true }) { Pair(move = Modifier.offset(6.dp)) }
            .use { assertEquals(1, it.frames(2).pieces()) }
        MorphStage(look = MorphLook(reduceMotion = true)) { Pair(move = Modifier.offset(6.dp)) }
            .use { assertEquals(1, it.frames(2).pieces()) }
    }

    @Test
    fun `right to left a row is joined as it is left to right`() {
        fun row(direction: LayoutDirection) =
            MorphStage {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    MutantMorphGroup(Modifier.padding(30.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Lime(if (direction == LayoutDirection.Ltr) "a" else "b")
                            Lime(if (direction == LayoutDirection.Ltr) "b" else "a")
                        }
                    }
                }
            }.use { it.frames(2) }
        val ltr = row(LayoutDirection.Ltr)
        val rtl = row(LayoutDirection.Rtl)
        assertEquals(1, ltr.pieces())
        // The other body is drawn first, so what differs is whose end of the neck lies on top; and a level or two in the edge of
        // a highlight, by what it was clipped with.
        assertEquals(0, ltr.differs(rtl, 0..105, over = 2) + ltr.differs(rtl, 145 until MorphStage.WIDE, over = 2))
        assertEquals(1, rtl.pieces())
    }

    @Test
    fun `a group in a group is its own`() {
        fun at(inner: Boolean) =
            MorphStage {
                MutantMorphGroup {
                    Box(Modifier.fillMaxSize()) {
                        Lime("a", Modifier.absoluteOffset(10.dp, 40.dp))
                        val two = @Composable {
                            Box {
                                Lime("b", Modifier.absoluteOffset(106.dp, 40.dp))
                                Lime("c", Modifier.absoluteOffset(202.dp, 40.dp))
                            }
                        }
                        if (inner) MutantMorphGroup(content = two) else two()
                    }
                }
            }.use { it.frames(2) }
        assertEquals(1, at(false).pieces())
        assertEquals(2, at(true).pieces())
    }

    @Test
    fun `a body inside another joins nothing`() {
        fun at(grouped: Boolean) =
            MorphStage {
                val card = @Composable {
                    MutantSurface(MutantBody.Card, "card", Modifier.padding(20.dp).size(260.dp, 140.dp)) {
                        Box(Modifier.fillMaxSize(), Alignment.BottomEnd) { Lime("in") }
                    }
                }
                if (grouped) MutantMorphGroup(content = card) else card()
            }.use { it.frames(2) }
        assertEquals(0, at(true).differs(at(false)))
    }

    @Test
    fun `a body with no slime joins nothing`() {
        for (state in listOf(BodyState.Disabled, BodyState.Success)) {
            assertEquals(0, pair(6.0, second = state).differs(pair(6.0, grouped = false, second = state)), "$state")
        }
        assertEquals(1, pair(6.0, second = BodyState.Error).pieces(), "an error has slime")
    }

    @Test
    fun `a body that loses its slime or gets it back parts and joins in that frame`() {
        var second by mutableStateOf(BodyState.Rest)
        MorphStage { Pair(second = second, move = Modifier.offset(6.dp)) }.use { stage ->
            val joined = stage.frames(2)
            second = BodyState.Success
            assertEquals(0, stage.frame().differs(pair(6.0, second = BodyState.Success)))
            second = BodyState.Rest
            assertEquals(0, stage.frame().differs(joined))
        }
    }

    @Test
    fun `the spacing says how near is near and none is no group`() {
        assertEquals(2, pair(18.0).pieces())
        assertEquals(1, pair(18.0, spacing = 32.dp).pieces())
        assertEquals(0, pair(6.0, spacing = 0.dp).differs(pair(6.0, grouped = false)))
        var spacing by mutableStateOf(16.dp)
        MorphStage { Pair(spacing = spacing, move = Modifier.offset(18.dp)) }.use { stage ->
            stage.frames(2)
            spacing = 32.dp
            assertEquals(0, stage.frames(2).differs(pair(18.0, spacing = 32.dp)), "a spacing changed")
        }
    }

    @Test
    fun `a neck keeps out of the words' clean zone, whichever body is drawn over the other`() {
        val words = @Composable { side: Alignment ->
            Box(Modifier.fillMaxSize(), side) {
                BasicText("Шум", Modifier.padding(horizontal = 6.dp).mutantCleanZone())
            }
        }

        fun at(
            first: Boolean,
            grouped: Boolean,
        ) = MorphStage {
            val both = @Composable {
                Box(Modifier.fillMaxSize()) {
                    Lime("a", Modifier.absoluteOffset(30.dp, 40.dp)) { if (first) words(Alignment.CenterEnd) }
                    Lime("b", Modifier.absoluteOffset(122.dp, 40.dp)) { if (!first) words(Alignment.CenterStart) }
                }
            }
            if (grouped) MutantMorphGroup(content = both) else both()
        }.use { it.frames(2) }
        for ((first, xs) in listOf(true to 88..112, false to 130..154)) {
            val joined = at(first, true)
            assertEquals(1, joined.pieces())
            assertEquals(0, joined.differs(at(first, false), xs = xs, ys = 58..78))
        }
    }

    @Test
    fun `at rest a joined pair is drawn from images, once a tick each`() {
        MorphStage(MutantClock()) { Pair(move = Modifier.offset(6.dp)) }.use { stage ->
            stage.frames(50)
            val draws = stage.draws
            val images = stage.images
            assertEquals(1, stage.frames(125).pieces())
            // Two seconds: sixteen ticks of two bodies.
            assertTrue(stage.draws - draws in 28..34, "${stage.draws - draws} draws")
            assertEquals(stage.draws - draws, stage.images - images, "draws from an image")
        }
    }

    /** Two bodies of two fills, a wide neck between them, moved between two ticks: from images or from paths. */
    @Test
    fun `the image of a joined body is what its paths draw`() {
        fun ticks(
            asImage: Boolean,
            spacing: Dp,
            from: Int,
        ): List<Shown> {
            var gap by mutableIntStateOf(from)
            return MorphStage(MutantClock(), MorphLook(asImage = asImage)) {
                MutantMorphGroup(spacing = spacing) {
                    Box(Modifier.fillMaxSize()) {
                        Lime("a", Modifier.absoluteOffset(30.dp, 60.dp))
                        MutantSurface(
                            MutantBody.Btn,
                            "b",
                            Modifier.absoluteOffset { IntOffset(120 + gap, 60) }.size(90.dp, 56.dp),
                            fill = MutantTheme.colors.magenta,
                        ) {}
                    }
                }
            }.use { stage ->
                stage.frames(50)
                val rest = List(8) { stage.frames(8) }
                gap += 3
                rest + List(4) { stage.frames(1) }
            }
        }
        // The last by a strand alone, whose half goes further out than a body's own image.
        for ((spacing, from) in listOf(16.dp to 6, 64.dp to 6, 64.dp to 58)) {
            val paths = ticks(false, spacing, from)
            for ((i, shown) in ticks(true, spacing, from).withIndex()) {
                val off = shown.differs(paths[i], over = 16)
                assertTrue(off <= 12, "$spacing, picture $i: $off px")
            }
        }
    }

    /**
     * One body of two that are to stand by themselves, in a group of its own: out of one it would show the small holes that a body
     * that may be joined has shut (B-267). Of two that are [grouped] it is one as it is.
     */
    @Composable
    private fun Own(
        grouped: Boolean,
        body: @Composable () -> Unit,
    ) = if (grouped) body() else MutantMorphGroup(content = body)

    /** B-235: a body of [state] beside another, [gap] dp apart, in one group or in two; its frames after it has [then] turned. */
    private fun beside(
        grouped: Boolean,
        state: BodyState,
        then: BodyState = state,
        from: Int = 14,
        gap: Int = 14,
        frames: Int = 40,
    ): List<Shown> {
        var now by mutableStateOf(state)
        var at by mutableIntStateOf(from)
        return MorphStage(MutantClock()) {
            val both = @Composable {
                Box(Modifier.fillMaxSize()) {
                    Own(grouped) { Lime("a", Modifier.absoluteOffset(30.dp, 40.dp)) }
                    Own(grouped) {
                        Lime(
                            "b",
                            Modifier.absoluteOffset(120.dp, 40.dp).then(Modifier.offset { IntOffset(at, 0) }),
                            state = now,
                        )
                    }
                }
            }
            if (grouped) MutantMorphGroup(content = both) else both()
        }.use { stage ->
            stage.frames(30)
            now = then
            at = gap
            List(frames) { stage.frames(1) }
        }
    }

    @Test
    fun `an error joins and its red is nowhere but where it is alone`() {
        fun Shown.red(o: Int) = (px[o] shr 16 and 255) > 120 && (px[o] shr 8 and 255) < 90 && (px[o] and 255) < 90
        val grouped = beside(true, BodyState.Error, from = 24)
        val alone = beside(false, BodyState.Error, from = 24)
        assertEquals(1, grouped.last().pieces())
        for ((i, shown) in grouped.withIndex()) {
            assertEquals(
                0,
                shown.px.indices.count { shown.red(it) && !alone[i].red(it) },
                "red of the join's own, frame $i",
            )
        }
        assertTrue(
            grouped
                .last()
                .px.indices
                .count { grouped.last().red(it) } > 200,
        )
    }

    @Test
    fun `a neighbour that loses its slime leaves the strand's other half to draw back in time`() {
        for (state in listOf(BodyState.Disabled, BodyState.Success)) {
            val grouped = beside(true, BodyState.Rest, state)
            val alone = beside(false, BodyState.Rest, state)
            // What it has itself is at once what it has alone.
            for (i in 0 until 40) assertEquals(0, grouped[i].differs(alone[i], xs = 150..230), "$state, frame $i")
            val tails = (0 until 40).map { grouped[it].differs(alone[it], xs = 100..127, over = 24) }
            assertTrue(tails[0] > 20, "$state: gone in one frame, $tails")
            assertEquals(0, tails.drop(16).sum(), "$state: drawn back in 240 ms, $tails")
        }
    }

    @Test
    fun `a body's heat and its shadow stay off its neighbour`() {
        fun at(
            heat: Double?,
            shadow: Color?,
        ) = MorphStage {
            MutantMorphGroup {
                Box(Modifier.fillMaxSize()) {
                    Lime("b", Modifier.absoluteOffset(126.dp, 40.dp))
                    MutantSurface(
                        MutantBody.Btn,
                        "a",
                        Modifier.absoluteOffset(30.dp, 40.dp).size(90.dp, 56.dp),
                        fill = MutantTheme.colors.primary,
                        heat = heat,
                        shadow = shadow,
                    ) {}
                }
            }
        }.use { it.frames(2) }
        val cool = at(null, null)
        val hot = at(1.0, null)
        val amber = hot[60, 80]
        assertTrue(amber != cool[60, 80], "the pressed body is hot")
        assertEquals(
            0,
            (130..225).sumOf { x -> (20..120).count { y -> hot[x, y] == amber } },
            "and its neighbour is not",
        )
        val cast = at(null, Color.Magenta)
        assertTrue(cast.differs(cool, xs = 30..110) > 100, "a shadow under its own body")
        assertEquals(0, cast.differs(cool, xs = 128..225, ys = 44..90), "none on the one beside it")
    }

    @Test
    fun `no body shows its neighbour's fill`() {
        fun at(
            first: Color?,
            second: Color?,
            gap: Int,
        ) = MorphStage {
            MutantMorphGroup {
                Box(Modifier.fillMaxSize()) {
                    for ((name, x, fill) in listOf(Triple("a", 30, first), Triple("b", 120 + gap, second))) {
                        MutantSurface(
                            MutantBody.Btn,
                            name,
                            Modifier.absoluteOffset(x.dp, 40.dp).size(90.dp, 56.dp),
                            fill = fill ?: MutantTheme.colors.primary,
                        ) {}
                    }
                }
            }
        }.use { it.frames(2) }
        // Short of the seam's place by 6 dp: its wave is 1.6, and the bodies' own edges are uneven.
        for (gap in listOf(3, 6, 9)) {
            val lime = at(null, null, gap)
            val seam = 120 + gap / 2
            val second = lime.differs(at(null, Color.Magenta, gap), xs = 0..seam - 6)
            assertEquals(0, second, "the later one's on the earlier, $gap dp apart")
            val first = lime.differs(at(Color.Magenta, null, gap), xs = seam + 6 until MorphStage.WIDE)
            assertEquals(0, first, "the earlier one's on the later, $gap dp apart")
        }
        // By the later one's top corner, where its highlight is: the wave alone is 4 px here, a highlight over it 15.
        val corner = at(null, null, 3).differs(at(null, Color.Magenta, 3), xs = 0..119, ys = 20..64)
        assertTrue(corner <= 8, "its highlight on the earlier: $corner px")
    }

    @Test
    fun `a neck is inked as thick as the thinner of its two`() {
        fun ink(second: MutantBody): Double {
            val shown =
                MorphStage {
                    MutantTheme(MutantPalettes.Kopiya) {
                        Box(Modifier.fillMaxSize().background(MutantTheme.colors.background)) {
                            MutantMorphGroup(spacing = 32.dp) {
                                Lime("a", Modifier.absoluteOffset(30.dp, 40.dp))
                                MutantSurface(
                                    second,
                                    "b",
                                    Modifier.absoluteOffset(144.dp, 40.dp).size(90.dp, 56.dp),
                                    fill = MutantTheme.colors.primary,
                                ) {}
                            }
                        }
                    }
                }.use { it.frames(2) }

            // The strand's upper line where it lies level: its ink added up over a column, and the least of the columns.
            fun lime(
                x: Int,
                y: Int,
            ) = (shown[x, y] shr 8 and 255) > 200 && (shown[x, y] and 255) < 120
            return (129..131).minOf { x ->
                val top = (20..110).first { y -> lime(x, y) }
                (top - 6..top).sumOf { y -> 1 - min(1.0, (shown[x, y] shr 8 and 255) / 230.0) }
            }
        }
        val same = ink(MutantBody.Btn)
        val thinner = ink(MutantBody.Box)
        assertTrue(same in 2.6..3.4, "3 dp between two buttons: $same")
        assertTrue(thinner in 1.6..2.4, "2 dp beside a checkbox: $thinner")
    }

    @Test
    fun `a body put in later is drawn where the layout has it`() {
        for (direction in LayoutDirection.entries) {
            var shown by mutableStateOf(listOf("b"))

            fun row(of: () -> List<String>) =
                MorphStage {
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        MutantMorphGroup(Modifier.padding(30.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (name in of()) key(name) { Lime(name) }
                            }
                        }
                    }
                }
            for (later in listOf("a", "c")) {
                shown = listOf("b")
                val both = if (later == "a") listOf("a", "b") else listOf("b", "c")
                val grown =
                    row { shown }.use { stage ->
                        stage.frames(2)
                        shown = both
                        stage.frames(3)
                    }
                assertEquals(0, grown.differs(row { both }.use { it.frames(3) }), "$later put in, $direction")
            }
        }
    }

    @Test
    fun `a pressed body pulls its neighbour's side along`() {
        var heat by mutableStateOf<Double?>(null)
        MorphStage(MutantClock(), MorphLook()) {
            MutantMorphGroup {
                Box(Modifier.fillMaxSize()) {
                    MutantSurface(
                        MutantBody.Btn,
                        "a",
                        Modifier.absoluteOffset(30.dp, 40.dp).size(90.dp, 56.dp),
                        fill = MutantTheme.colors.magenta,
                        heat = heat,
                    ) {}
                    Lime("b", Modifier.absoluteOffset(126.dp, 40.dp))
                }
            }
        }.use { stage ->
            stage.frames(40)
            heat = 1.0
            // The ground never shows between two bodies whose edges are drawn from the same frames.
            repeat(40) {
                val shown = stage.frames(1)
                val ground = shown[2, 2]
                assertEquals(0, (60..75).count { y -> (112..134).any { x -> shown[x, y] == ground } }, "frame $it")
            }
        }
    }

    @Test
    fun `the keyframe loss drags a pair as one body`() {
        fun at(
            grouped: Boolean,
            step: Double,
        ) = MorphStage {
            KeyframeLossBody(Modifier.fillMaxSize(), MutantTheme.colors.page, frozenAt = step, {
                Pair(grouped, move = Modifier.offset(6.dp))
            })
        }.use { it.frames(8) }
        for (step in listOf(.0, .2, .4)) {
            assertEquals(2, at(false, step).pieces(), "no group, at $step of the loss")
            assertEquals(1, at(true, step).pieces(), "at $step of the loss")
        }
    }

    @Test
    fun `a body tuning in or sliding stands by itself until it is home`() {
        fun tuneIn(grouped: Boolean): List<Shown> {
            var tuned by mutableStateOf(false)
            return MorphStage(MutantClock()) {
                val both = @Composable {
                    Box(Modifier.fillMaxSize()) {
                        Lime("a", Modifier.absoluteOffset(30.dp, 40.dp))
                        // In a box wider than the body, so that it does not bud from the other (B-237).
                        MutantAppear(tuned, Modifier.absoluteOffset(126.dp, 40.dp).size(140.dp, 56.dp)) {
                            Box { Lime("b") }
                        }
                    }
                }
                if (grouped) MutantMorphGroup(content = both) else both()
            }.use { stage ->
                stage.frames(40)
                tuned = true
                val coming = List(10) { stage.frames(1) }
                val home = stage.frames(40)
                tuned = false
                coming + home + stage.frames(30)
            }
        }
        val grouped = tuneIn(true)
        val alone = tuneIn(false)
        // Under its mosaics, 214 ms, the body is not there to be joined.
        for (i in 0 until 10) assertEquals(0, grouped[i].differs(alone[i]), "frame $i of its tune-in")
        assertEquals(1, grouped[10].pieces(), "home")
        assertEquals(0, grouped[11].differs(alone[11]), "gone")
    }

    @Test
    fun `a body sliding in its own slot stands by itself until it is home`() {
        fun slides(grouped: Boolean): List<Shown> {
            var slide by mutableStateOf(SlideRequest(0, 0.0))
            return MorphStage(MutantClock()) {
                val both = @Composable {
                    Box(Modifier.fillMaxSize()) {
                        Own(grouped) { Lime("a", Modifier.absoluteOffset(30.dp, 40.dp)) }
                        Own(grouped) {
                            MutantSurface(
                                MutantBody.Btn,
                                "b",
                                Modifier.absoluteOffset(126.dp, 40.dp).size(90.dp, 56.dp),
                                fill = MutantTheme.colors.primary,
                                slide = slide,
                            ) {}
                        }
                    }
                }
                if (grouped) MutantMorphGroup(content = both) else both()
            }.use { stage ->
                stage.frames(40)
                slide = SlideRequest(1, 80.0)
                List(19) { stage.frames(1) } + stage.frames(40)
            }
        }
        val grouped = slides(true)
        val alone = slides(false)
        // The slide takes 330 ms, twenty frames.
        for (i in 0 until 19) {
            // The neighbour's half of the strand takes 240 ms to draw back (B-235); the body itself has none at once.
            val xs = if (i < 16) 140 until MorphStage.WIDE else 0 until MorphStage.WIDE
            assertEquals(0, grouped[i].differs(alone[i], over = 24, xs = xs), "frame $i on its way")
        }
        assertEquals(1, grouped.last().pieces(), "home")
    }

    /** B-232: a pair under a clock that runs, moved to [to] dp; each frame after that, and the last after half a second. */
    private fun moved(
        from: Int,
        to: Int,
        look: MorphLook = MorphLook(),
        clock: MutantClock = MutantClock(),
    ): List<Shown> {
        var gap by mutableIntStateOf(from)
        return MorphStage(clock, look) { Pair(move = Modifier.offset { IntOffset(gap, 0) }) }.use { stage ->
            stage.frames(30)
            gap = to
            List(16) { stage.frame() } + stage.frames(30)
        }
    }

    /** B-234: by the shader too, whose strand is a hair's breadth another: so held to the paths' frames and not to a count of pieces. */
    @Test
    fun `in the browser it is what the paths draw on every frame of it`() {
        for ((from, to) in listOf(20 to 15, 14 to 26)) {
            val paths = moved(from, to)
            val shader = moved(from, to, MorphLook(browser = true))
            // The way between the two and 6 dp into each: what stands beside it is held above.
            val off = paths.zip(shader) { a, b -> b.differs(a, xs = 114..126 + to, over = 90) }
            assertTrue(off.all { it < BY_SHADER }, "$from to $to dp apart: $off px")
            // Catching, on every frame of its way out of the bodies; torn, it has snapped before that.
            val ways = shader.subList(1, 10).zipWithNext { a, b -> b.differs(a) }
            assertTrue(to > from || ways.all { it > 0 }, "a frame that stood: $ways")
        }
        assertEquals(2, moved(90, 10, MorphLook(browser = true))[1].pieces(), "it came from far")
    }

    @Test
    fun `under a running clock a pair catches and tears in time`() {
        val caught = moved(20, 15).map { it.pieces() }
        assertEquals(listOf(2, 2), caught.take(2), "a catch starts from nothing")
        assertEquals(1, caught[12], "200 ms on")
        assertEquals(1, caught.zipWithNext().count { (a, b) -> a != b }, "once: $caught")
        // From out of each other's reach in one frame it is no other.
        assertEquals(2, moved(90, 10)[1].pieces(), "it came from far")
        // On every frame of its way out of the bodies, not on their ticks.
        val ways = moved(20, 15).subList(1, 10).zipWithNext { a, b -> b.differs(a) }
        assertTrue(ways.all { it > 0 }, "a frame that stood: $ways")
        val torn = moved(14, 26).map { it.pieces() }
        assertEquals(1, torn[0], "a tear starts from the strand")
        assertEquals(2, torn[8], "it has snapped")
        assertEquals(1, torn.zipWithNext().count { (a, b) -> a != b }, "once: $torn")
    }

    @Test
    fun `a pair torn out of each other's reach draws back all the same and then draws no more`() {
        var gap by mutableIntStateOf(6)
        MorphStage(MutantClock()) { Pair(move = Modifier.offset { IntOffset(gap, 0) }) }.use { stage ->
            stage.frames(30)
            gap = 90
            val first = stage.frame()

            // The strand's half still stands off the first body, whose slot ends at 120.
            fun Shown.tail() = (124..132).count { x -> (40..96).any { y -> this[x, y] != this[2, 2] } }
            assertTrue(first.tail() >= 8, "${first.tail()} columns of the strand")
            gap = 96
            assertTrue(stage.frame().tail() >= 8, "and as the finger goes on")
            val done = stage.frames(20)
            assertEquals(0, (127..200).count { x -> (40..96).any { y -> done[x, y] != done[2, 2] } }, "drawn back")
            val draws = stage.draws
            stage.frames(50)
            assertTrue(
                stage.draws - draws in 10..16,
                "${stage.draws - draws} draws in 800 ms, a tick of two bodies each 125",
            )
        }
    }

    /** B-255: past its own size and 64 dp a body moved by its offsets was taken for one off the screen, and stood still. */
    @Test
    fun `a pair torn by a drag of 300 dp has no strand left and goes on living`() {
        fun torn(grouped: Boolean): kotlin.Pair<List<Shown>, Int> {
            var by by mutableIntStateOf(6)
            // Half a pixel a dp, for the stage to be wide enough.
            return MorphStage(MutantClock()) {
                CompositionLocalProvider(LocalDensity provides Density(.5f)) {
                    Pair(grouped, move = Modifier.offset { IntOffset(by.dp.roundToPx(), 0) })
                }
            }.use { stage ->
                stage.frames(30)
                for (at in 36..306 step 30) {
                    by = at
                    stage.frame()
                }
                val shown = List(2) { stage.frames(20) }
                val draws = stage.draws
                stage.frames(50)
                shown to stage.draws - draws
            }
        }
        val (group, draws) = torn(grouped = true)
        val (alone, ownDraws) = torn(grouped = false)
        for (i in group.indices) {
            assertEquals(
                0,
                group[i].differs(alone[i], over = 24),
                "${(i + 1) * 320} ms after the drag",
            )
        }
        assertTrue(
            draws >= 10 && ownDraws >= 10,
            "$draws draws in 800 ms, $ownDraws outside a group, a tick of two bodies each 125",
        )
    }

    @Test
    fun `bodies laid out near each other are joined from their first frame and do not catch`() {
        var shown by mutableStateOf(false)
        MorphStage(MutantClock()) { if (shown) Pair(move = Modifier.offset(10.dp)) }.use { stage ->
            stage.frames(5)
            shown = true
            val first = (0 until 4).map { stage.frame() }.first { it.pieces() > 0 }
            assertEquals(1, first.pieces())
        }
    }

    @Test
    fun `under reduce motion or a clock that stands a pair joins and parts at once`() {
        val looks =
            listOf(
                MorphLook(reduceMotion = true) to MutantClock(),
                MorphLook() to MutantClock(startMs = 2_000.0).apply { paused = true },
                MorphLook() to MutantClock(startMs = 2_000.0).apply { holds = 1 },
            )
        for ((look, clock) in looks) {
            assertEquals(1, moved(20, 15, look, clock)[0].pieces())
            assertEquals(2, moved(14, 26, look, clock)[0].pieces())
        }
        // The pause lands a neck on its way.
        val clock = MutantClock()
        var gap by mutableIntStateOf(20)
        MorphStage(clock) { Pair(move = Modifier.offset { IntOffset(gap, 0) }) }.use { stage ->
            stage.frames(30)
            gap = 15
            stage.frames(2)
            clock.paused = true
            assertEquals(1, stage.frames(2).pieces())
        }
    }

    @Test
    fun `a body that gets its slime back catches from nothing`() {
        var second by mutableStateOf(BodyState.Success)
        MorphStage(MutantClock()) { Pair(second = second, move = Modifier.offset(12.dp)) }.use { stage ->
            stage.frames(30)
            second = BodyState.Rest
            assertEquals(2, stage.frames(2).pieces())
            assertEquals(1, stage.frames(20).pieces())
        }
    }

    @Test
    fun `a neck caught is drawn from images again`() {
        var gap by mutableIntStateOf(30)
        MorphStage(MutantClock()) { Pair(move = Modifier.offset { IntOffset(gap, 0) }) }.use { stage ->
            stage.frames(30)
            gap = 14
            stage.frames(40)
            val draws = stage.draws
            val images = stage.images
            assertEquals(1, stage.frames(60).pieces())
            assertTrue(stage.draws - draws in 12..18, "${stage.draws - draws} draws")
            assertEquals(stage.draws - draws, stage.images - images, "draws from an image")
        }
    }

    /** A list of rows in a group: a scroll's frame finds every row's neighbours anew, and is to cost next to nothing. */
    @Test
    fun `finding who stands beside whom draws no more than the bodies that moved`() {
        var by by mutableIntStateOf(0)
        MorphStage {
            MutantMorphGroup {
                Column(Modifier.fillMaxSize()) {
                    for (i in 0 until 8) {
                        val m = if (i == 0) Modifier.offset { IntOffset(by, 0) } else Modifier
                        Lime("row/$i", m, width = 100, height = 26)
                    }
                }
            }
        }.use { stage ->
            stage.frames(2)
            val draws = stage.draws
            by = 5
            stage.frame()
            // The one that moved and the two it is felt by, over 26 dp and the drips' reach.
            assertTrue(stage.draws - draws in 2..4, "${stage.draws - draws} bodies drawn again")
        }
    }
}

/** So many pixels of a picture of [MorphStage] may differ by more than 90 levels between the shader and the paths. */
private const val BY_SHADER = 10
