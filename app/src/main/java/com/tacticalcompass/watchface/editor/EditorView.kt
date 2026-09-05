package com.tacticalcompass.watchface.editor

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * The customisation screen, laid out the way Wear OS watch face editors are: the live watch face
 * fills the screen, one category at a time sits on top of it, and you swipe sideways to move
 * between categories.
 *
 * Colours appear as swatches on an arc down the right edge, following the bezel. Other categories
 * list their options in the same place as text. Complications are edited by tapping the dial you
 * want on the preview itself, which is both more discoverable and less fiddly than a list of
 * buttons on a round screen.
 */
class EditorView(context: Context) : View(context) {

    interface Listener {
        fun onOptionSelected(pageIndex: Int, optionIndex: Int)
        fun onPreviewTapped(x: Int, y: Int)
    }

    sealed class Page(val title: String) {
        /** A style setting: swatches when [colours] is set, otherwise a list of labels. */
        class Options(
            title: String,
            val labels: List<String>,
            val colours: List<Int>?,
            var selected: Int,
        ) : Page(title)

        /** Tap a dial on the preview to change what it shows. */
        class Complications(title: String, val hint: String) : Page(title)
    }

    var pages: List<Page> = emptyList()
        set(value) {
            field = value
            if (currentPage >= value.size) currentPage = 0
            invalidate()
        }

    var preview: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Fractional bounds of the dials that can be retargeted, drawn as hints on the preview. */
    var complicationTargets: List<RectF> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    var currentPage = 0
        private set

    var listener: Listener? = null

    init {
        // Rotary events (the rotating bezel / crown) only reach a focused view.
        isFocusable = true
        isFocusableInTouchMode = true
    }

    /** Called by the activity, which sees horizontal gestures before the dismiss layer eats them. */
    fun changePageBy(delta: Int) = changePage(delta)

