package com.tacticalcompass.watchface.chrono

import org.junit.Assert.assertEquals
import org.junit.Test

class StopwatchDisplayTest {
    @Test fun minuteRollover() {
        assertEquals("RUN  00:00:59.9", StopwatchDisplay.format(59999, true))
        assertEquals("RUN  00:01:00.0", StopwatchDisplay.format(60000, true))
    }
    @Test fun pauseAndLongDurations() {
        assertEquals("HOLD  00:00:01.4", StopwatchDisplay.format(1450, false))
        assertEquals("HOLD  100:00:00.0", StopwatchDisplay.format(360000000, false))
    }
}
