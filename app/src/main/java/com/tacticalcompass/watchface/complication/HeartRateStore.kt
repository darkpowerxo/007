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
    private const val MAX_AGE_MILLIS = 5 * 60 * 1000L

    fun allowed(context: Context): Boolean {
        val permission = if (android.os.Build.VERSION.SDK_INT >= 36)
            "android.permission.health.READ_HEART_RATE" else android.Manifest.permission.BODY_SENSORS
        return context.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    @Synchronized
    fun save(context: Context, bpm: Int, measured: Long = System.currentTimeMillis()) {
        if (!allowed(context) || bpm <= 0) return
        val previous = preferences(context).getLong(KEY_MEASURED_AT, 0)
        if (previous > measured && previous <= System.currentTimeMillis()) return
        preferences(context).edit()
            .putInt(KEY_BPM, bpm)
            .putLong(KEY_MEASURED_AT, measured)
            .apply()
    }

    /** The last reading, or null if there has never been one or it has gone stale. */
    fun latest(context: Context, maxAge: Long = MAX_AGE_MILLIS): Int? {
        if (!allowed(context)) return null
        val preferences = preferences(context)
        val bpm = preferences.getInt(KEY_BPM, 0)
        if (bpm <= 0) return null

        val age = System.currentTimeMillis() - preferences.getLong(KEY_MEASURED_AT, 0L)
        return if (age in 0..maxAge) bpm else null
    }

    fun ageSeconds(context: Context): Long =
        (System.currentTimeMillis() - preferences(context).getLong(KEY_MEASURED_AT, 0L)) / 1000L

    fun clear(context: Context) {
        preferences(context).edit().clear().apply()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
}
