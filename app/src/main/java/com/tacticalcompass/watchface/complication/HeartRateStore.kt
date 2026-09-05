package com.tacticalcompass.watchface.complication

import android.content.Context

/**
 * The most recent heart rate Health Services delivered.
 *
 * Passive monitoring hands samples to a service that may not be running when the complication is
 * asked for data, so the reading is parked here in between.
 */
internal object HeartRateStore {

    private const val PREFERENCES = "heart_rate"
    private const val KEY_BPM = "bpm"
    private const val KEY_MEASURED_AT = "measured_at"

    /**
     * Passive monitoring samples on the platform's own schedule, which can be far apart when you
     * are still, so a tight window here just shows "--" most of the time. Two hours keeps the last
     * reading on the dial the way a vendor complication does, while still expiring overnight.
     */
    private const val MAX_AGE_MILLIS = 2 * 60 * 60 * 1000L

    fun save(context: Context, bpm: Int) {
        preferences(context).edit()
            .putInt(KEY_BPM, bpm)
            .putLong(KEY_MEASURED_AT, System.currentTimeMillis())
            .apply()
    }

    /** The last reading, or null if there has never been one or it has gone stale. */
    fun latest(context: Context): Int? {
        val preferences = preferences(context)
        val bpm = preferences.getInt(KEY_BPM, 0)
        if (bpm <= 0) return null

        val age = System.currentTimeMillis() - preferences.getLong(KEY_MEASURED_AT, 0L)
        return if (age in 0..MAX_AGE_MILLIS) bpm else null
    }

    fun clear(context: Context) {
        preferences(context).edit().clear().apply()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
}
