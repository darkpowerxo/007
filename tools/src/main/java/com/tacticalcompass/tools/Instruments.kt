package com.tacticalcompass.tools

import android.app.Activity
import android.content.*
import android.os.PowerManager
import android.graphics.*
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import com.tacticalcompass.watchface.chrono.Chronograph
import com.tacticalcompass.watchface.chrono.StopwatchDisplay
import com.tacticalcompass.watchface.sensor.HeadingProvider
import kotlin.math.roundToInt

class Instruments : Activity() {
    private lateinit var compass: HeadingProvider
    private lateinit var timer: Chronograph
    private lateinit var dial: View
    private lateinit var toggle: Button
    private lateinit var reset: Button
    private var active = false
    private val displayState = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { refreshPower() }
    }
    private val accent = 0xffedbe99.toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        timer = Chronograph(this)
        val root = FrameLayout(this)
        val size = resources.displayMetrics.widthPixels
        val scale = size / 480f
        compass = HeadingProvider(this) { dial.invalidate() }
        dial = object : View(this) {
            val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            val labels = listOf("N","3","6","E","12","15","S","21","24","W","30","33")
            override fun onDraw(c: Canvas) {
                c.drawColor(Color.BLACK)
                c.save()
                c.scale(width / 480f, height / 480f)
                val bearing = compass.headingDegrees
                c.save()
                c.rotate(-bearing, 240f, 240f)
                repeat(72) { i ->
                    val major = i % 6 == 0
                    pen.color = if (i == 0) accent else if (major) Color.WHITE else Color.GRAY
                    pen.strokeWidth = if (major) 4f else 2f
                    c.drawLine(240f, 7f, 240f, if (major) 25f else 16f, pen)
                    if (major) {
                        pen.textSize = if (i % 18 == 0) 28f else 20f
                        c.drawText(labels[i / 6], 240f, 52f, pen)
                    }
                    c.rotate(5f, 240f, 240f)
                }
                c.restore()
                pen.color = accent
                pen.textSize = 22f
                c.drawText(if (compass.needsCalibration) "CHECK COMPASS" else if (compass.ready) "MAGNETIC" else "HOLD LEVEL", 240f, 114f, pen)
                pen.color = Color.WHITE
                pen.textSize = 68f
                c.drawText(if (!compass.ready || compass.needsCalibration) "—" else (bearing.roundToInt() % 360).toString()+"°",240f,186f,pen)
                pen.color = accent
                pen.textSize = 34f
                val value = StopwatchDisplay.format(timer.elapsedMillis(), timer.isRunning).substringAfter("  ")
                pen.textSize *= (298f / pen.measureText(value)).coerceAtMost(1f)
                c.drawText(value,240f,251f,pen)
                c.restore()
                if (timer.isRunning && active) postInvalidateDelayed(100)
            }
        }
        root.addView(dial)
        fun button(x: Int, y: Int, width: Int, color: Int): Button {
            val b = Button(this)
            b.background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 40 * scale
                setColor(color)
            }
            b.setPadding(0,0,0,0)
            b.isAllCaps = false
            b.setTextColor(if (color == accent) Color.BLACK else Color.WHITE)
            b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,25*scale)
            root.addView(b,FrameLayout.LayoutParams((width*scale).toInt(),(74*scale).toInt(),Gravity.CENTER).apply {
                leftMargin = 0
            })
            b.translationX = x * scale
            b.translationY = y * scale
            return b
        }
        toggle = button(-74,76,142,accent)
        reset = button(78,76,130,0xff343439.toInt())
        reset.text = "Reset"
        toggle.setOnClickListener { timer.startStop(); update() }
        reset.setOnClickListener { if (!timer.isRunning) timer.reset(); update() }
        setContentView(root)
        update()
    }

    private fun update() {
        toggle.text = when { timer.isRunning -> "Pause"; timer.isActive -> "Resume"; else -> "Start" }
        reset.isEnabled = !timer.isRunning && timer.isActive
        reset.alpha = if (reset.isEnabled) 1f else 0.45f
        dial.invalidate()
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(displayState, IntentFilter(Intent.ACTION_SCREEN_ON).apply {
            addAction(Intent.ACTION_SCREEN_OFF)
        })
        refreshPower()
    }

    private fun refreshPower() {
        active = getSystemService(PowerManager::class.java).isInteractive
        if (active) compass.start() else compass.stop()
        update()
    }

    override fun onPause() {
        unregisterReceiver(displayState)
        active = false
        compass.stop()
        super.onPause()
    }
}
