package com.tacticalcompass.watchface.render

import android.content.ComponentName
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import androidx.core.graphics.withRotation
import androidx.wear.watchface.ComplicationSlotsManager
import androidx.wear.watchface.DrawMode
import androidx.wear.watchface.Renderer
import androidx.wear.watchface.WatchState
import androidx.wear.watchface.style.CurrentUserStyleRepository
import androidx.wear.watchface.style.WatchFaceLayer
import com.tacticalcompass.watchface.R
import com.tacticalcompass.watchface.Slots
import com.tacticalcompass.watchface.chrono.Chronograph
import com.tacticalcompass.watchface.chrono.StopwatchDisplay
import com.tacticalcompass.watchface.complication.HeartRateDataSourceService
import com.tacticalcompass.watchface.complication.HeartRateStore
import com.tacticalcompass.watchface.complication.MoonPhaseDataSourceService
import com.tacticalcompass.watchface.sensor.HeadingProvider
import com.tacticalcompass.watchface.sensor.HeartRateProvider
import com.tacticalcompass.watchface.util.MoonPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the dial.
 *
 * The bezel has two personalities. Normally it is a compass rose that rotates against a fixed
 * index at 12 o'clock, so the marking under the index is the direction you face. While the
 * chronograph runs it becomes a fixed tachymeter scale instead, which is what that bezel
 * is for once a stopwatch is running.
 *
 * Bearings are handled in compass space (0 = north, clockwise) and converted to screen angles by
 * subtracting the current heading.
 */
