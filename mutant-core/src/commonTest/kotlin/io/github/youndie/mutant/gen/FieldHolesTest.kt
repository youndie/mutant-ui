package io.github.youndie.mutant.gen

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-267: the shader draws a body from its field, so the holes the engine leaves undrawn are shut there. */
class FieldHolesTest {
    @Test
    fun theFieldHasTheHolesTheOutlineHas() {
        var outlines = 0
        for (cassette in 0 until 24) {
            val gen = MutantGenerator("$cassette")
            for (slot in slots) {
                val g = gen.instance(slot, "holes")
                val drawn = FieldCache()
                val shaded = FieldCache()
                for (tick in 0 until TICKS) {
                    val t = 5_000 + tick * TICK_MS
                    val at = "cassette $cassette, ${slot.w} wide, at $t"
                    val heat = if (tick % 4 == 3) 1.0 else 0.0
                    val paths = gen.frame(g, drawn, t, heat, steadyWebs = true)
                    val shader = gen.frame(g, shaded, t, heat, steadyWebs = true, paths = false)
                    // A body that has just cooled is drawn by the shader from the frame of its last path.
                    assertContentEquals(paths.field.values, shader.field.values, at)
                    val lines = march(shader.field, 0.0)
                    val narrowest = (0 until lines.count).minOf { lines.holeWidth(it) }
                    assertTrue(narrowest >= MIN_HOLE, "$at: a hole of $narrowest dp")
                    assertEquals(paths.contour.toSvg(), smoothPath(lines, OUTLINE_STEP).toSvg(), at)
                    outlines++
                }
            }
        }
        assertEquals(24 * slots.size * TICKS, outlines)
    }

    private companion object {
        const val TICKS = 8

        /** A card, a wide one and a button, with the drips of a running body. */
        val slots =
            listOf(180.0 to 56.0, 328.0 to 80.0, 120.0 to 48.0).map { (w, h) -> JoinScene.slot(w, h, 10.0, 24.0) }
    }
}
