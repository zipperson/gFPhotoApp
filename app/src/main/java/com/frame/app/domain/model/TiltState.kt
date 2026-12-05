package com.frame.app.domain.model

import kotlin.math.abs

/**
 * Device orientation relevant to holding the camera level, derived from motion
 * sensors by the platform [com.frame.app.domain.service.LevelSensor].
 *
 * @property rollDegrees  rotation around the viewing axis; 0 = horizon level.
 *                        Positive = rolled clockwise from the user's view.
 * @property pitchDegrees forward/back tilt; 0 = phone vertical (portrait),
 *                        negative = tilted back (pointing up), positive = forward.
 * @property isAvailable  false when sensors haven't reported yet / are absent.
 */
data class TiltState(
    val rollDegrees: Float,
    val pitchDegrees: Float,
    val isAvailable: Boolean,
) {
    /**
     * True when the phone lies nearly flat, camera pointing at the ground (a
     * top-down shot). Roll means nothing there, because "which way is up on the
     * screen" is undefined, so the horizon line gives way to a flat-level bubble.
     */
    val isFlat: Boolean get() = isAvailable && pitchDegrees >= FLAT_PITCH_DEGREES

    /** How far from perfectly flat (face-up) the phone is, in degrees. */
    val flatDeviationDegrees: Float get() = abs(90f - pitchDegrees)

    /** True when roll is within [toleranceDegrees] of level. */
    fun isLevel(toleranceDegrees: Float = DEFAULT_LEVEL_TOLERANCE): Boolean =
        isAvailable && abs(rollDegrees) <= toleranceDegrees

    companion object {
        // Handheld hands rarely hold within 1.5 degrees; 3 degrees reads as
        // "straight" without being unreachable while composing.
        const val DEFAULT_LEVEL_TOLERANCE = 3.0f

        /** Pitch from which the phone counts as "lying flat" (90 = perfectly flat). */
        const val FLAT_PITCH_DEGREES = 60f

        val UNAVAILABLE = TiltState(
            rollDegrees = 0f,
            pitchDegrees = 0f,
            isAvailable = false,
        )
    }
}
