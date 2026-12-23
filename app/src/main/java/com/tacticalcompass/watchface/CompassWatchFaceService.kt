package com.tacticalcompass.watchface

import android.content.ComponentName
import android.view.SurfaceHolder
import androidx.wear.watchface.CanvasComplicationFactory
import androidx.wear.watchface.CanvasType
import androidx.wear.watchface.ComplicationSlot
import androidx.wear.watchface.ComplicationSlotsManager
import androidx.wear.watchface.TapEvent
import androidx.wear.watchface.TapType
import androidx.wear.watchface.WatchFace
import androidx.wear.watchface.WatchFaceService
import androidx.wear.watchface.WatchFaceType
import androidx.wear.watchface.WatchState
import androidx.wear.watchface.complications.ComplicationSlotBounds
import androidx.wear.watchface.complications.DefaultComplicationDataSourcePolicy
import androidx.wear.watchface.complications.SystemDataSources
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.rendering.CanvasComplicationDrawable
import androidx.wear.watchface.complications.rendering.ComplicationDrawable
import androidx.wear.watchface.style.CurrentUserStyleRepository
import androidx.wear.watchface.style.UserStyleSchema
import com.tacticalcompass.watchface.chrono.Chronograph
import com.tacticalcompass.watchface.complication.ComplicationDiscovery
import com.tacticalcompass.watchface.complication.HeartRateDataSourceService
import com.tacticalcompass.watchface.complication.MoonPhaseDataSourceService
import com.tacticalcompass.watchface.render.CompassRenderer
import com.tacticalcompass.watchface.render.DialStyle

/**
 * Digital 24 hour time under a compass bezel, with a chronograph at 3 o'clock, moon phase at 6,
 * heart rate at 9, and chance of rain and weather across the middle.
 */
class CompassWatchFaceService : WatchFaceService() {

    override fun createUserStyleSchema(): UserStyleSchema =
        UserStyleSchema(DialStyle.createSettings(resources))

    override fun createComplicationSlotsManager(
        currentUserStyleRepository: CurrentUserStyleRepository,
    ): ComplicationSlotsManager {
        val dialFactory = complicationFactory(R.drawable.complication_style)
        val centreFactory = complicationFactory(R.drawable.complication_style_centre)

        val right = ComplicationSlot.createRoundRectComplicationSlotBuilder(
            Slots.RIGHT,
            dialFactory,
            SUPPORTED_TYPES,
            DefaultComplicationDataSourcePolicy(
                SystemDataSources.DATA_SOURCE_STEP_COUNT,
                ComplicationType.SHORT_TEXT,
            ),
            ComplicationSlotBounds(Slots.RIGHT_BOUNDS),
        )
            .setNameResourceId(R.string.complication_right)
            // Off by default: the chronograph owns this dial until the user says otherwise.
            .setEnabled(false)
            .build()

        val bottom = ComplicationSlot.createRoundRectComplicationSlotBuilder(
            Slots.BOTTOM,
            dialFactory,
            SUPPORTED_TYPES,
            DefaultComplicationDataSourcePolicy(
                ComponentName(applicationContext, MoonPhaseDataSourceService::class.java),
                ComplicationType.SHORT_TEXT,
                SystemDataSources.DATA_SOURCE_WATCH_BATTERY,
                ComplicationType.SHORT_TEXT,
            ),
            ComplicationSlotBounds(Slots.BOTTOM_BOUNDS),
        )
            .setNameResourceId(R.string.complication_bottom)
            .build()

        val left = ComplicationSlot.createRoundRectComplicationSlotBuilder(
            Slots.LEFT,
            dialFactory,
            SUPPORTED_TYPES,
            // Our own Health Services provider, rather than a vendor health app that only reports
            // a number when it happens to have measured one.
            DefaultComplicationDataSourcePolicy(
                ComponentName(applicationContext, HeartRateDataSourceService::class.java),
                ComplicationType.SHORT_TEXT,
                SystemDataSources.NO_DATA_SOURCE,
                ComplicationType.SHORT_TEXT,
            ),
            ComplicationSlotBounds(Slots.LEFT_BOUNDS),
        )
            .setNameResourceId(R.string.complication_left)
            .build()

        val rain = ComplicationSlot.createRoundRectComplicationSlotBuilder(
            Slots.RAIN,
            centreFactory,
            CENTRE_TYPES,
            // Chance of rain comes from the weather app's precipitation provider; fall back to its
            // general weather one so the slot is never blank on a watch that lacks it.
            discoveredPolicy(
                ComplicationDiscovery.find(applicationContext, "precipitation", "rain")
                    ?: ComplicationDiscovery.find(applicationContext, "barometer", "pressure"),
            ),
            ComplicationSlotBounds(Slots.RAIN_BOUNDS),
        )
            .setNameResourceId(R.string.complication_rain)
            .build()

        val weather = ComplicationSlot.createRoundRectComplicationSlotBuilder(
            Slots.WEATHER,
            centreFactory,
            CENTRE_TYPES,
            discoveredPolicy(ComplicationDiscovery.find(applicationContext, "weather")),
            ComplicationSlotBounds(Slots.WEATHER_BOUNDS),
        )
            .setNameResourceId(R.string.complication_weather)
            .build()

        return ComplicationSlotsManager(
            listOf(right, bottom, left, rain, weather),
            currentUserStyleRepository,
        )
    }

