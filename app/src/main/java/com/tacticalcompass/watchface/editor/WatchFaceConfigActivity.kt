package com.tacticalcompass.watchface.editor

import android.content.pm.PackageManager
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.wear.watchface.DrawMode
import androidx.wear.watchface.RenderParameters
import androidx.wear.watchface.editor.EditorSession
import androidx.wear.watchface.style.UserStyleSetting
import androidx.wear.watchface.style.UserStyleSetting.BooleanUserStyleSetting.BooleanOption
import androidx.wear.watchface.style.UserStyleSetting.ComplicationSlotsUserStyleSetting.ComplicationSlotsOption
import androidx.wear.watchface.style.UserStyleSetting.ListUserStyleSetting.ListOption
import androidx.wear.watchface.style.WatchFaceLayer
import com.tacticalcompass.watchface.R
import com.tacticalcompass.watchface.Slots
import com.tacticalcompass.watchface.render.Accent
import com.tacticalcompass.watchface.render.DialStyle
import com.tacticalcompass.watchface.render.RightDial
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.math.abs
import kotlin.math.min

/**
 * On-watch customisation, reached from "Customise" in the watch face picker.
 *
 * The live watch face is the background; categories are swiped through sideways. See [EditorView]
 * for the layout itself - this class only wires it to the [EditorSession].
 */
class WatchFaceConfigActivity : ComponentActivity() {

    private lateinit var session: EditorSession
    private lateinit var editorView: EditorView

    /** Style settings in page order; page 0 is complications, so these start at page 1. */
    private var styleSettings: List<UserStyleSetting> = emptyList()

    private var swipeStartX = 0f
    private var swipeStartY = 0f
    private var tracking = false

    private val requestPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        editorView = EditorView(this).apply {
            listener = object : EditorView.Listener {
                override fun onOptionSelected(pageIndex: Int, optionIndex: Int) =
                    applyOption(pageIndex, optionIndex)

                override fun onPreviewTapped(x: Int, y: Int) = editComplicationAt(x, y)
            }
        }
        setContentView(editorView)
        editorView.requestFocus()
        requestHeartRatePermission()

