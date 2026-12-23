package com.tacticalcompass.watchface.sensor

import kotlin.math.abs
import kotlin.math.exp

/** Low-pass angular displacement, following the shortest arc across magnetic north. */
internal class BearingFilter {
    private var last = -1L
    var angle = 0f
        private set

    fun reset() { last = -1L }

    fun add(degrees: Float, nanos: Long): Float {
        if (!degrees.isFinite() || nanos <= last) return angle
        val dt = nanos - last
        val delta = (degrees - angle + 540f) % 360f - 180f
        val tau = if (abs(delta) > 8f) 65_000_000.0 else 160_000_000.0
        val gain = if (last < 0 || dt > 750_000_000L) 1f else (1 - exp(-dt / tau)).toFloat()
        angle = (angle + gain * delta + 360f) % 360f
        last = nanos
        return angle
    }
}
