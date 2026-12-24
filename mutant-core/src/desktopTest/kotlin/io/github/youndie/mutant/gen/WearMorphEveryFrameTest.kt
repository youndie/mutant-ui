package io.github.youndie.mutant.gen

import kotlin.test.Test

/** `WearMorphTest`'s curve turned back at every frame, at 60 and 120 Hz: too long a sweep for the browser's thirty seconds. */
class WearMorphEveryFrameTest {
    @Test
    fun `turned at any frame no drip goes further in one than the curve takes it`() =
        each { a, b, name ->
            for (hz in listOf(60, 120)) keepsToTheCurve(a, b, name, hz, 1..framesAt(hz))
        }
}
