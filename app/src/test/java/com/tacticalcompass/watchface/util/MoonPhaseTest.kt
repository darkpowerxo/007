package com.tacticalcompass.watchface.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.min

/**
 * Covers the pure phase maths. The icon rendering needs a real Canvas, so it is left to on-device
 * checks.
 */
class MoonPhaseTest {

    /** 2000-01-06T18:14Z, the new moon the cycle is anchored to. */
    private val referenceNewMoon = 947_182_440_000L
    private val synodicMonthMillis = (29.530588853 * 86_400_000L).toLong()

    @Test
    fun `reference epoch is a new moon`() {
        assertEquals(0.0, MoonPhase.phaseFraction(referenceNewMoon), 1e-6)
        assertEquals(0.0, MoonPhase.illumination(0.0), 1e-9)
        assertEquals("New Moon", MoonPhase.name(0.0))
    }

    @Test
    fun `half a synodic month later is a full moon`() {
        val fullMoon = referenceNewMoon + synodicMonthMillis / 2
        val phase = MoonPhase.phaseFraction(fullMoon)
        assertEquals(0.5, phase, 1e-3)
        assertEquals(1.0, MoonPhase.illumination(phase), 1e-3)
        assertEquals("Full Moon", MoonPhase.name(phase))
    }

    @Test
    fun `phase returns to new after a full cycle`() {
        val nextNewMoon = referenceNewMoon + synodicMonthMillis
        val phase = MoonPhase.phaseFraction(nextNewMoon)
        // The fraction is cyclic, so 0.999 and 0.0 are the same point.
        assertEquals(0.0, min(phase, 1.0 - phase), 1e-3)
        assertEquals("New Moon", MoonPhase.name(phase))
    }

    @Test
    fun `quarters are half lit`() {
        val firstQuarter = referenceNewMoon + synodicMonthMillis / 4
        val lastQuarter = referenceNewMoon + synodicMonthMillis * 3 / 4

        assertEquals(0.5, MoonPhase.illumination(MoonPhase.phaseFraction(firstQuarter)), 1e-3)
        assertEquals(0.5, MoonPhase.illumination(MoonPhase.phaseFraction(lastQuarter)), 1e-3)
        assertEquals("First Quarter", MoonPhase.name(MoonPhase.phaseFraction(firstQuarter)))
        assertEquals("Last Quarter", MoonPhase.name(MoonPhase.phaseFraction(lastQuarter)))
    }

    @Test
    fun `dates before the reference epoch stay in range`() {
        // Kotlin's % keeps the sign of the dividend, so pre-2000 dates would go negative
        // without the wrap in phaseFraction.
        val nineteenNinety = 631_152_000_000L
        val phase = MoonPhase.phaseFraction(nineteenNinety)
        assertTrue("phase was $phase", phase in 0.0..1.0)
    }

    @Test
    fun `illumination is symmetric around full moon`() {
        assertEquals(
            MoonPhase.illumination(0.25),
            MoonPhase.illumination(0.75),
            1e-9,
        )
    }

    @Test
    fun `names cover the whole cycle without gaps`() {
        val seen = mutableSetOf<String>()
        var phase = 0.0
        while (phase < 1.0) {
            seen += MoonPhase.name(phase)
            phase += 0.01
        }
        assertEquals(8, seen.size)
    }
}