    /** The rotating bezel steps through the options on the current page. */
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_SCROLL ||
            !event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
        ) {
            return super.onGenericMotionEvent(event)
        }

        val page = pages.getOrNull(currentPage) as? Page.Options
            ?: return super.onGenericMotionEvent(event)
        val scroll = event.getAxisValue(MotionEvent.AXIS_SCROLL)
        if (scroll == 0f) return true

        val next = (page.selected + if (scroll > 0) 1 else -1).mod(page.labels.size)
        page.selected = next
        listener?.onOptionSelected(currentPage, next)
        invalidate()
        return true
    }

    private val previewDestination = Rect()
    private val chipBounds = RectF()
    private val targetBounds = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(event: MotionEvent): Boolean = true

            override fun onSingleTapUp(event: MotionEvent): Boolean {
                performClick()
                handleTap(event.x, event.y)
                return true
            }

        },
    )

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Leave the left edge to the system so swipe-to-dismiss still works.
        if (event.actionMasked == MotionEvent.ACTION_DOWN && event.x < width * EDGE_FRACTION) {
            return false
        }
        return gestureDetector.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun changePage(delta: Int) {
        if (pages.isEmpty()) return
        currentPage = (currentPage + delta).mod(pages.size)
        invalidate()
    }

    private fun handleTap(x: Float, y: Float) {
        val page = pages.getOrNull(currentPage) ?: return
        if (page is Page.Options) {
            val hit = optionAt(page, x, y)
            if (hit != null) {
                page.selected = hit
                listener?.onOptionSelected(currentPage, hit)
                invalidate()
                return
            }
        }
        if (page is Page.Complications) {
            listener?.onPreviewTapped(x.toInt(), y.toInt())
        }
    }

    private fun optionAt(page: Page.Options, x: Float, y: Float): Int? {
        val size = min(width, height).toFloat()
        for (index in page.labels.indices) {
            val (optionX, optionY) = optionCentre(page, index, size)
            if (hypot(x - optionX, y - optionY) <= size * TOUCH_RADIUS) return index
        }
        return null
    }

    /** Options sit on an arc down the right edge, following the curve of the case. */
    private fun optionCentre(page: Page.Options, index: Int, size: Float): Pair<Float, Float> {
        val centreX = width / 2f
        val centreY = height / 2f
        val count = page.labels.size
        val spacing = if (count > 6) ARC_SPACING_TIGHT else ARC_SPACING
        val angle = 90f - (count - 1) * spacing / 2f + index * spacing
        val radians = Math.toRadians(angle.toDouble())
        val radius = size * ARC_RADIUS
        return Pair(
            centreX + radius * sin(radians).toFloat(),
            centreY - radius * cos(radians).toFloat(),
        )
    }

    override fun onDraw(canvas: Canvas) {
        val size = min(width, height).toFloat()
        canvas.drawColor(Color.BLACK)

        preview?.let { bitmap ->
            previewDestination.set(
                ((width - size) / 2f).toInt(),
                ((height - size) / 2f).toInt(),
                ((width + size) / 2f).toInt(),
                ((height + size) / 2f).toInt(),
            )
            canvas.drawBitmap(bitmap, null, previewDestination, null)
        }

        val page = pages.getOrNull(currentPage) ?: return

        if (page is Page.Complications) {
            drawComplicationTargets(canvas, size)
            drawHint(canvas, size, page.hint)
        }

        drawPageIndicator(canvas, size)
        drawTitleChip(canvas, size, page.title)

        if (page is Page.Options) {
            if (page.colours != null) {
                drawSwatches(canvas, size, page)
            } else {
                drawLabels(canvas, size, page)
            }
        }
    }

    private fun drawPageIndicator(canvas: Canvas, size: Float) {
        if (pages.size < 2) return
        val radius = size * 0.011f
        val spacing = size * 0.045f
        val totalWidth = (pages.size - 1) * spacing
        val startX = width / 2f - totalWidth / 2f
        val y = size * 0.075f
        for (index in pages.indices) {
            fillPaint.color = if (index == currentPage) Color.WHITE else INDICATOR_INACTIVE
            canvas.drawCircle(startX + index * spacing, y, radius, fillPaint)
        }
    }

    private fun drawTitleChip(canvas: Canvas, size: Float, title: String) {
        chipPaint.textSize = size * 0.058f
        val textWidth = chipPaint.measureText(title)
        val paddingX = size * 0.055f
        val chipHeight = size * 0.105f
        val centreY = size * 0.155f

        chipBounds.set(
            width / 2f - textWidth / 2f - paddingX,
            centreY - chipHeight / 2f,
            width / 2f + textWidth / 2f + paddingX,
            centreY + chipHeight / 2f,
        )
        fillPaint.color = CHIP_BACKGROUND
        canvas.drawRoundRect(chipBounds, chipHeight / 2f, chipHeight / 2f, fillPaint)

        chipPaint.color = Color.WHITE
        canvas.drawText(
            title,
            width / 2f,
            centreY + chipPaint.textSize * 0.35f,
            chipPaint,
        )
    }

    private fun drawSwatches(canvas: Canvas, size: Float, page: Page.Options) {
        val colours = page.colours ?: return
        for (index in colours.indices) {
            val (x, y) = optionCentre(page, index, size)
            val selected = index == page.selected
            val radius = size * if (selected) SWATCH_RADIUS_SELECTED else SWATCH_RADIUS

            fillPaint.color = colours[index]
            canvas.drawCircle(x, y, radius, fillPaint)

            if (selected) {
                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = size * 0.008f
                canvas.drawCircle(x, y, radius + size * 0.018f, strokePaint)
            }
        }
    }

    private fun drawLabels(canvas: Canvas, size: Float, page: Page.Options) {
        labelPaint.textSize = size * 0.052f
        for (index in page.labels.indices) {
            val (_, y) = optionCentre(page, index, size)
            val selected = index == page.selected
            labelPaint.color = if (selected) Color.WHITE else LABEL_INACTIVE
            labelPaint.textSize = size * if (selected) 0.058f else 0.048f
            canvas.drawText(
                page.labels[index],
                width - size * 0.075f,
                y + labelPaint.textSize * 0.35f,
                labelPaint,
            )
            if (selected) {
                fillPaint.color = Color.WHITE
                canvas.drawCircle(width - size * 0.040f, y, size * 0.010f, fillPaint)
            }
        }
    }

    private fun drawComplicationTargets(canvas: Canvas, size: Float) {
        val left = (width - size) / 2f
        val top = (height - size) / 2f
        strokePaint.color = TARGET_OUTLINE
        strokePaint.strokeWidth = size * 0.007f
        for (target in complicationTargets) {
            targetBounds.set(
                left + target.left * size,
                top + target.top * size,
                left + target.right * size,
                top + target.bottom * size,
            )
            val radius = targetBounds.height() / 2f
            canvas.drawRoundRect(targetBounds, radius, radius, strokePaint)
        }
    }

    private fun drawHint(canvas: Canvas, size: Float, hint: String) {
        hintPaint.textSize = size * 0.044f
        hintPaint.color = LABEL_INACTIVE
        canvas.drawText(hint, width / 2f, height - size * 0.125f, hintPaint)
    }

    private companion object {
        const val ARC_RADIUS = 0.400f
        const val ARC_SPACING = 17f
        const val ARC_SPACING_TIGHT = 13f
        const val SWATCH_RADIUS = 0.030f
        const val SWATCH_RADIUS_SELECTED = 0.034f
        const val TOUCH_RADIUS = 0.070f
        const val EDGE_FRACTION = 0.12f

        const val CHIP_BACKGROUND = 0xFF1A73E8.toInt()
        const val INDICATOR_INACTIVE = 0xFF5F6368.toInt()
        const val LABEL_INACTIVE = 0xFF9AA0A6.toInt()
        const val TARGET_OUTLINE = 0x99FFFFFF.toInt()
    }
}