class CompassRenderer(
    private val context: Context,
    surfaceHolder: SurfaceHolder,
    watchState: WatchState,
    private val complicationSlotsManager: ComplicationSlotsManager,
    currentUserStyleRepository: CurrentUserStyleRepository,
    private val chronograph: Chronograph,
    canvasType: Int,
) : Renderer.CanvasRenderer2<CompassRenderer.CompassSharedAssets>(
    surfaceHolder,
    currentUserStyleRepository,
    watchState,
    canvasType,
    INTERACTIVE_FRAME_DELAY_MS,
    false,
) {

    class CompassSharedAssets : SharedAssets {
        override fun onDestroy() = Unit
    }

    private val faceState = watchState
    private val styleRepository = currentUserStyleRepository
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private val heading = HeadingProvider(context) { invalidate() }
    private val heartRate = HeartRateProvider(context) { invalidate() }

    private var settings = DialSettings()
    private var accentColor = ContextCompat.getColor(context, R.color.accent_sand)

    private val classic get() = settings.accent == Accent.SAND
    private val steel = 0xffdedde1.toInt()
    private var goldRing: Shader? = null
    private var bezel: Shader? = null
    private var finishRadius = 0f
    private val waves = Path()

    private fun prepareFinish(x: Float, y: Float, radius: Float) {
        if (finishRadius == radius) return
        finishRadius = radius
        bezel = android.graphics.LinearGradient(
            x-radius, y-radius, x+radius, y+radius,
            intArrayOf(0xff101013.toInt(), 0xff48474a.toInt(), 0xff0d0c0e.toInt(),
                0xff040406.toInt(), 0xff101013.toInt(), 0xff39383c.toInt(), 0xff040405.toInt()),
            floatArrayOf(0f, .18f, .31f, .53f, .74f, .84f, 1f), Shader.TileMode.CLAMP)
        goldRing = android.graphics.LinearGradient(
            x + radius * .30f, y - radius * .2f, x + radius * .70f, y + radius * .2f,
            intArrayOf(0xff9c725a.toInt(), 0xffedc5a9.toInt(), 0xffc69272.toInt(),
                0xffecc3a7.toInt(), 0xffb08368.toInt()), null, Shader.TileMode.CLAMP)
        waves.rewind()
        val step = radius * .44f
        for (row in -10..10) {
            val baseline = y + row * radius * .084f
            waves.moveTo(x - 2 * step, baseline)
            for (i in -2..1) {
                val start = x + i * step
                val bend = if (i % 2 == 0) radius * .041f else -radius * .041f
                waves.cubicTo(start + step*.33f, baseline - bend, start + step*.67f,
                    baseline - bend, start + step, baseline)
            }
        }
    }

    private val ringColor = ContextCompat.getColor(context, R.color.dial_ring)
    private val ringEdgeColor = ContextCompat.getColor(context, R.color.complication_border)
    private val tickColor = ContextCompat.getColor(context, R.color.text_secondary)
    private val textPrimary = ContextCompat.getColor(context, R.color.text_primary)
    private val textSecondary = ContextCompat.getColor(context, R.color.text_secondary)
    private val warningColor = ContextCompat.getColor(context, R.color.accent_red)
    private val ambientTextColor = ContextCompat.getColor(context, R.color.ambient_text)
    private val ambientDimColor = ContextCompat.getColor(context, R.color.ambient_dim)

    private val condensedBold: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val condensed: Typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = condensedBold
    }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = condensedBold
    }
    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = condensed
        letterSpacing = 0.10f
    }
    private val secondsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val moonDataSource = ComponentName(context, MoonPhaseDataSourceService::class.java)
    private val heartRateDataSource =
        ComponentName(context, HeartRateDataSourceService::class.java)
    private val heartIcon = ContextCompat.getDrawable(context, R.drawable.ic_heart)
    private val complicationBackground =
        ContextCompat.getColor(context, R.color.complication_background)
    private val moonLitColor = ContextCompat.getColor(context, R.color.moon_lit)
    private val moonShadowColor = ContextCompat.getColor(context, R.color.moon_shadow)
    private val subDialFaceColor = ContextCompat.getColor(context, R.color.subdial_face)
    private val subDialGrooveColor = ContextCompat.getColor(context, R.color.subdial_groove)
    private val subDialMarkColor = ContextCompat.getColor(context, R.color.subdial_mark)

    // The scrim gradient only changes when the dial size does.
    private var scrimShader: Shader? = null
    private var scrimRadius = -1f

    // Reused every frame - avoid frame-local paths.
    private val indexPath = Path()
    private val arcBounds = RectF()

    /** Last heading drawn; ambient keeps showing it rather than snapping north. */
    private var frozenHeading = 0f

    private var moonBitmap: android.graphics.Bitmap? = null
    private var moonHour = -1L
    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var lastTap = -1000L
    private var cachedMinute = Long.MIN_VALUE
    private var clockText = ""
    private var dateText = ""

    init {
        for (slot in complicationSlotsManager.complicationSlots.values) {
            scope.launch { slot.complicationData.collect { updateSensorSubscription() } }
        }
        scope.launch {
            styleRepository.userStyle.collect { userStyle ->
                settings = DialStyle.read(userStyle)
                accentColor = ContextCompat.getColor(context, settings.accent.colorRes)
                updateSensorSubscription()
                invalidate()
            }
        }
        scope.launch { faceState.isVisible.collect { updateSensorSubscription() } }
        scope.launch { faceState.isAmbient.collect { updateSensorSubscription() } }
    }

    override suspend fun createSharedAssets(): CompassSharedAssets = CompassSharedAssets()

    override fun onDestroy() {
        heading.stop()
        heartRate.stop()
        scope.cancel()
        super.onDestroy()
    }

    /**
     * Taps that land on an enabled complication are handled by the framework, so anything reaching
     * here is either the chronograph sub-dial or bare dial.
     */
    fun onTap(x: Int, y: Int) {
        if (settings.rightDial != RightDial.CHRONOGRAPH) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastTap < 250L) return

        val bounds = screenBounds
        val radius = min(bounds.width(), bounds.height()) / 2f
        val subDialX = bounds.left + Slots.RIGHT_BOUNDS.centerX() * bounds.width()
        val subDialY = bounds.top + Slots.RIGHT_BOUNDS.centerY() * bounds.height()
        val subDialRadius = Slots.RIGHT_BOUNDS.width() * bounds.width() / 2f

        when {
            hypot(x - subDialX, y - subDialY) <= subDialRadius -> chronograph.startStop()
            chronograph.isActive && !chronograph.isRunning &&
                kotlin.math.abs(x - bounds.exactCenterX()) < radius * 0.48f &&
                y.toFloat() in (bounds.exactCenterY() - radius * 0.61f)..(bounds.exactCenterY() - radius * 0.17f) ->
                chronograph.reset()

            else -> return
        }
        lastTap = now
        updateSensorSubscription()
        invalidate()
    }

    /**
     * The magnetometer is only worth running while the compass is the thing on screen: not in
     * ambient, not while the tachymeter has taken the bezel over.
     */
    private fun updateSensorSubscription() {
        val awake = !faceState.isHeadless && faceState.isVisible.value == true && faceState.isAmbient.value != true

        if (awake && !showsTachymeter()) heading.start() else heading.stop()
        // Same deal for the heart rate sensor: only while a dial is actually showing it.
        if (awake && hasLiveHeartRateDial()) heartRate.start() else heartRate.stop()
    }

    /** True when a visible dial is fed by our own heart rate provider. */
    private fun hasLiveHeartRateDial(): Boolean =
        complicationSlotsManager.complicationSlots.values.any {
            it.enabled && it.complicationData.value.dataSource == heartRateDataSource
        }

    private fun showsTachymeter(): Boolean =
        settings.rightDial == RightDial.CHRONOGRAPH && chronograph.isRunning

    override fun render(
        canvas: Canvas,
        bounds: Rect,
        zonedDateTime: ZonedDateTime,
        sharedAssets: CompassSharedAssets,
    ) {
        val ambient = renderParameters.drawMode == DrawMode.AMBIENT
        val interval = if (showsTachymeter() && !ambient) 50L else 1000L
        if (interactiveDrawModeUpdateDelayMillis != interval) interactiveDrawModeUpdateDelayMillis = interval
        canvas.drawColor(Color.BLACK)

        val size = min(bounds.width(), bounds.height()).toFloat()
        val radius = size / 2f
        var centreX = bounds.exactCenterX()
        var centreY = bounds.exactCenterY()

        // Burn-in mitigation: drift the dial by a couple of pixels through the hour.
        if (ambient && faceState.hasBurnInProtection) {
            val drift = (zonedDateTime.minute % 4) - 1.5f
            centreX += drift * size * 0.004f
            centreY += drift * size * 0.004f
        }

        if (!ambient) frozenHeading = heading.headingDegrees
        val chronoMode = settings.rightDial == RightDial.CHRONOGRAPH
        val chronoElapsed = if (chronoMode) chronograph.elapsedMillis() else 0L

        if (renderParameters.watchFaceLayers.contains(WatchFaceLayer.BASE)) {
            if (showsTachymeter()) {
                drawTachymeter(canvas, centreX, centreY, radius, ambient)
            } else {
                drawCompassRose(canvas, centreX, centreY, radius, frozenHeading, ambient)
            }
            drawIndex(canvas, centreX, centreY, radius, ambient)

            // The clock's own seconds would fight the chronograph hand for attention.
            if (!ambient && settings.showSecondsArc && !showsTachymeter()) {
                drawSecondsArc(canvas, centreX, centreY, radius, zonedDateTime)
            }
            drawTime(canvas, centreX, centreY, radius, size, zonedDateTime, ambient)
            if (!ambient && !showsTachymeter() && heading.needsCalibration && !chronograph.isActive) {
                drawCalibrationHint(canvas, centreX, centreY, radius, size)
            }
        }

        if (renderParameters.watchFaceLayers.contains(WatchFaceLayer.COMPLICATIONS)) {
            if (!ambient) drawMoonDials(canvas, bounds)
            for (slot in complicationSlotsManager.complicationSlots.values) {
                if (!slot.enabled) continue
                // Draw our own heart rate dial while awake: routing a once-a-second reading
                // through the complication system would arrive throttled and seconds late.
                if (!ambient && slot.complicationData.value.dataSource == heartRateDataSource && HeartRateStore.allowed(context)) {
                    drawHeartRateDial(canvas, slot.computeBounds(bounds))
                    continue
                }
                slot.render(canvas, zonedDateTime, renderParameters)
            }
        }

        if (chronoMode && renderParameters.watchFaceLayers.contains(WatchFaceLayer.BASE)) {
            drawChronoSubDial(canvas, bounds, radius, chronoElapsed, ambient)
            // A sweeping hand is meaningless in ambient, where the face redraws once a minute.
            if (!ambient && chronograph.isRunning) {
                drawChronoSecondsHand(canvas, centreX, centreY, radius, chronoElapsed)
            }
        }
    }

    override fun renderHighlightLayer(
        canvas: Canvas,
        bounds: Rect,
        zonedDateTime: ZonedDateTime,
        sharedAssets: CompassSharedAssets,
    ) {
        canvas.drawColor(Color.TRANSPARENT)
        for (slot in complicationSlotsManager.complicationSlots.values) {
            if (slot.enabled) slot.renderHighlightLayer(canvas, zonedDateTime, renderParameters)
        }
    }

    /**
     * Fills any dial showing this app's moon phase with the moon itself, at the dial's full size,
     * so the complication's percentage lands on top of it. Drawn before the complications so the
     * text stays on top, and only for slots actually fed by our own data source - a dial the user
     * has pointed at something else is left alone.
     */
    private fun drawMoonDials(canvas: Canvas, bounds: Rect) {
        for (slot in complicationSlotsManager.complicationSlots.values) {
            if (!slot.enabled) continue
            if (slot.complicationData.value.dataSource != moonDataSource) continue

            val slotBounds = slot.computeBounds(bounds)
            val centreX = slotBounds.exactCenterX()
            val centreY = slotBounds.exactCenterY()
            val radius = min(slotBounds.width(), slotBounds.height()) / 2f

            val hour = System.currentTimeMillis() / 3_600_000L
            val diameter = (radius * 2).toInt()
            if (diameter <= 0) continue
            if (moonBitmap?.width != diameter || moonHour != hour) {
                moonHour = hour
                val bitmap = android.graphics.Bitmap.createBitmap(diameter, diameter, android.graphics.Bitmap.Config.ARGB_8888)
                MoonPhase.drawDisc(Canvas(bitmap), radius, radius, radius,
                    MoonPhase.phaseFraction(System.currentTimeMillis()), moonLitColor, moonShadowColor)
                moonBitmap = bitmap
            }
            canvas.drawBitmap(requireNotNull(moonBitmap), centreX - radius, centreY - radius, imagePaint)
            if (radius != scrimRadius) {
                scrimShader = RadialGradient(
                    0f,
                    0f,
                    radius,
                    intArrayOf(SCRIM_CENTRE_COLOR, Color.TRANSPARENT),
                    floatArrayOf(0.32f, 1f),
                    Shader.TileMode.CLAMP,
                )
                scrimRadius = radius
            }
            val checkpoint = canvas.save()
            canvas.translate(centreX, centreY)
            scrimPaint.shader = scrimShader
            canvas.drawCircle(0f, 0f, radius, scrimPaint)
            canvas.restoreToCount(checkpoint)
        }
    }

    /**
     * The heart rate dial, painted to match what the complication renderer would have drawn, but
     * from the live sensor. Falls back to the last stored reading while the sensor warms up, so
     * the dial shows a number rather than a dash the moment you raise your wrist.
     */
    private fun drawHeartRateDial(canvas: Canvas, slotBounds: Rect) {
        val centreX = slotBounds.exactCenterX()
        val centreY = slotBounds.exactCenterY()
        val dialRadius = min(slotBounds.width(), slotBounds.height()) / 2f

        fillPaint.color = if (classic) subDialFaceColor else complicationBackground
        canvas.drawCircle(centreX, centreY, dialRadius, fillPaint)
        strokePaint.color = ringEdgeColor
        strokePaint.strokeWidth = dialRadius * 0.020f
        canvas.drawCircle(centreX, centreY, dialRadius - dialRadius * 0.010f, strokePaint)

        heartIcon?.let { icon ->
            val half = (dialRadius * HEART_ICON_SIZE / 2f).toInt()
            val iconY = (centreY - dialRadius * HEART_ICON_OFFSET).toInt()
            icon.setBounds(centreX.toInt() - half, iconY - half, centreX.toInt() + half, iconY + half)
            icon.setTint(if (classic) 0xffda263c.toInt() else accentColor)
            icon.draw(canvas)
        }

        val reading = HeartRateStore.latest(context)
        val age = HeartRateStore.ageSeconds(context)
        if (reading != null && age >= 30) {
            labelPaint.color = textSecondary
            labelPaint.textSize = dialRadius * 0.23f
            val stamp = if (age < 60) "<1m ago" else (age / 60).toString() + "m ago"
            canvas.drawText(stamp, centreX, centreY + dialRadius * 0.74f, labelPaint)
        }
        timePaint.style = Paint.Style.FILL
        timePaint.textSize = dialRadius * HEART_TEXT
        timePaint.color = if (reading == null || age >= 30) textSecondary else textPrimary
        canvas.drawText(
            reading?.toString() ?: NO_READING,
            centreX,
            centreY + dialRadius * HEART_TEXT_BASELINE,
            timePaint,
        )
    }

    private fun drawCompassRose(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        bearing: Float,
        ambient: Boolean,
    ) {
        drawRingBand(canvas, centreX, centreY, radius, ambient)

        var degrees = 0
        while (degrees < 360) {
            val major = degrees % 30 == 0
            // Ambient keeps only the coarse marks: fewer lit pixels, less burn-in.
            if (!ambient || major) {
                val screenAngle = degrees - bearing
                tickPaint.strokeWidth = radius * if (major) 0.011f else 0.005f
                tickPaint.color = when {
                    degrees == 0 -> if (ambient) ambientTextColor else if (classic) textPrimary else accentColor
                    ambient -> ambientDimColor
                    major -> textPrimary
                    else -> if (classic) textPrimary else tickColor
                }
                drawTick(
                    canvas,
                    centreX,
                    centreY,
                    screenAngle,
                    radius * TICK_OUTER,
                    radius * if (major) TICK_MAJOR_INNER else TICK_MINOR_INNER,
                )
            }
            degrees += 5
        }

        // Labels are printed on the rose, so they rotate with it like a real bezel insert.
        var labelDegrees = 0
        while (labelDegrees < 360) {
            val cardinal = labelDegrees % 90 == 0
            val text = when {
                cardinal -> CARDINAL_LETTERS[labelDegrees / 90]
                settings.bezel == BezelDetail.FULL -> (labelDegrees / 10).toString()
                else -> null
            }
            if (text != null && (!ambient || cardinal)) {
                labelPaint.textSize = radius * if (cardinal) CARDINAL_TEXT else NUMERAL_TEXT
                labelPaint.color = when {
                    labelDegrees == 0 -> if (ambient) ambientTextColor else if (classic) textPrimary else accentColor
                    ambient -> ambientDimColor
                    cardinal -> textPrimary
                    else -> if (classic) textPrimary else textSecondary
                }
                drawRotatedLabel(canvas, centreX, centreY, radius, labelDegrees - bearing, text)
            }
            labelDegrees += 30
        }
    }

    /**
     * A tachymeter converts elapsed seconds to units per hour: a mark at t seconds reads 3600 / t.
     * The scale is fixed to the case, so unlike the compass it does not rotate.
     */
    private fun drawTachymeter(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        ambient: Boolean,
    ) {
        drawRingBand(canvas, centreX, centreY, radius, ambient)

        // A mark per second from 7 to 60; below 7 seconds the scale crowds into nothing.
        for (seconds in TACHYMETER_MIN_SECONDS..60) {
            val angle = seconds * 6f
            tickPaint.strokeWidth = radius * 0.005f
            tickPaint.color = if (ambient) ambientDimColor else tickColor
            drawTick(canvas, centreX, centreY, angle, radius * TICK_OUTER, radius * TICK_MINOR_INNER)
        }

        for (value in TACHYMETER_VALUES) {
            val angle = 3600f / value * 6f
            tickPaint.strokeWidth = radius * 0.011f
            tickPaint.color = if (ambient) ambientTextColor else textPrimary
            drawTick(canvas, centreX, centreY, angle, radius * TICK_OUTER, radius * TICK_MAJOR_INNER)

            if (!ambient) {
                labelPaint.textSize = radius * NUMERAL_TEXT
                labelPaint.color = if (value == 60) accentColor else textSecondary
                drawRotatedLabel(canvas, centreX, centreY, radius, angle, value.toString())
            }
        }
    }

    private fun drawRingBand(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        ambient: Boolean,
    ) {
        if (!ambient) {
            fillPaint.color = ringColor
            if (classic) {
                prepareFinish(centreX, centreY, radius)
                fillPaint.shader = bezel
            }
            canvas.drawCircle(centreX, centreY, radius * RING_OUTER, fillPaint)
            fillPaint.shader = null
            fillPaint.color = Color.BLACK
            canvas.drawCircle(centreX, centreY, radius * RING_INNER, fillPaint)
            if (classic) {
                strokePaint.strokeWidth = radius * .008f
                strokePaint.color = 0xffa5a2a5.toInt()
                canvas.drawCircle(centreX, centreY, radius * .99f, strokePaint)
                val checkpoint = canvas.save()
                val clip = indexPath
                clip.rewind()
                clip.addCircle(centreX, centreY, radius * .758f, Path.Direction.CW)
                canvas.clipPath(clip)
                strokePaint.color = 0xff1b191d.toInt()
                strokePaint.strokeWidth = radius * .012f
                canvas.drawPath(waves, strokePaint)
                canvas.restoreToCount(checkpoint)
            }
        }
        strokePaint.color = if (ambient) ambientDimColor else ringEdgeColor
        strokePaint.strokeWidth = radius * 0.005f
        canvas.drawCircle(centreX, centreY, radius * RING_INNER, strokePaint)
    }

    private fun drawTick(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        angle: Float,
        outerRadius: Float,
        innerRadius: Float,
    ) {
        canvas.drawLine(
            pointX(centreX, angle, outerRadius),
            pointY(centreY, angle, outerRadius),
            pointX(centreX, angle, innerRadius),
            pointY(centreY, angle, innerRadius),
            tickPaint,
        )
    }

    private fun drawRotatedLabel(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        angle: Float,
        text: String,
    ) {
        canvas.withRotation(angle, centreX, centreY) {
            drawText(
                text,
                centreX,
                centreY - radius * LABEL_RADIUS + labelPaint.textSize * 0.36f,
                labelPaint,
            )
        }
    }

    /** The fixed marker at 12 o'clock that the bezel is read against. */
    private fun drawIndex(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        ambient: Boolean,
    ) {
        indexPath.rewind()
        indexPath.moveTo(centreX, centreY - radius * INDEX_APEX)
        indexPath.lineTo(centreX - radius * 0.042f, centreY - radius * INDEX_BASE)
        indexPath.lineTo(centreX + radius * 0.042f, centreY - radius * INDEX_BASE)
        indexPath.close()

        if (ambient) {
            strokePaint.color = ambientTextColor
            strokePaint.strokeWidth = radius * 0.008f
            canvas.drawPath(indexPath, strokePaint)
        } else {
            fillPaint.color = if (classic) textPrimary else accentColor
            canvas.drawPath(indexPath, fillPaint)
        }
    }

    private fun drawTime(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        size: Float,
        zonedDateTime: ZonedDateTime,
        ambient: Boolean,
    ) {
        timePaint.textSize = size * TIME_TEXT
        timePaint.color = if (ambient) ambientTextColor else textPrimary
        // Burn-in safe ambient: outline the glyphs instead of filling them.
        if (ambient && faceState.hasBurnInProtection) {
            timePaint.style = Paint.Style.STROKE
            timePaint.strokeWidth = size * 0.006f
        } else {
            timePaint.style = Paint.Style.FILL
        }
        val minuteKey = zonedDateTime.toLocalDate().toEpochDay() * 1440 +
            zonedDateTime.hour * 60 + zonedDateTime.minute
        if (cachedMinute != minuteKey) {
            cachedMinute = minuteKey
            val locale = Locale.getDefault()
            clockText = String.format(Locale.US, "%02d:%02d", zonedDateTime.hour, zonedDateTime.minute)
            val weekday = zonedDateTime.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).uppercase(locale).take(3)
            val month = zonedDateTime.month.getDisplayName(TextStyle.SHORT, locale).uppercase(locale).take(3)
            dateText = weekday + "  " + zonedDateTime.dayOfMonth + " " + month
        }
        canvas.drawText(clockText, centreX, centreY - radius * TIME_BASELINE, timePaint)
        datePaint.textSize = size * DATE_TEXT
        datePaint.color = if (ambient) ambientDimColor else textSecondary
        canvas.drawText(dateText, centreX, centreY - radius * DATE_BASELINE, datePaint)
        if (!ambient && settings.rightDial == RightDial.CHRONOGRAPH && chronograph.isActive) {
            val ms = chronograph.elapsedMillis()
            val readout = StopwatchDisplay.format(ms, chronograph.isRunning)
            labelPaint.color = accentColor
            labelPaint.textSize = radius * 0.077f
            val available = radius * 0.46f
            val width = labelPaint.measureText(readout)
            if (width > available) labelPaint.textSize *= available / width
            canvas.drawText(readout, centreX, centreY - radius * 0.096f, labelPaint)
        }
    }

    /** Shown when the magnetometer wants a figure-eight wave before it can be trusted. */
    private fun drawCalibrationHint(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        size: Float,
    ) {
        datePaint.textSize = size * 0.030f
        datePaint.color = warningColor
        canvas.drawText("CALIBRATE", centreX, centreY - radius * 0.100f, datePaint)
    }

    private fun drawSecondsArc(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        zonedDateTime: ZonedDateTime,
    ) {
        val seconds = zonedDateTime.second.toFloat()
        val ringRadius = radius * SECONDS_RADIUS
        arcBounds.set(
            centreX - ringRadius,
            centreY - ringRadius,
            centreX + ringRadius,
            centreY + ringRadius,
        )
        secondsPaint.color = accentColor
        secondsPaint.strokeWidth = radius * 0.008f
        canvas.drawArc(arcBounds, -90f, seconds * 6f, false, secondsPaint)
    }

    /**
     * Elapsed minutes and hours as a two-handed register, in the same circle the 3 o'clock
     * complication would otherwise occupy.
     */
    private fun drawChronoSubDial(
        canvas: Canvas,
        bounds: Rect,
        radius: Float,
        elapsedMillis: Long,
        ambient: Boolean,
    ) {
        val centreX = bounds.left + Slots.RIGHT_BOUNDS.centerX() * bounds.width()
        val centreY = bounds.top + Slots.RIGHT_BOUNDS.centerY() * bounds.height()
        val dialRadius = Slots.RIGHT_BOUNDS.width() * bounds.width() / 2f

        if (!ambient) {
            // A recessed face, ringed by the accent, the way a chronograph register is inset into
            // the dial. The rest of this method reads as a small clock: a mark for every minute,
            // longer ones every five, and numerals at the quarters.
            fillPaint.color = subDialFaceColor
            canvas.drawCircle(centreX, centreY, dialRadius, fillPaint)

            strokePaint.color = subDialGrooveColor
            strokePaint.strokeWidth = radius * 0.0022f
            var groove = dialRadius * SUBDIAL_GROOVE_FIRST
            while (groove < dialRadius * SUBDIAL_GROOVE_LAST) {
                canvas.drawCircle(centreX, centreY, groove, strokePaint)
                groove += dialRadius * SUBDIAL_GROOVE_STEP
            }

            strokePaint.color = accentColor
            strokePaint.strokeWidth = dialRadius * if (classic) .254f else SUBDIAL_RING_WIDTH
            if (classic) strokePaint.shader = goldRing
            canvas.drawCircle(centreX, centreY, dialRadius * (if (classic) .868f else SUBDIAL_RING_RADIUS), strokePaint)
            strokePaint.shader = null
        } else {
            strokePaint.color = ambientDimColor
            strokePaint.strokeWidth = radius * 0.004f
            canvas.drawCircle(centreX, centreY, dialRadius, strokePaint)
        }

        // One tick per minute is what makes 1, 2 and 3 minutes tell apart at a glance.
        for (minute in 0 until 60) {
            val major = minute % 5 == 0
            if (ambient && !major) continue
            if (classic && !ambient && (minute % 15 !in 2..13)) continue
            tickPaint.strokeWidth = dialRadius * if (classic) (if (major) .033f else .018f) else if (major) 0.075f else 0.040f
            tickPaint.color = when {
                ambient -> ambientDimColor
                // Dark marks on the accent ring, which is the light part of the register.
                else -> subDialMarkColor
            }
            drawTick(
                canvas,
                centreX,
                centreY,
                minute * 6f,
                dialRadius * SUBDIAL_TICK_OUTER,
                dialRadius * if (major) SUBDIAL_TICK_MAJOR_INNER else SUBDIAL_TICK_MINOR_INNER,
            )
        }

        if (!ambient) {
            labelPaint.textSize = dialRadius * if (classic) .215f else SUBDIAL_NUMERAL_TEXT
            labelPaint.color = if (classic) subDialMarkColor else textPrimary
            val labelRadius = dialRadius * if (classic) .867f else SUBDIAL_NUMERAL_RADIUS
            for (quarter in SUBDIAL_NUMERALS.indices) {
                val angle = quarter * 90f
                canvas.drawText(
                    SUBDIAL_NUMERALS[quarter],
                    pointX(centreX, angle, labelRadius),
                    pointY(centreY, angle, labelRadius) +
                        labelPaint.textSize * 0.35f,
                    labelPaint,
                )
            }
        }

        val totalMinutes = elapsedMillis / 60_000.0
        val minuteAngle = (totalMinutes % 60.0).toFloat() * 6f
        val hourAngle = ((totalMinutes / 60.0) % 12.0).toFloat() * 30f

        handPaint.color = if (ambient) ambientTextColor else if (classic) steel else textPrimary
        handPaint.strokeWidth = dialRadius * 0.085f
        drawHand(canvas, centreX, centreY, hourAngle, dialRadius * 0.42f)

        handPaint.strokeWidth = dialRadius * 0.055f
        drawHand(canvas, centreX, centreY, minuteAngle, dialRadius * 0.70f)

        fillPaint.color = if (ambient) ambientTextColor else if (classic) textPrimary else accentColor
        canvas.drawCircle(centreX, centreY, dialRadius * 0.075f, fillPaint)
    }


    /** The chronograph's seconds, read against the main dial like a real chronograph. */
    private fun drawChronoSecondsHand(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        elapsedMillis: Long,
    ) {
        val seconds = (elapsedMillis % 60_000L) / 1000f
        val angle = seconds * 6f

        handPaint.color = accentColor
        handPaint.strokeWidth = radius * 0.023f
        canvas.drawLine(
            pointX(centreX, angle, radius * 0.887f),
            pointY(centreY, angle, radius * 0.887f),
            pointX(centreX, angle, radius * CHRONO_HAND_LENGTH),
            pointY(centreY, angle, radius * CHRONO_HAND_LENGTH),
            handPaint,
        )

    }

    private fun drawHand(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        angle: Float,
        length: Float,
    ) {
        canvas.drawLine(
            centreX,
            centreY,
            pointX(centreX, angle, length),
            pointY(centreY, angle, length),
            handPaint,
        )
    }

    private fun pointX(centreX: Float, angleDegrees: Float, radius: Float): Float =
        centreX + radius * sin(Math.toRadians(angleDegrees.toDouble())).toFloat()

    private fun pointY(centreY: Float, angleDegrees: Float, radius: Float): Float =
        centreY - radius * cos(Math.toRadians(angleDegrees.toDouble())).toFloat()

    private companion object {
        // Compass motion triggers additional frames.
        const val INTERACTIVE_FRAME_DELAY_MS = 1000L

        // Dial geometry, as fractions of the face radius.
        const val RING_OUTER = 0.995f
        const val RING_INNER = 0.769f
        const val TICK_OUTER = 0.973f
        const val TICK_MINOR_INNER = 0.933f
        const val TICK_MAJOR_INNER = 0.889f
        const val LABEL_RADIUS = 0.831f
        const val INDEX_APEX = 0.747f
        const val INDEX_BASE = 0.667f

        /**
         * The sliver the enlarged dials left behind: between their outer edge (0.760) and the
         * bezel's inner edge (0.769). Any further out and it runs through the cardinal letters.
         */
        const val SECONDS_RADIUS = 0.7655f
        const val CHRONO_HAND_LENGTH = 0.966f


        const val CARDINAL_TEXT = 0.124f
        const val NUMERAL_TEXT = 0.084f

        // Text geometry, as fractions of the face width / radius.
        const val TIME_TEXT = 0.196f
        const val TIME_BASELINE = 0.324f
        const val DATE_TEXT = 0.047f
        const val DATE_BASELINE = 0.191f

        // Chronograph register, as fractions of the register radius.
        const val SUBDIAL_GROOVE_FIRST = 0.14f
        const val SUBDIAL_GROOVE_LAST = 0.62f
        const val SUBDIAL_GROOVE_STEP = 0.085f
        const val SUBDIAL_RING_RADIUS = 0.885f
        const val SUBDIAL_RING_WIDTH = 0.21f
        const val SUBDIAL_TICK_OUTER = 0.975f
        const val SUBDIAL_TICK_MINOR_INNER = 0.885f
        const val SUBDIAL_TICK_MAJOR_INNER = 0.800f
        const val SUBDIAL_NUMERAL_TEXT = 0.32f
        const val SUBDIAL_NUMERAL_RADIUS = 0.55f

        /** Quarters of the register: hours for the hour hand, 0/15/30/45 for the minute hand. */
        val SUBDIAL_NUMERALS = arrayOf("12", "3", "6", "9")

        // Heart rate dial, as fractions of the dial radius.
        const val HEART_ICON_SIZE = 0.34f
        const val HEART_ICON_OFFSET = 0.36f
        const val HEART_TEXT = 0.58f
        const val HEART_TEXT_BASELINE = 0.36f
        const val NO_READING = "--"

        const val TACHYMETER_MIN_SECONDS = 7

        /** Darkening at the centre of a moon dial, fading to nothing at its rim. */
        const val SCRIM_CENTRE_COLOR = 0xdc000000.toInt()

        val CARDINAL_LETTERS = arrayOf("N", "E", "S", "W")

        /** Units per hour, spread evenly enough to stay legible on a small bezel. */
        val TACHYMETER_VALUES =
            intArrayOf(500, 400, 300, 250, 200, 180, 160, 140, 120, 100, 90, 80, 70, 60)
    }
}
