package com.tacticalcompass.watchface.sensor

import android.content.Context
import android.hardware.*
import android.os.*
import com.tacticalcompass.watchface.complication.HeartRateStore
import kotlin.math.roundToInt

/** Bounded foreground measurements. Passive samples take priority when fresh. */
class HeartRateProvider(private val context: Context, private val redraw: () -> Unit) : SensorEventListener {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val battery = context.getSystemService(BatteryManager::class.java)
    private val sensor = manager.getDefaultSensor(Sensor.TYPE_HEART_RATE)
    private val handler = Handler(Looper.getMainLooper())
    private var visible = false
    private var measuring = false
    private val timeout = Runnable { rest() }
    private val retry = Runnable { sample() }
    private var next = 0L

    fun start() {
        if (visible || sensor == null) return
        visible = true
        sample()
    }

    private fun sample() {
        if (!visible || sensor == null) return
        val wait = next - SystemClock.elapsedRealtime()
        if (wait > 0) {
            handler.postDelayed(retry, wait)
            return
        }
        if (!battery.isCharging && HeartRateStore.latest(context, 30_000) == null && HeartRateStore.allowed(context)) {
            measuring = try {
                manager.registerListener(this, sensor, 1_000_000, handler)
            } catch (_: SecurityException) { false }
        }
        if (measuring) handler.postDelayed(timeout, 15_000) else rest()
    }

    private fun rest() {
        if (measuring) manager.unregisterListener(this)
        measuring = false
        handler.removeCallbacks(timeout)
        next = SystemClock.elapsedRealtime() + 45_000
        if (visible) handler.postDelayed(retry, 45_000)
    }

    fun stop() {
        visible = false
        handler.removeCallbacksAndMessages(null)
        if (measuring) manager.unregisterListener(this)
        measuring = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val bpm = event.values.firstOrNull() ?: return
        if (!measuring || battery.isCharging || !bpm.isFinite() || bpm <= 0 || event.accuracy < 1) return
        HeartRateStore.save(context, bpm.roundToInt())
        rest()
        redraw()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