        lifecycleScope.launch {
            session = EditorSession.createOnWatchEditorSession(this@WatchFaceConfigActivity)
            buildPages()

            launch {
                session.userStyle.collect {
                    updateSelections()
                    updateComplicationTargets()
                    // The style reaches the watch face asynchronously, and the preview is
                    // rendered by the watch face itself - snapshot it too early and you get the
                    // previous style back.
                    delay(PREVIEW_SETTLE_MS)
                    refreshPreview()
                }
            }
            launch { session.complicationsPreviewData.collect { refreshPreview() } }
        }
    }

    /**
     * Wear wraps the window in a swipe-to-dismiss layer that swallows horizontal gestures before
     * the content view ever sees them, so paging is detected here, ahead of it. Events still go
     * through to the view afterwards, which is what keeps taps working.
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                swipeStartX = event.x
                swipeStartY = event.y
                // Leave the left edge alone so swipe-to-dismiss still exits the editor.
                tracking = event.x >= editorView.width * EDGE_FRACTION
            }

            MotionEvent.ACTION_UP -> {
                val horizontal = event.x - swipeStartX
                val vertical = event.y - swipeStartY
                val isPageSwipe = tracking &&
                    abs(horizontal) > editorView.width * SWIPE_FRACTION &&
                    abs(horizontal) > abs(vertical)
                tracking = false
                if (isPageSwipe) {
                    editorView.changePageBy(if (horizontal < 0) 1 else -1)
                    // Swallow the up so the view does not read the same gesture as a tap.
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    /**
     * A heart rate complication only sends readings to a watch face holding a heart rate
     * permission, so ask once while the user is already in settings.
     */
    private fun requestHeartRatePermission() {
        // Wear Health Services has been seen to reject a passive heart rate subscription citing
        // READ_HEART_RATE even when the package manager reports it granted, so ask for the classic
        // sensor permission alongside it and let the platform ignore whichever does not apply.
        val permissions = buildList {
            if (Build.VERSION.SDK_INT >= 36) add("android.permission.health.READ_HEART_RATE")
            else add(android.Manifest.permission.BODY_SENSORS)
        }
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions.launch(missing.toTypedArray())
        }
    }

    private fun buildPages() {
        styleSettings = session.userStyleSchema.rootUserStyleSettings

        val pages = mutableListOf<EditorView.Page>(
            EditorView.Page.Complications(
                getString(R.string.config_complications),
                getString(R.string.config_complication_hint),
            ),
        )
        for (setting in styleSettings) {
            pages += EditorView.Page.Options(
                title = setting.displayName.toString(),
                labels = setting.options.map { labelOf(it) },
                colours = if (setting.id == DialStyle.ACCENT_SETTING) {
                    setting.options.map { colourOf(it) }
                } else {
                    null
                },
                selected = selectedIndex(setting),
            )
        }

        editorView.pages = pages
        updateComplicationTargets()
        refreshPreview()
    }

    private fun applyOption(pageIndex: Int, optionIndex: Int) {
        val setting = styleSettings.getOrNull(pageIndex - 1) ?: return
        val option = setting.options.getOrNull(optionIndex) ?: return

        val mutableStyle = session.userStyle.value.toMutableUserStyle()
        mutableStyle.set(setting, option)
        session.userStyle.value = mutableStyle.toUserStyle()
    }

    /** Maps a tap on the preview back to the dial underneath it and opens the chooser. */
    private var choosing = false
    private fun editComplicationAt(x: Int, y: Int) {
        if (!::session.isInitialized || choosing) return
        val size = min(editorView.width, editorView.height)
        val faceX = x - (editorView.width - size) / 2
        val faceY = y - (editorView.height - size) / 2

        val slotId = session.getComplicationSlotIdAt(faceX, faceY) ?: return
        choosing = true
        lifecycleScope.launch {
            try { session.openComplicationDataSourceChooser(slotId) }
            finally { choosing = false }
        }
    }

    private fun updateSelections() {
        val pages = editorView.pages
        for ((index, setting) in styleSettings.withIndex()) {
            val page = pages.getOrNull(index + 1) as? EditorView.Page.Options ?: continue
            page.selected = selectedIndex(setting)
        }
        editorView.invalidate()
    }

    /** Only outline the dials that can actually be retargeted right now. */
    private fun updateComplicationTargets() {
        val targets = mutableListOf(
            Slots.BOTTOM_BOUNDS,
            Slots.LEFT_BOUNDS,
            Slots.RAIN_BOUNDS,
            Slots.WEATHER_BOUNDS,
        )
        if (DialStyle.read(session.userStyle.value).rightDial == RightDial.COMPLICATION) {
            targets += Slots.RIGHT_BOUNDS
        }
        editorView.complicationTargets = targets.map { RectF(it) }
    }

    private fun refreshPreview() {
        editorView.preview = runCatching {
            session.renderWatchFaceToBitmap(
                RenderParameters(DrawMode.INTERACTIVE, WatchFaceLayer.entries.toSet()),
                Instant.now(),
                session.complicationsPreviewData.value,
            )
        }.getOrNull()
    }

    private fun selectedIndex(setting: UserStyleSetting): Int {
        val currentId = session.userStyle.value[setting]?.id
        return setting.options.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    }

    private fun labelOf(option: UserStyleSetting.Option): String = when (option) {
        is ListOption -> option.displayName.toString()
        is ComplicationSlotsOption -> option.displayName.toString()
        is BooleanOption -> getString(if (option.value) R.string.on else R.string.off)
        else -> ""
    }

    private fun colourOf(option: UserStyleSetting.Option): Int {
        val accent = Accent.entries.firstOrNull {
            UserStyleSetting.Option.Id(it.optionId) == option.id
        } ?: Accent.AMBER
        return ContextCompat.getColor(this, accent.colorRes)
    }

    private companion object {
        /** How far across the screen a drag must travel to count as a page change. */
        const val SWIPE_FRACTION = 0.18f
        const val EDGE_FRACTION = 0.12f
        const val PREVIEW_SETTLE_MS = 90L
    }
}
