package com.tacticalcompass.watchface.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Magnetic heading for the rotating bezel.
 *
 * Prefers [Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR]: it fuses the accelerometer and magnetometer
 * without the gyroscope, which is what Wear OS recommends for anything that stays on screen, and
 * it does not drift the way the gyro-backed rotation vector does when the wrist is still.
 *
 * Registration is driven entirely by the renderer - the sensor is only live while the watch face
 * is visible and out of ambient, because a watch face does not draw with the screen off anyway.
 */
class HeadingProvider(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val sensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    val isAvailable: Boolean = sensor != null

    /** Smoothed magnetic heading in degrees; 0 is north, increasing clockwise. */
    @Volatile
    var headingDegrees: Float = 0f
        private set

    /** Latest [SensorManager] accuracy bucket, used to prompt for a figure-eight calibration. */
    @Volatile
    var accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE
        private set

    val needsCalibration: Boolean
        get() = isAvailable && accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW

    private var registered = false
    private val rotationMatrix = FloatArray(9)
    private val orientation = FloatArray(3)

    // Smooth the heading as a unit vector so the 359 -> 0 wrap does not spin the bezel.
    private var smoothedSin = 0f
    private var smoothedCos = 1f
    private var hasReading = false

    fun start() {
        if (registered || sensor == null) return
        registered = sensorManager.registerListener(this, sensor, SAMPLING_PERIOD_US)
    }

    fun stop() {
        if (!registered) return
        sensorManager.unregisterListener(this)
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        // Some OEM sensors report 5 values; getRotationMatrixFromVector only accepts 4 on older
        // platform builds, so trim before handing it over.
        val vector = if (event.values.size > 4) event.values.copyOf(4) else event.values
        SensorManager.getRotationMatrixFromVector(rotationMatrix, vector)
        SensorManager.getOrientation(rotationMatrix, orientation)

        val azimuth = orientation[0] // radians, 0 = magnetic north
        val currentSin = sin(azimuth)
        val currentCos = cos(azimuth)

        if (hasReading) {
            smoothedSin += SMOOTHING * (currentSin - smoothedSin)
            smoothedCos += SMOOTHING * (currentCos - smoothedCos)
        } else {
            smoothedSin = currentSin
            smoothedCos = currentCos
            hasReading = true
        }

        val degrees = Math.toDegrees(atan2(smoothedSin, smoothedCos).toDouble()).toFloat()
        headingDegrees = (degrees + 360f) % 360f
        accuracy = event.accuracy
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        this.accuracy = accuracy
    }

    private companion object {
        /** ~60 Hz would be wasted on a 30 fps dial; 20 ms keeps the bezel fluid but cheap. */
        const val SAMPLING_PERIOD_US = 20_000

        /** Exponential smoothing factor - low enough to kill jitter, high enough to feel live. */
        const val SMOOTHING = 0.18f
    }
}
