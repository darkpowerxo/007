package com.tacticalcompass.watchface.render

import android.content.res.Resources
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.wear.watchface.style.UserStyle
import androidx.wear.watchface.style.UserStyleSetting
import androidx.wear.watchface.style.UserStyleSetting.BooleanUserStyleSetting
import androidx.wear.watchface.style.UserStyleSetting.BooleanUserStyleSetting.BooleanOption
import androidx.wear.watchface.style.UserStyleSetting.ComplicationSlotsUserStyleSetting
import androidx.wear.watchface.style.UserStyleSetting.ComplicationSlotsUserStyleSetting.ComplicationSlotOverlay
import androidx.wear.watchface.style.UserStyleSetting.ComplicationSlotsUserStyleSetting.ComplicationSlotsOption
import androidx.wear.watchface.style.UserStyleSetting.ListUserStyleSetting
import androidx.wear.watchface.style.UserStyleSetting.ListUserStyleSetting.ListOption
import androidx.wear.watchface.style.UserStyleSetting.Option
import androidx.wear.watchface.style.WatchFaceLayer
import com.tacticalcompass.watchface.R
import com.tacticalcompass.watchface.Slots

/** Colour used for the north marker, the chronograph hands and complication highlights. */
enum class Accent(
    val optionId: String,
    @ColorRes val colorRes: Int,
    @StringRes val labelRes: Int,
) {
    AMBER("amber", R.color.accent_amber, R.string.accent_amber),
    SAND("sand", R.color.accent_sand, R.string.accent_sand),
    GREEN("green", R.color.accent_green, R.string.accent_green),
    ICE("ice", R.color.accent_ice, R.string.accent_ice),
    RED("red", R.color.accent_red, R.string.accent_red),
    WHITE("white", R.color.accent_white, R.string.accent_white),
}

/** How much the compass ring spells out. */
enum class BezelDetail(
    val optionId: String,
    @StringRes val labelRes: Int,
) {
    /** Cardinal letters plus aviation-style numerals every 30 degrees. */
    FULL("full", R.string.bezel_full),

    /** Just N/E/S/W, for a quieter dial. */
    CARDINALS("cardinals", R.string.bezel_cardinals),
}

/** What occupies the 3 o'clock sub-dial. */
enum class RightDial(
    val optionId: String,
    @StringRes val labelRes: Int,
) {
    /** Stopwatch registers drawn by the watch face; the complication slot is switched off. */
    CHRONOGRAPH("chronograph", R.string.right_dial_chronograph),

    /** Hand the slot back to a complication - steps by default. */
    COMPLICATION("complication", R.string.right_dial_complication),
}

/** The resolved user style, re-read whenever the style repository emits. */
data class DialSettings(
    val accent: Accent = Accent.SAND,
    val bezel: BezelDetail = BezelDetail.FULL,
    val rightDial: RightDial = RightDial.CHRONOGRAPH,
    val showSecondsArc: Boolean = true,
)

object DialStyle {

    val ACCENT_SETTING = UserStyleSetting.Id("accent")
    val BEZEL_SETTING = UserStyleSetting.Id("bezel")
    val RIGHT_DIAL_SETTING = UserStyleSetting.Id("right_dial")
    val SECONDS_SETTING = UserStyleSetting.Id("seconds_arc")

    /** The schema the system persists and the editor drives. */
    fun createSettings(resources: Resources): List<UserStyleSetting> {
        val accentOptions = Accent.entries.map { accent ->
            ListOption(Option.Id(accent.optionId), resources, accent.labelRes, accent.labelRes, null)
        }
        val bezelOptions = BezelDetail.entries.map { detail ->
            ListOption(Option.Id(detail.optionId), resources, detail.labelRes, detail.labelRes, null)
        }

        // Switching the 3 o'clock dial to the chronograph disables its complication slot, so the
        // stopwatch registers have the space to themselves.
        val rightDialOptions = RightDial.entries.map { mode ->
            ComplicationSlotsOption(
                Option.Id(mode.optionId),
                resources,
                mode.labelRes,
                mode.labelRes,
                null,
                listOf(
                    ComplicationSlotOverlay(
                        Slots.RIGHT,
                        mode == RightDial.COMPLICATION,
                        null,
                        null,
                    ),
                ),
            )
        }

        return listOf(
            ListUserStyleSetting(
                ACCENT_SETTING,
                resources,
                R.string.style_accent,
                R.string.style_accent_description,
                null,
                accentOptions,
                // The accent also tints complication icons and ranged-value rings.
                listOf(WatchFaceLayer.BASE, WatchFaceLayer.COMPLICATIONS_OVERLAY),
                accentOptions.first { it.id == Option.Id(Accent.SAND.optionId) },
            ),
            ListUserStyleSetting(
                BEZEL_SETTING,
                resources,
                R.string.style_bezel,
                R.string.style_bezel_description,
                null,
                bezelOptions,
                listOf(WatchFaceLayer.BASE),
                bezelOptions.first(),
            ),
            ComplicationSlotsUserStyleSetting(
                RIGHT_DIAL_SETTING,
                resources,
                R.string.style_right_dial,
                R.string.style_right_dial_description,
                null,
                rightDialOptions,
                listOf(WatchFaceLayer.COMPLICATIONS),
                rightDialOptions.first(),
            ),
            BooleanUserStyleSetting(
                SECONDS_SETTING,
                resources,
                R.string.style_seconds,
                R.string.style_seconds_description,
                null,
                listOf(WatchFaceLayer.BASE),
                true,
            ),
        )
    }

    fun read(userStyle: UserStyle): DialSettings {
        val accentId = userStyle[ACCENT_SETTING]?.id
        val bezelId = userStyle[BEZEL_SETTING]?.id
        val rightDialId = userStyle[RIGHT_DIAL_SETTING]?.id
        return DialSettings(
            accent = Accent.entries.firstOrNull { it.optionId.matches(accentId) } ?: Accent.SAND,
            bezel = BezelDetail.entries.firstOrNull { it.optionId.matches(bezelId) } ?: BezelDetail.FULL,
            rightDial = RightDial.entries.firstOrNull { it.optionId.matches(rightDialId) }
                ?: RightDial.CHRONOGRAPH,
            showSecondsArc = (userStyle[SECONDS_SETTING] as? BooleanOption)?.value ?: true,
        )
    }

    private fun String.matches(id: Option.Id?): Boolean = id != null && Option.Id(this) == id
}
