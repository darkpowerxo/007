package com.tacticalcompass.watchface.complication

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.PassiveListenerConfig
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.NoPermissionComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.tacticalcompass.watchface.R

/**
 * A heart rate complication backed by Health Services rather than by a vendor health app.
 *
 * Samsung Health's own complication only reports a number when it happens to have measured one,
 * and shows its name as a placeholder the rest of the time. This one subscribes to Health Services
 * passive heart rate data for as long as the complication is on screen, so there is a reading to
 * show without depending on another app's measurement schedule.
 *
 * When the heart rate permission is missing it returns [NoPermissionComplicationData], which is
 * what makes the watch face show a tap-to-grant prompt instead of a blank dial.
 */
class HeartRateDataSourceService : SuspendingComplicationDataSourceService() {

    override fun onComplicationActivated(complicationInstanceId: Int, type: ComplicationType) {
        subscribe()
    }

    override fun onComplicationDeactivated(complicationInstanceId: Int) {
        subscribed = false
        runCatching {
            HealthServices.getClient(this).passiveMonitoringClient.clearPassiveListenerServiceAsync()
        }
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? = build(type, 72)

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        if (!hasHeartRatePermission()) {
            return NoPermissionComplicationData.Builder()
                .setText(PlainComplicationText.Builder(NO_READING).build())
                .setMonochromaticImage(heartIcon())
                .build()
        }
        // Re-arm in case the subscription was dropped while the watch face was not running.
        subscribe()
        return build(request.complicationType, HeartRateStore.latest(this))
    }

    private fun build(type: ComplicationType, bpm: Int?): ComplicationData? {
        val text = bpm?.toString() ?: NO_READING
        val description = PlainComplicationText
            .Builder(bpm?.let { "$it beats per minute" } ?: "No recent heart rate")
            .build()

        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
                PlainComplicationText.Builder(text).build(),
                description,
            )
                .setMonochromaticImage(heartIcon())
                .setTapAction(healthAppTapAction())
                .build()

            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                bpm?.toFloat()?.coerceIn(MIN_BPM, MAX_BPM) ?: MIN_BPM,
                MIN_BPM,
                MAX_BPM,
                description,
            )
                .setText(PlainComplicationText.Builder(text).build())
                .setMonochromaticImage(heartIcon())
                .setTapAction(healthAppTapAction())
                .build()

            else -> null
        }
    }

    private fun subscribe() {
        if (!hasHeartRatePermission() || subscribed) return
        // Never request extra background access for the face.
        val background = when {
            Build.VERSION.SDK_INT >= 36 -> "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"
            Build.VERSION.SDK_INT >= 33 -> "android.permission.BODY_SENSORS_BACKGROUND"
            else -> null
        }
        if (background != null && checkSelfPermission(background) != PackageManager.PERMISSION_GRANTED) return
        val config = PassiveListenerConfig.Builder()
            .setDataTypes(setOf(DataType.HEART_RATE_BPM))
            .build()
        runCatching {
            subscribed = true
            val subscription = HealthServices.getClient(this).passiveMonitoringClient
                .setPassiveListenerServiceAsync(HeartRatePassiveService::class.java, config)

            // Health Services runs its own permission check, and it does not always agree with
            // the package manager: a health permission granted by tooling rather than by the
            // on-watch prompt is reported as granted here and rejected there. Watch the result so
            // a refusal surfaces as a tap-to-grant dial instead of "--" forever.
            subscription.addListener(
                { subscribed = runCatching { subscription.get() }.isSuccess },
                { command -> command.run() },
            )
        }.onFailure { subscribed = false }
    }

    private fun hasHeartRatePermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 36) {
            "android.permission.health.READ_HEART_RATE"
        } else {
            Manifest.permission.BODY_SENSORS
        }
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Tapping the dial should land where a fresh reading is: the health app's heart rate screen.
     * The exact activity is vendor specific, so fall back to the app's launcher entry, and to no
     * tap action at all on a watch with no health app installed.
     */
    private fun healthAppTapAction(): PendingIntent? = runCatching {
        val explicit = Intent().setClassName(HEALTH_PACKAGE, HEALTH_HEART_RATE_ACTIVITY)
        val intent = when {
            packageManager.resolveActivity(explicit, 0) != null -> explicit
            else -> packageManager.getLaunchIntentForPackage(HEALTH_PACKAGE)
        } ?: return@runCatching null

        PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }.getOrNull()

    private fun heartIcon() =
        MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.ic_heart)).build()

    /** True while a passive subscription is pending or active. */
    @Volatile
    private var subscribed = false

    private companion object {
        const val NO_READING = "--"
        const val HEALTH_PACKAGE = "com.samsung.android.wear.shealth"
        const val HEALTH_HEART_RATE_ACTIVITY =
            "com.samsung.android.wear.shealth.app.heartrate.view.HeartRateActivity"
        const val MIN_BPM = 40f
        const val MAX_BPM = 200f
    }
}
