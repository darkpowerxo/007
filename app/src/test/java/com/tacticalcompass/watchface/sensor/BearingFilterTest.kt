package com.tacticalcompass.watchface.sensor
import org.junit.Assert.*
import org.junit.Test

class BearingFilterTest {
    private val filter = BearingFilter()

    @Test fun crossesNorthInBothDirections() {
        assertEquals(359f, filter.add(-1f, 0), .001f)
        assertTrue(filter.add(1f, 100_000_000) > 359f)
        filter.reset()
        filter.add(1f, 0)
        assertTrue(filter.add(-1f, 100_000_000) in 0f..0.99f)
    }

    @Test fun rejectsStaleAndInvalidSamples() {
        filter.add(90f, 100)
        assertEquals(90f, filter.add(20f, 50), .001f)
        assertEquals(90f, filter.add(Float.NaN, 150), .001f)
    }

    @Test fun wakeUsesNewOrientationImmediately() {
        filter.add(0f, 0)
        assertEquals(180f, filter.add(180f, 1_000_000_000), .001f)
        filter.reset()
        assertEquals(270f, filter.add(-90f, 1_010_000_000), .001f)
    }

    @Test fun followsLargeTurnsWithoutFlipping() {
        filter.add(0f, 0)
        val first = filter.add(170f, 50_000_000)
        assertTrue(first in 80f..100f)
        repeat(20) { filter.add(170f, (it + 2) * 50_000_000L) }
        assertEquals(170f, filter.angle, .1f)
    }
}
