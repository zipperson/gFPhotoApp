package com.frame.app.platform.camera

import java.util.Locale
import kotlin.math.abs

/**
 * One tap-to-jump zoom chip, like the stock camera's ".5  1x  2x".
 *
 * @property ratio zoom relative to the main camera (0.5 = twice as wide)
 * @property usesWideLens true when this preset needs the separate ultra-wide
 *           camera (on phones where the main camera can't zoom out by itself)
 */
data class ZoomPreset(val ratio: Float, val usesWideLens: Boolean = false)

/**
 * Pure rules for the zoom chips. Kept free of CameraX so they are unit tested.
 *
 * Phones expose the ultra-wide in one of two ways:
 *  - The main camera reports a minimum zoom below 1 (for example 0.6). Zooming
 *    to that ratio switches to the ultra-wide automatically.
 *  - The ultra-wide is a separate camera. Its [wideLensRatio] is how much wider
 *    it is than the main one; selecting it rebinds to that camera.
 * Some phones don't share their ultra-wide with other apps at all; they simply
 * get no wide chip.
 */
object ZoomPresets {

    /** Below this, a minimum zoom counts as a real ultra-wide (not rounding noise). */
    private const val WIDE_THRESHOLD = 0.95f

    /** Tolerance when deciding whether the current zoom sits exactly on a chip. */
    private const val SNAP = 0.05f

    fun build(
        minZoom: Float,
        maxZoom: Float,
        wideLensRatio: Float?,
    ): List<ZoomPreset> = buildList {
        when {
            minZoom < WIDE_THRESHOLD -> add(ZoomPreset(minZoom))
            wideLensRatio != null && wideLensRatio < WIDE_THRESHOLD ->
                add(ZoomPreset(wideLensRatio, usesWideLens = true))
        }
        add(ZoomPreset(1f))
        if (maxZoom >= 2f - SNAP) add(ZoomPreset(2f))
    }

    /**
     * Which chip is lit for [zoom]: the last chip at or below it. Anything below
     * the first chip still lights the first.
     */
    fun activeIndex(presets: List<ZoomPreset>, zoom: Float): Int {
        if (presets.isEmpty()) return -1
        val index = presets.indexOfLast { it.ratio <= zoom + SNAP }
        return if (index < 0) 0 else index
    }

    /**
     * The label on a chip. Inactive chips show their own ratio; the lit chip
     * shows the live zoom when you've pinched off it ("1.4x").
     * Below 1 the stock-camera style drops the leading zero (".5").
     */
    fun label(preset: ZoomPreset, isActive: Boolean, zoom: Float): String {
        val value = if (isActive && abs(zoom - preset.ratio) > SNAP) zoom else preset.ratio
        return format(value)
    }

    fun format(value: Float): String = when {
        value < 1f - SNAP / 2 -> String.format(Locale.US, "%.1f", value).removePrefix("0")
        abs(value - Math.round(value)) < SNAP / 2 -> "${Math.round(value)}x"
        else -> String.format(Locale.US, "%.1fx", value)
    }

    /**
     * How much wider a second camera is than the main one, from their focal
     * lengths and sensor widths (both in mm). A ratio below 1 means wider.
     * Returns null for missing or nonsensical data.
     */
    fun relativeZoom(
        focalMm: Float,
        sensorWidthMm: Float,
        mainFocalMm: Float,
        mainSensorWidthMm: Float,
    ): Float? {
        if (focalMm <= 0f || sensorWidthMm <= 0f || mainFocalMm <= 0f || mainSensorWidthMm <= 0f) return null
        // Field of view scales with sensorWidth / focalLength; zoom is the inverse.
        return (focalMm / sensorWidthMm) / (mainFocalMm / mainSensorWidthMm)
    }
}
