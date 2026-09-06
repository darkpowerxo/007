package com.tacticalcompass.watchface.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.tacticalcompass.watchface.complication.HeartRateStore
import kotlin.math.roundToInt

/**
 * Live heart rate for the dial, read straight from the sensor.
 *
 * Two other routes were tried and rejected. The complication provider's *passive* Health Services
 * subscription is batched on the platform's schedule, so the dial lagged by ten seconds or showed
 * nothing at all. Health Services' MeasureClient is the on-demand path, but it requires the app to
 * be in the foreground, and a watch face is a wallpaper - registration produces nothing, which is
 * why the number only appeared after opening the health app and coming back. That was the health
 * app warming the sensor, not us.
 *
 * [Sensor.TYPE_HEART_RATE] has no such restriction: register a listener and samples arrive for as
 * long as it is registered, exactly like the magnetometer. It costs real battery, so the renderer
 * registers it only while the watch face is visible and out of ambient.
 */
class HeartRateProvider(private val context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE)

    /** Most recent reading, or null if the sensor has not produced one since registering. */
    @Volatile
    var bpm: Int? = null
        private set

    /** No heart rate sensor, or the permission to read it was refused. */
    val isUnavailable: Boolean
        get() = sensor == null

    private var registered = false

    fun start() {
        if (registered || sensor == null) return
        registered = sensorManager.registerListener(this, sensor, SAMPLING_PERIOD_US)
    }

    fun stop() {
        if (!registered) return
        sensorManager.unregisterListener(this)
        registered = false
        // Drop the live value: by the time the face is looked at again it would be stale, and the
        // dial falls back to the stored reading anyway.
        bpm = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val reading = event.values.firstOrNull() ?: return
        // Zero, or an accuracy of no-contact/unreliable, means the watch is off the wrist or the
        // sensor is still settling. Keep showing the previous number rather than flicking to "--".
        if (reading <= 0f) return
        if (event.accuracy < SensorManager.SENSOR_STATUS_ACCURACY_LOW) return

        val rounded = reading.roundToInt()
        bpm = rounded
        // Keep the complication's copy fresh too, so ambient and other watch faces benefit.
        HeartRateStore.save(context, rounded)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        /** The sensor reports about once a second; asking for more just burns battery. */
        const val SAMPLING_PERIOD_US = 1_000_000
    }
}
