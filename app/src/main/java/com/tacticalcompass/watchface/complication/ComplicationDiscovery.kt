package com.tacticalcompass.watchface.complication

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo

/**
 * Finds an installed complication provider by keyword.
 *
 * Wear OS defines system data source ids for steps, battery, date and so on, but nothing for heart
 * rate, humidity or wind - those always come from an app's own provider, and which app that is
 * varies by vendor (Samsung Health on Galaxy watches, Fitbit on Pixel Watch). Rather than
 * hard-code a component name that only exists on one watch, ask the package manager what is
 * actually installed. Anything not found simply leaves the slot on its fallback, and the user can
 * assign it by hand in settings.
 */
object ComplicationDiscovery {

    private const val COMPLICATION_ACTION =
        "android.support.wearable.complications.ACTION_COMPLICATION_UPDATE_REQUEST"
    private const val SUPPORTED_TYPES_META =
        "android.support.wearable.complications.SUPPORTED_TYPES"

    private val PREFERRED_PACKAGE_HINTS = listOf(
        "shealth", "health", "fitbit", "fitness", "wellness", "weather", "samsung", "google",
    )

    /**
     * @param keywords lower-case fragments to look for in the provider's class name or label,
     *   most specific first.
     */
    fun find(context: Context, vararg keywords: String): ComponentName? {
        val packageManager = context.packageManager
        val services = try {
            @Suppress("DEPRECATION")
            packageManager.queryIntentServices(
                Intent(COMPLICATION_ACTION),
                PackageManager.GET_META_DATA,
            )
        } catch (_: Exception) {
            return null
        }

        return services
            .filter { it.supportsShortText() }
            .filter { it.matches(packageManager, keywords) }
            // Prefer a provider from a package that looks like it owns this kind of data.
            .sortedByDescending { info ->
                val packageName = info.serviceInfo.packageName.lowercase()
                when {
                    info.serviceInfo.name.substringAfterLast('.').equals("WeatherComplicationService", true) -> 3
                    packageName == "com.samsung.android.watch.weather" -> 2
                    PREFERRED_PACKAGE_HINTS.any { packageName.contains(it) } -> 1
                    else -> 0
                }
            }
            .map { ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
            .firstOrNull()
    }

    private fun ResolveInfo.supportsShortText(): Boolean {
        val types = serviceInfo?.metaData?.getString(SUPPORTED_TYPES_META) ?: return false
        return types.contains("SHORT_TEXT")
    }

    private fun ResolveInfo.matches(
        packageManager: PackageManager,
        keywords: Array<out String>,
    ): Boolean {
        val className = serviceInfo?.name?.substringAfterLast('.')?.lowercase().orEmpty().replace("_", "")
        if (keywords.any { className.contains(it.replace("_", "")) }) return true
        val label = runCatching { loadLabel(packageManager).toString().lowercase() }.getOrDefault("")
        return keywords.any { label.contains(it) }
    }
}
