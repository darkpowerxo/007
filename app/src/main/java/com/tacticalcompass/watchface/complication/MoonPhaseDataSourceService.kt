package com.tacticalcompass.watchface.complication

import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.MonochromaticImageComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.SmallImage
import androidx.wear.watchface.complications.data.SmallImageComplicationData
import androidx.wear.watchface.complications.data.SmallImageType
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.tacticalcompass.watchface.util.MoonPhase
import kotlin.math.roundToInt

/**
 * Wear OS ships no system data source for lunar phase, so the watch face brings its own. It is a
 * normal complication provider: any watch face on the device can use it, and the 6 o'clock slot
 * merely defaults to it.
 */
class MoonPhaseDataSourceService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        // A waxing gibbous shows both a name and a partial disc, so the picker preview is legible.
        build(type, phaseFraction = 0.36)

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? =
        build(request.complicationType, MoonPhase.phaseFraction(System.currentTimeMillis()))

    private fun build(type: ComplicationType, phaseFraction: Double): ComplicationData? {
        val illuminationPercent = (MoonPhase.illumination(phaseFraction) * 100).roundToInt()
        val phaseName = MoonPhase.name(phaseFraction)
        val description = PlainComplicationText.Builder("$phaseName, $illuminationPercent% lit").build()
        val icon = Icon.createWithBitmap(MoonPhase.renderIcon(ICON_SIZE_PX, phaseFraction))

        return when (type) {
            // Deliberately text only. This watch face draws the disc itself, full size, with the
            // percentage over the top; an icon here would be shrunk and stacked above the text
            // instead. Consumers wanting a picture can ask for one of the image types below.
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
                PlainComplicationText.Builder("$illuminationPercent%").build(),
                description,
            ).build()

            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                illuminationPercent.toFloat(),
                0f,
                100f,
                description,
            )
                .setText(PlainComplicationText.Builder("$illuminationPercent%").build())
                .setMonochromaticImage(MonochromaticImage.Builder(icon).build())
                .build()

            ComplicationType.MONOCHROMATIC_IMAGE -> MonochromaticImageComplicationData.Builder(
                MonochromaticImage.Builder(icon).build(),
                description,
            ).build()

            ComplicationType.SMALL_IMAGE -> SmallImageComplicationData.Builder(
                SmallImage.Builder(icon, SmallImageType.ICON).build(),
                description,
            ).build()

            else -> null
        }
    }

    private companion object {
        const val ICON_SIZE_PX = 96
    }
}
