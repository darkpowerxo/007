package com.tacticalcompass.watchface.chrono

internal object StopwatchDisplay {
    private val pairs = Array(100) { it.toString().padStart(2, '0') }

    fun format(ms: Long, running: Boolean): String {
        val hours = ms / 3_600_000
        val h = pairs.getOrNull(hours.toInt()) ?: hours.toString()
        val m = pairs[(ms / 60_000 % 60).toInt()]
        val s = pairs[(ms / 1000 % 60).toInt()]
        val status = if (running) "RUN" else "HOLD"
        return "$status  $h:$m:$s." + (ms / 100 % 10)
    }
}
