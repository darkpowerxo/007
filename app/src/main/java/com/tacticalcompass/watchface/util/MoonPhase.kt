package com.tacticalcompass.watchface.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor

/**
 * Mean-phase lunar maths. Accurate to a few hours, which is far finer than the phase name or the
 * illumination percentage can show, and it needs no network or location.
 */
object MoonPhase {

    /** Mean synodic month in days. */
    private const val SYNODIC_MONTH = 29.530588853

    /** A known new moon: 2000-01-06T18:14Z. */
    private const val REFERENCE_NEW_MOON_MILLIS = 947_182_440_000L

    /** How much of the disc still shows on the shadowed side. */
    private const val SHADOWED_ALPHA = 62

    private const val MARIA_ALPHA = 78

    /** Shading the seas onto an opaque dial, rather than punching them out of a bitmap. */
    private const val MARIA_SHADE_ALPHA = 46

    /** Offsets from the centre in units of the radius, plus a radius of their own. */
    private val MARIA = listOf(
        Triple(-0.30f, -0.34f, 0.26f),
        Triple(0.18f, -0.44f, 0.17f),
        Triple(0.34f, 0.06f, 0.21f),
        Triple(-0.12f, 0.36f, 0.19f),
        Triple(-0.46f, 0.16f, 0.13f),
        Triple(0.10f, 0.14f, 0.11f),
    )

    private val PHASE_NAMES = arrayOf(
        "New Moon",
        "Waxing Crescent",
        "First Quarter",
        "Waxing Gibbous",
        "Full Moon",
        "Waning Gibbous",
        "Last Quarter",
        "Waning Crescent",
    )

    /** Position in the lunar cycle: 0.0 new, 0.25 first quarter, 0.5 full, 0.75 last quarter. */
    fun phaseFraction(epochMillis: Long): Double {
        val days = (epochMillis - REFERENCE_NEW_MOON_MILLIS) / 86_400_000.0
        val fraction = (days / SYNODIC_MONTH) % 1.0
        return if (fraction < 0) fraction + 1.0 else fraction
    }

    /** Lit fraction of the disc, 0.0 (new) to 1.0 (full). */
    fun illumination(phaseFraction: Double): Double = (1.0 - cos(2.0 * PI * phaseFraction)) / 2.0

    fun name(phaseFraction: Double): String =
        PHASE_NAMES[(floor(phaseFraction * 8.0 + 0.5).toInt()) % 8]

    /**
     * Renders the whole lunar disc as a white-on-transparent bitmap, suitable for a monochromatic
     * complication image (the system tints it to match the watch face).
     *
     * The full disc is always drawn, faint, so the moon keeps its shape through every phase; the
     * illuminated portion is then painted over it at full strength. Maria are punched out of both
     * so the disc reads as the moon rather than as a plain circle.
     */
    fun renderIcon(sizePx: Int): Bitmap = renderIcon(sizePx, phaseFraction(System.currentTimeMillis()))

    fun renderIcon(sizePx: Int, phaseFraction: Double): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val centre = sizePx / 2f
        val radius = centre - sizePx * 0.04f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // The unlit side: present, but dim enough to read as shadow.
        paint.color = Color.WHITE
        paint.alpha = SHADOWED_ALPHA
        canvas.drawCircle(centre, centre, radius, paint)

        paint.alpha = 255
        canvas.drawPath(litRegion(centre, centre, radius, phaseFraction), paint)

        drawMaria(canvas, centre, radius)
        return bitmap
    }

    /**
     * Draws the moon straight onto a canvas at full size, in real lunar greys rather than as a
     * tintable silhouette. Used by the watch face itself, where the disc fills the dial and the
     * illumination percentage sits on top of it.
     */
    fun drawDisc(
        canvas: Canvas,
        centreX: Float,
        centreY: Float,
        radius: Float,
        phaseFraction: Double,
        litColor: Int,
        shadowColor: Int,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        paint.color = shadowColor
        canvas.drawCircle(centreX, centreY, radius, paint)

        paint.color = litColor
        canvas.drawPath(litRegion(centreX, centreY, radius, phaseFraction), paint)

        // Drawing straight onto the dial rules out the alpha-punching the bitmap uses - that
        // would cut through the watch face underneath - so the seas are shaded inside a clip.
        val checkpoint = canvas.save()
        canvas.clipPath(Path().apply { addCircle(centreX, centreY, radius, Path.Direction.CW) })
        paint.color = Color.BLACK
        paint.alpha = MARIA_SHADE_ALPHA
        for ((offsetX, offsetY, size) in MARIA) {
            canvas.drawCircle(
                centreX + radius * offsetX,
                centreY + radius * offsetY,
                radius * size,
                paint,
            )
        }
        canvas.restoreToCount(checkpoint)
    }

    /** The illuminated part of the disc for a given phase. */
    private fun litRegion(
        centreX: Float,
        centreY: Float,
        radius: Float,
        phaseFraction: Double,
    ): Path {
        val bounds = RectF(centreX - radius, centreY - radius, centreX + radius, centreY + radius)

        // cos(2*pi*phase) is +1 at new moon and -1 at full, and also gives the width of the
        // terminator ellipse; its sign says whether that ellipse is cut out or added.
        val terminator = cos(2.0 * PI * phaseFraction).toFloat()
        val waxing = phaseFraction < 0.5

        val halfDisc = Path().apply {
            // Waxing moons are lit on the right in the northern hemisphere.
            addArc(bounds, if (waxing) -90f else 90f, 180f)
            close()
        }
        val ellipse = Path().apply {
            addOval(
                RectF(
                    centreX - radius * abs(terminator),
                    centreY - radius,
                    centreX + radius * abs(terminator),
                    centreY + radius,
                ),
                Path.Direction.CW,
            )
        }

        return Path().apply {
            if (terminator > 0f) {
                // Crescent: the terminator eats into the lit half.
                op(halfDisc, ellipse, Path.Op.DIFFERENCE)
            } else {
                // Gibbous: the terminator bulges past the lit half.
                op(halfDisc, ellipse, Path.Op.UNION)
            }
        }
    }

    /**
     * Punches the dark seas out of whatever is underneath, so they darken the lit face and the
     * shadowed face alike instead of being painted on top of one of them.
     */
    private fun drawMaria(canvas: Canvas, centre: Float, radius: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        for ((offsetX, offsetY, size) in MARIA) {
            paint.alpha = MARIA_ALPHA
            canvas.drawCircle(
                centre + radius * offsetX,
                centre + radius * offsetY,
                radius * size,
                paint,
            )
        }
    }
}
