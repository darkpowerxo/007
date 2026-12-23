package com.tacticalcompass.watchface.sensor

import android.content.Context
import android.hardware.*
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.atan2

class HeadingProvider(context: Context, private val redraw: () -> Unit) : SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    @Suppress("DEPRECATION")
    private val display = context.getSystemService(WindowManager::class.java).defaultDisplay
    private val main = Handler(Looper.getMainLooper())
    private val filter = BearingFilter()
    private val matrix = FloatArray(9)
    var ready = false
        private set
    private var active: Sensor? = null
    var headingDegrees = 0f
        private set
    var needsCalibration = false
        private set

    fun start() {
        if (active != null) return
        ready = false
        filter.reset()
        for (type in intArrayOf(Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)) {
            val sensor = sensors.getDefaultSensor(type) ?: continue
            if (sensors.registerListener(this, sensor, 50_000, main)) {
                active = sensor
                return
            }
        }
        needsCalibration = true
    }

    fun stop() {
        if (active != null) sensors.unregisterListener(this)
        active = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor != active) return
        SensorManager.getRotationMatrixFromVector(matrix, event.values)
        val rotation = display.rotation
        val column = if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) 0 else 1
        val sign = if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_180) -1 else 1
        val east = matrix[column] * sign
        val north = matrix[column + 3] * sign
        // A vertical top edge has no useful horizontal projection.
        if (east * east + north * north < 0.04f) return
        val bearing = Math.toDegrees(atan2(east, north).toDouble()).toFloat()
        val value = filter.add(bearing, event.timestamp)
        val low = event.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
        if (!ready || abs(value - headingDegrees) >= 0.65f || needsCalibration != low) {
            ready = true
            headingDegrees = value
            needsCalibration = low
            redraw()
        }
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
