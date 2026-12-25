package io.github.youndie.mutant.continuity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantPullToRefresh
import io.github.youndie.mutant.components.tongueSize
import io.github.youndie.mutant.tokens.MutantPalettes
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-261: between two ticks too a pulled tongue is stretched, not scaled: from 40 dp of gap on its outline is as wide as it is
 * when it stands, by paths and as the browser draws, on time or late, and its drips are as long as at the tick. The outline is
 * read where it is thinnest under the tongue: a slope or a drip's side makes a column of it longer, a scale makes every one.
 */
class PullOutlineTest {
    @Test
    fun `its outline keeps its width between ticks`() {
        val wrong = ArrayList<String>()
        var read = 0
        for (n in 0 until KEYS) {
            for (hz in listOf(60, 120)) {
                for (take in listOf(Take(hz, false), Take(hz, true), Take(hz, true, late = 3))) {
                    var worst = 0f
                    var at = ""
                    film(pulled("pull/$n"), take) { shot ->
                        val gap = shot.gap()
                        val wide = if (gap < SHORT_GAP) null else shot.outline(gap)
                        if (wide != null) {
                            read++
                            if (abs(wide - OUTLINE) > abs(worst)) {
                                worst = wide - OUTLINE
                                at = "${shot.ms.toInt()} ms, at $gap dp"
                            }
                        }
                    }
                    if (abs(worst) > MOST) wrong += "pull/$n, $take: ${OUTLINE + worst} px wide, $at"
                }
            }
        }
        assertTrue(read > KEYS * 6 * 10, "read in $read frames alone")
        assertTrue(wrong.isEmpty(), "${wrong.size} of ${KEYS * 6}:\n" + wrong.joinToString("\n"))
    }

    @Test
    fun `its drips keep their length between ticks`() {
        val wrong = ArrayList<String>()
        var read = 0
        for (n in 0 until KEYS) {
            for (hz in listOf(60, 120)) {
                var last: Float? = null
                film(pulled("pull/$n"), Take(hz, false)) { shot ->
                    val gap = shot.gap()
                    val pulling = gap >= SHORT_GAP && shot.ms <= PULLED_MS
                    val hangs = if (pulling) shot.reach() - tongueSize(gap.toFloat(), LONG_H).height else null
                    val was = last
                    if (hangs != null && was != null && !shot.ticked) {
                        read++
                        if (abs(hangs - was) > MOST_LONGER) {
                            wrong += "pull/$n, $hz Hz, ${shot.ms.toInt()} ms: $was px, then $hangs"
                        }
                    }
                    last = hangs
                }
            }
        }
        assertTrue(read > KEYS * 2 * 5, "read in $read frames alone")
        assertTrue(wrong.isEmpty(), "${wrong.size} of $read:\n" + wrong.joinToString("\n"))
    }

    /** To where the tongue still glides to its place: soon after, its boil has another fill than is read here. */
    private fun pulled(key: String) =
        Movement("pulled", null, emptyList(), 400, pace = 1.0, tall = 240, heat = true, hand = { ms, frame ->
            if (frame == 0) down(Offset(200f, 60f))
            if (ms in 1..240) move(Offset(200f, 60f + ms * .8f))
            if (ms > 260) up()
        }) { _ ->
            var refreshing by remember { mutableStateOf(false) }
            MutantPullToRefresh(refreshing, { refreshing = true }, key = key, divider = false) { Marked() }
        }

    /** The gap the content stands under, by the mark at its top. */
    private fun Shot.gap(): Int = (0 until px.size / WIDE).first { px[it * WIDE + EDGE + 1] == MARK } - EDGE

    /** How far down anything hangs from the content's top edge, px: over the ground, or over the mark. */
    private fun Shot.reach(): Float {
        val columns = EDGE until WIDE - EDGE
        val bare = { x: Int, y: Int -> blue(x, y) >= GROUND_LEAST || px[y * WIDE + x] == MARK }
        return ((px.size / WIDE - 1 downTo EDGE).firstOrNull { y -> columns.any { !bare(it, y) } } ?: EDGE) - EDGE + 0f
    }

    /** The width of the outline under the tongue where it is thinnest, px; null where none of it is seen. */
    private fun Shot.outline(gap: Int): Float? {
        val widths = ArrayList<Float>()
        for (x in WIDE / 2 - HALF..WIDE / 2 + HALF) {
            // Up from the content: the ground, the outline, the fill.
            var y = EDGE + gap - 1
            while (y > EDGE && blue(x, y) > GROUND_LEAST) y--
            var wide = 0f
            while (y > EDGE && green(x, y) < FILL_LEAST) {
                val outer = green(x, y) <= GROUND_GREEN
                wide += 1f - if (outer) (blue(x, y) - INK_BLUE) / (GROUND_BLUE - INK_BLUE) else green(x, y) / 255f
                y--
            }
            if (y > EDGE) widths += wide
        }
        return widths.sorted().getOrNull(widths.size / 10)
    }

    private fun Shot.blue(
        x: Int,
        y: Int,
    ) = (px[y * WIDE + x] shr 16 and 255).toFloat()

    private fun Shot.green(
        x: Int,
        y: Int,
    ) = (px[y * WIDE + x] shr 8 and 255).toFloat()

    private companion object {
        const val KEYS = 6
        const val SHORT_GAP = 41
        const val OUTLINE = 2.5f
        const val MOST = .5f

        /** While the finger pulls: let go, the tongue boils, and a boiling body is another picture. */
        const val PULLED_MS = 250.0

        /** The long tongue's height as the page draws it, dp. */
        const val LONG_H = 34f

        /** What a drip may seem longer by from one frame to the next: a pixel for its end and one for the gap's, px. */
        const val MOST_LONGER = 2f

        /** The columns read either side of the middle, inside the short tongue. */
        const val HALF = 26

        /** Red, as a frame has it: its lowest byte. */
        const val MARK = 0xFF0000FF.toInt()
        val GROUND_BLUE = (MutantPalettes.Efir.background.toArgb() and 255).toFloat()
        val GROUND_GREEN = (MutantPalettes.Efir.background.toArgb() shr 8 and 255).toFloat()
        val INK_BLUE = (MutantPalettes.Efir.ink.toArgb() and 255).toFloat()
        val GROUND_LEAST = GROUND_BLUE - 2
        const val MARK_TALL = 4
        const val FILL_LEAST = 200f
    }

    @Composable
    private fun Marked() =
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column {
                Box(Modifier.size(288.dp, MARK_TALL.dp).background(Color.Red))
                Box(Modifier.size(288.dp, 600.dp))
            }
        }
}
