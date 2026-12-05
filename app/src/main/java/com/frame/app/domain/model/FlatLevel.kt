package com.frame.app.domain.model

import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Where the bubble of an on-screen bubble level sits when the phone is held
 * flat for a top-down shot.
 *
 * @property offsetX bubble offset from centre, -1..1, positive = right
 * @property offsetY bubble offset from centre, -1..1, positive = down (screen coords)
 * @property deviationDegrees how far from flat the phone is
 * @property isFlat within the level tolerance, so the bubble can turn green
 */
data class FlatLevel(
    val offsetX: Float,
    val offsetY: Float,
    val deviationDegrees: Float,
    val isFlat: Boolean,
) {
    companion object {
        /** Deviation at which the bubble reaches the edge of its ring. */
        const val FULL_SCALE_DEGREES = 15f

        /**
         * A real bubble floats to the HIGH side. With `roll = atan2(gx, gy)`, the
         * vector (sin roll, cos roll) points (right, up) on the screen toward the
         * high edge, so the bubble goes right by sin and DOWN by -cos. Lower that
         * edge until the bubble sits in the middle.
         */
        fun from(
            tilt: TiltState,
            toleranceDegrees: Float = TiltState.DEFAULT_LEVEL_TOLERANCE,
        ): FlatLevel {
            val deviation = tilt.flatDeviationDegrees
            val amount = min(deviation / FULL_SCALE_DEGREES, 1f)
            val roll = Math.toRadians(tilt.rollDegrees.toDouble())
            return FlatLevel(
                offsetX = (sin(roll) * amount).toFloat(),
                offsetY = (-cos(roll) * amount).toFloat(),
                deviationDegrees = deviation,
                isFlat = deviation <= toleranceDegrees,
            )
        }
    }
}
