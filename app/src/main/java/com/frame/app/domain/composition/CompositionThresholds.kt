package com.frame.app.domain.composition

/**
 * Tunable thresholds for composition evaluation, gathered in one place so the
 * on-device tuning pass (Phase 4 Task 5) can adjust feel without hunting through
 * logic. All values are in normalized frame units unless noted.
 *
 * Thresholds are style-dependent, so they come as named presets. FRAME's
 * primary use case is the "TikTok aesthetic full-body selfie" look, so
 * [AESTHETIC_FULL_BODY] is the default: subject smaller in frame, generous
 * headroom/negative space, placed off-center on a vertical third, shot from a
 * lowish angle. [CLASSIC_PORTRAIT] keeps conventional tight-portrait rules for
 * headshots / other styles.
 *
 * These encode guidance as *defaults*, not absolutes — composition is
 * subjective and the UI lets the user ignore the advice.
 */
data class CompositionThresholds(
    /** Ideal headroom range (fraction of frame above the head). */
    val headroomMin: Float,
    val headroomMax: Float,
    /** Headroom above this reads as "too much empty space at top". */
    val headroomTooMuch: Float,

    /** Max distance from a vertical third line to count placement as "good". */
    val thirdsTolerance: Float,
    /** Within this of dead-center, treat centered composition as intentional. */
    val centerTolerance: Float,

    /** Subject size (larger dimension) below this reads as "too far / too small". */
    val sizeTooSmall: Float,
    /** Subject size above this reads as "too close / too tight". */
    val sizeTooLarge: Float,
    /** Preferred subject-size band (for gentle "good framing" scoring). */
    val sizeIdealMin: Float,
    val sizeIdealMax: Float,

    /** Roll within this (degrees) counts as level. */
    val levelToleranceDegrees: Float,

    /**
     * Reward placing the subject low in the frame (feet toward the bottom), as
     * in full-body aesthetic shots. When true, a low vertical center is good and
     * a high one is nudged. When false (classic), vertical placement is neutral.
     */
    val preferLowSubject: Boolean,
    /** Target vertical center for the subject when [preferLowSubject]. */
    val idealVerticalCenter: Float,
) {
    companion object {
        /**
         * TikTok-style full-body aesthetic (FRAME's default). Tuned so the look
         * is rewarded, not flagged:
         *  - subject can be fairly small (lots of environment is intentional)
         *  - generous headroom/negative space is good (no "too much space" nag
         *    until it's extreme)
         *  - off-center-on-a-third placement encouraged
         *  - subject sitting low in the frame is preferred (long-legs low angle)
         */
        val AESTHETIC_FULL_BODY = CompositionThresholds(
            headroomMin = 0.04f,
            headroomMax = 0.25f,
            headroomTooMuch = 0.45f,       // airy space above is part of the look
            thirdsTolerance = 0.10f,
            centerTolerance = 0.05f,       // centered is allowed but thirds favored
            sizeTooSmall = 0.12f,          // small subject is fine / intentional
            sizeTooLarge = 0.85f,          // flag only genuinely cramped tight shots
            sizeIdealMin = 0.35f,
            sizeIdealMax = 0.75f,
            levelToleranceDegrees = 4.0f,  // slightly looser; horizon still matters
            preferLowSubject = true,
            idealVerticalCenter = 0.6f,    // subject centered a bit below middle
        )

        /** Conventional tight-portrait rules (headshots / non-aesthetic use). */
        val CLASSIC_PORTRAIT = CompositionThresholds(
            headroomMin = 0.03f,
            headroomMax = 0.18f,
            headroomTooMuch = 0.30f,
            thirdsTolerance = 0.08f,
            centerTolerance = 0.06f,
            sizeTooSmall = 0.25f,
            sizeTooLarge = 0.92f,
            sizeIdealMin = 0.4f,
            sizeIdealMax = 0.85f,
            levelToleranceDegrees = 3.0f,
            preferLowSubject = false,
            idealVerticalCenter = 0.5f,
        )

        /**
         * Low-angle dramatic look: camera held low, subject tall and placed very
         * low in the frame with lots of sky/space above. Like the aesthetic
         * preset but pushes the subject even lower and allows more headroom.
         */
        val LOW_ANGLE = CompositionThresholds(
            headroomMin = 0.06f,
            headroomMax = 0.35f,
            headroomTooMuch = 0.55f,       // big space above is the point
            thirdsTolerance = 0.10f,
            centerTolerance = 0.05f,
            sizeTooSmall = 0.12f,
            sizeTooLarge = 0.85f,
            sizeIdealMin = 0.4f,
            sizeIdealMax = 0.8f,
            levelToleranceDegrees = 4.0f,
            preferLowSubject = true,
            idealVerticalCenter = 0.68f,   // subject sits notably low
        )

        /**
         * Centered / symmetrical: subject intentionally dead-center, balanced.
         * Thirds are not rewarded; center placement is the goal, level matters.
         */
        val CENTERED_SYMMETRICAL = CompositionThresholds(
            headroomMin = 0.04f,
            headroomMax = 0.25f,
            headroomTooMuch = 0.40f,
            thirdsTolerance = 0.0f,        // thirds give no credit here
            centerTolerance = 0.10f,       // generous center band = "good"
            sizeTooSmall = 0.18f,
            sizeTooLarge = 0.9f,
            sizeIdealMin = 0.35f,
            sizeIdealMax = 0.8f,
            levelToleranceDegrees = 2.5f,  // symmetry wants a level frame
            preferLowSubject = false,
            idealVerticalCenter = 0.5f,
        )

        /** Half-body: head to waist, a little air above, subject on a third. */
        val WAIST_UP = CompositionThresholds(
            headroomMin = 0.03f,
            headroomMax = 0.20f,
            headroomTooMuch = 0.35f,
            thirdsTolerance = 0.08f,
            centerTolerance = 0.06f,
            sizeTooSmall = 0.30f,
            sizeTooLarge = 0.95f,
            sizeIdealMin = 0.55f,
            sizeIdealMax = 0.85f,
            levelToleranceDegrees = 3.0f,
            preferLowSubject = false,
            idealVerticalCenter = 0.5f,
        )

        /** Face and shoulders fill the frame, centered, very little headroom. */
        val CLOSE_UP = CompositionThresholds(
            headroomMin = 0.02f,
            headroomMax = 0.12f,
            headroomTooMuch = 0.22f,
            thirdsTolerance = 0.0f,        // centered; thirds give no credit
            centerTolerance = 0.10f,
            sizeTooSmall = 0.45f,
            sizeTooLarge = 0.98f,
            sizeIdealMin = 0.60f,
            sizeIdealMax = 0.90f,
            levelToleranceDegrees = 3.0f,
            preferLowSubject = false,
            idealVerticalCenter = 0.5f,
        )

        /**
         * A small subject in a big scene: lots of environment, the subject on a
         * third, and a very level horizon, because the horizon is the point.
         */
        val SCENIC_WIDE = CompositionThresholds(
            headroomMin = 0.05f,
            headroomMax = 0.40f,
            headroomTooMuch = 0.60f,
            thirdsTolerance = 0.10f,
            centerTolerance = 0.05f,
            sizeTooSmall = 0.08f,
            sizeTooLarge = 0.70f,
            sizeIdealMin = 0.20f,
            sizeIdealMax = 0.50f,
            levelToleranceDegrees = 2.0f,
            preferLowSubject = true,
            idealVerticalCenter = 0.6f,
        )

        /**
         * Overhead shots. The real check is how flat the phone is (see
         * [TopDownCompositionEngine]); these only apply if a person is in view
         * (for example someone lying down), who should be centered.
         */
        val TOP_DOWN = CompositionThresholds(
            headroomMin = 0.0f,
            headroomMax = 1.0f,
            headroomTooMuch = 1.0f,
            thirdsTolerance = 0.0f,
            centerTolerance = 0.12f,
            sizeTooSmall = 0.2f,
            sizeTooLarge = 0.98f,
            sizeIdealMin = 0.35f,
            sizeIdealMax = 0.85f,
            levelToleranceDegrees = 4.0f,
            preferLowSubject = false,
            idealVerticalCenter = 0.5f,
        )

        /** Default used by the engine. */
        val DEFAULT = AESTHETIC_FULL_BODY
    }
}
