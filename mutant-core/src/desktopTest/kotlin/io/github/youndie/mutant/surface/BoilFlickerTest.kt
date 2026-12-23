package io.github.youndie.mutant.surface

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.tokens.MutantPalettes
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-241: the boil's flicker grows with the heat, holds its phase once the body is let go, and is the engine's when stepped. */
class BoilFlickerTest {
    private val colors = MutantPalettes.Efir
    private val fill = Color(0xFF282430)

    /** A time the flicker is lit at, and one it is dark at. */
    private val lit = 500.0
    private val dark = 100.0

    private fun off(
        a: Color,
        b: Color,
    ): Int {
        fun ch(c: Color) = c.toArgb().let { listOf(it and 255, (it shr 8) and 255, (it shr 16) and 255) }
        return ch(a).zip(ch(b)) { x, y -> abs(x - y) }.max()
    }

    @Test
    fun `a heat going down leaves no step in the fill`() {
        for (t in listOf(lit, dark)) {
            for (i in 0 until 1000) {
                val step = off(boilFill(fill, colors, i / 1000.0, t), boilFill(fill, colors, (i + 1) / 1000.0, t))
                assertTrue(step <= 2, "$step between heat ${i / 1000.0} and the next at $t")
            }
        }
    }

    @Test
    fun `from heat 0_75 and up to 0_5 the fill is the engine's`() {
        for (heat in listOf(.1, .5, .75, .8, 1.0)) {
            for (t in listOf(lit, dark)) {
                assertEquals(
                    boilFill(fill, colors, heat, t, stepped = true),
                    boilFill(fill, colors, heat, t),
                    "$heat at $t",
                )
            }
        }
    }

    @Test
    fun `stepped, the flicker is whole past half heat`() {
        val step =
            off(boilFill(fill, colors, .5, lit, stepped = true), boilFill(fill, colors, .501, lit, stepped = true))
        assertTrue(step > 20, "$step")
    }

    @Test
    fun `let go, the flicker keeps the phase it had`() {
        val clock = MutantClock(startMs = 0.0)
        val heat = HeatMachine()
        heat.press(0.0)
        // Lit from 333 to 666 ms on the hot tick: let go 16 ms before it would go dark.
        clock.setTime(650.0)
        assertEquals(boilFill(fill, colors, 1.0, lit), heat.fill(fill, colors, clock, null, false))
        heat.release(650.0)
        clock.setTime(700.0)
        assertEquals(boilFill(fill, colors, heat.at(700.0), lit), heat.fill(fill, colors, clock, null, false))
        // Held on, it goes dark.
        heat.press(700.0)
        clock.setTime(900.0)
        assertEquals(boilFill(fill, colors, heat.at(900.0), dark), heat.fill(fill, colors, clock, null, false))
    }

    @Test
    fun `an impulse keeps the phase it came in`() {
        val clock = MutantClock(startMs = 0.0)
        val heat = HeatMachine()
        clock.setTime(650.0)
        heat.impulse(650.0, 1.0)
        clock.setTime(700.0)
        assertEquals(boilFill(fill, colors, heat.at(700.0), lit), heat.fill(fill, colors, clock, null, false))
    }
}
