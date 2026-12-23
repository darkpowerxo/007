package com.tacticalcompass.watchface.chrono

import android.content.Context
import android.os.SystemClock

/**
 * Stopwatch state for the 3 o'clock sub-dial.
 *
 * Timing uses [SystemClock.elapsedRealtime] rather than wall clock, so a timezone change or an
 * NTP correction cannot alter a running time. State is persisted because the system is free to
 * tear the watch face down and rebuild it while a timer is running.
 */
class Chronograph(context: Context) {

    private val preferences =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    private var running = preferences.getBoolean(KEY_RUNNING, false)
    private var startedAt = preferences.getLong(KEY_STARTED_AT, 0L)
    private var accumulated = preferences.getLong(KEY_ACCUMULATED, 0L)

    private val boot = android.provider.Settings.Global.getInt(context.contentResolver, "boot_count", -1)

    init {
        // elapsedRealtime restarts at zero on reboot, so a start stamp in the future means the
        // watch rebooted underneath us and the stored timing is meaningless.
        if (running && (preferences.getInt("boot", boot) != boot || startedAt > SystemClock.elapsedRealtime())) {
            running = false
            startedAt = 0L
            save()
        }
    }

    /** True while running, and while stopped holding a time worth reading. */
    val isActive: Boolean
        get() = running || accumulated > 0L

    val isRunning: Boolean
        get() = running

    fun elapsedMillis(): Long =
        if (running) accumulated + (SystemClock.elapsedRealtime() - startedAt) else accumulated

    fun startStop() {
        if (running) {
            accumulated += SystemClock.elapsedRealtime() - startedAt
            running = false
        } else {
            startedAt = SystemClock.elapsedRealtime()
            running = true
        }
        save()
    }

    fun reset() {
        running = false
        startedAt = 0L
        accumulated = 0L
        save()
    }

    private fun save() {
        preferences.edit()
            .putInt("boot", boot)
            .putBoolean(KEY_RUNNING, running)
            .putLong(KEY_STARTED_AT, startedAt)
            .putLong(KEY_ACCUMULATED, accumulated)
            .apply()
    }

    private companion object {
        const val PREFERENCES = "chronograph"
        const val KEY_RUNNING = "running"
        const val KEY_STARTED_AT = "started_at"
        const val KEY_ACCUMULATED = "accumulated"
    }
}