    override suspend fun createWatchFace(
        surfaceHolder: SurfaceHolder,
        watchState: WatchState,
        complicationSlotsManager: ComplicationSlotsManager,
        currentUserStyleRepository: CurrentUserStyleRepository,
    ): WatchFace {
        val chronograph = Chronograph(applicationContext)
        val renderer = CompassRenderer(
            context = applicationContext,
            surfaceHolder = surfaceHolder,
            watchState = watchState,
            complicationSlotsManager = complicationSlotsManager,
            currentUserStyleRepository = currentUserStyleRepository,
            chronograph = chronograph,
            canvasType = CanvasType.HARDWARE,
        )

        return WatchFace(WatchFaceType.DIGITAL, renderer)
            .setTapListener(object : WatchFace.TapListener {
                override fun onTapEvent(
                    tapType: Int,
                    tapEvent: TapEvent,
                    complicationSlot: ComplicationSlot?,
                ) {
                    // A tap on a live complication belongs to that complication, not to us.
                    if (tapType != TapType.UP || complicationSlot != null) return
                    renderer.onTap(tapEvent.xPos, tapEvent.yPos)
                }
            })
    }

    private fun complicationFactory(styleResourceId: Int) =
        CanvasComplicationFactory { watchState, listener ->
            CanvasComplicationDrawable(
                ComplicationDrawable.getDrawable(applicationContext, styleResourceId)!!,
                watchState,
                listener,
            )
        }

    /**
     * Use the provider we found, if we found one, and leave the slot empty rather than filling it
     * with something unrelated when we did not.
     */
    private fun discoveredPolicy(dataSource: ComponentName?): DefaultComplicationDataSourcePolicy =
        if (dataSource != null) {
            DefaultComplicationDataSourcePolicy(
                dataSource,
                ComplicationType.SHORT_TEXT,
                SystemDataSources.NO_DATA_SOURCE,
                ComplicationType.SHORT_TEXT,
            )
        } else {
            DefaultComplicationDataSourcePolicy()
        }

    private companion object {
        val SUPPORTED_TYPES = listOf(
            ComplicationType.SHORT_TEXT,
            ComplicationType.RANGED_VALUE,
            ComplicationType.MONOCHROMATIC_IMAGE,
            ComplicationType.SMALL_IMAGE,
        )

        /** The centre strip is small: text only, no room for an image to read well. */
        val CENTRE_TYPES = listOf(
            ComplicationType.SHORT_TEXT,
            ComplicationType.RANGED_VALUE,
        )
    }
}
