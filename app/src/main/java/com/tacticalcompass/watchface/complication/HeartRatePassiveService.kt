package com.tacticalcompass.watchface.complication

import android.content.ComponentName
import androidx.health.services.client.PassiveListenerService
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import kotlin.math.roundToInt

/**
 * Receives heart rate samples from Health Services in the background.
 *
 * Passive monitoring is the low power path: the platform measures on its own schedule and pushes
 * samples here, rather than the watch face holding the sensor open. Each sample is stored and the
 * complication is nudged to redraw.
 */
class HeartRatePassiveService : PassiveListenerService() {

    override fun onNewDataPointsReceived(dataPoints: DataPointContainer) {
        // Health Services reports zero when the sensor has lost skin contact.
        val sample = dataPoints.getData(DataType.HEART_RATE_BPM)
            .filter { it.value.isFinite() && it.value > 0 }.maxByOrNull { it.timeDurationFromBoot } ?: return
        val age = android.os.SystemClock.elapsedRealtime() - sample.timeDurationFromBoot.toMillis()
        if (age !in 0L..300_000L) return
        HeartRateStore.save(applicationContext, sample.value.roundToInt(), System.currentTimeMillis() - age)

        ComplicationDataSourceUpdateRequester.create(
            applicationContext,
            ComponentName(applicationContext, HeartRateDataSourceService::class.java),
        ).requestUpdateAll()
    }

    override fun onPermissionLost() {
        // Keeping the last number around after the permission is revoked would be misleading.
        HeartRateStore.clear(applicationContext)
    }
}
