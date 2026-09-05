package com.tacticalcompass.watchface

import android.graphics.RectF

/**
 * Complication slot ids and their bounds, as fractions of the face.
 *
 * Shared between the watch face service (which builds the slots), the style schema (which enables
 * and disables the 3 o'clock slot) and the renderer (which draws the chronograph in the same
 * place), so the geometry only exists once.
 */
object Slots {

    const val RIGHT = 101
    const val BOTTOM = 102
    const val LEFT = 103
    const val RAIN = 104
    const val WEATHER = 105

    /**
     * The three main dials sit on a circle 0.495 of the face radius out, with a radius of 0.265,
     * putting their outer edge at 0.760 - all but touching the bezel's inner edge at 0.769. The
     * seconds arc no longer fits between them and the bezel, so it moved outward into the blank
     * band inside the ring instead.
     */
    val RIGHT_BOUNDS = RectF(0.6150f, 0.3675f, 0.8800f, 0.6325f)
    val BOTTOM_BOUNDS = RectF(0.3675f, 0.6150f, 0.6325f, 0.8800f)
    val LEFT_BOUNDS = RectF(0.1200f, 0.3675f, 0.3850f, 0.6325f)

    /**
     * Chance of rain and weather share what is left of the strip between the left and right
     * dials, which
     * the enlarged dials narrowed to 0.385 - 0.615. They are drawn borderless so they read as dial
     * text rather than as widgets, and only short values fit.
     */
    val RAIN_BOUNDS = RectF(0.3880f, 0.4800f, 0.4985f, 0.6100f)
    val WEATHER_BOUNDS = RectF(0.5015f, 0.4800f, 0.6120f, 0.6100f)
}
