package io.github.youndie.mutant.surface

import androidx.compose.ui.geometry.Size
import io.github.youndie.mutant.gen.Slot
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** B-261: the slot a body is stretched to by its owner. */
class StretchedSlotTest {
    private fun slot(
        text: DoubleArray,
        clean: DoubleArray,
    ) = Slot(10.0, 20.0, 60.0, 10.0, 5.0, 14.0, 0.0, 1.0, false, 1.0, false, false, false, text, clean)

    @Test
    fun `it grows from the middle of its top`() {
        val by = slot(doubleArrayOf(-99.0, -99.0, 0.0, 0.0), DoubleArray(4)).stretched(Size(1.5f, 3f))
        assertEquals(listOf(-5.0, 20.0, 90.0, 30.0), listOf(by.ox, by.oy, by.w, by.h))
        assertContentEquals(doubleArrayOf(-99.0, -99.0, 0.0, 0.0), by.textZone)
    }

    @Test
    fun `its words stay where they are laid out`() {
        val by =
            slot(doubleArrayOf(20.0, 2.0, 20.0, 6.0), doubleArrayOf(18.0, 0.0, 24.0, 10.0)).stretched(Size(1.5f, 3f))
        // By its own corner, now 15 dp further left.
        assertContentEquals(doubleArrayOf(35.0, 2.0, 20.0, 6.0), by.textZone)
        assertContentEquals(doubleArrayOf(33.0, 0.0, 24.0, 10.0), by.cleanZone)
    }
}
