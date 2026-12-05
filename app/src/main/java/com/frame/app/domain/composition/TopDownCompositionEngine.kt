package com.frame.app.domain.composition

import com.frame.app.domain.model.AspectCheck
import com.frame.app.domain.model.AspectVerdict
import com.frame.app.domain.model.CompositionAspect
import com.frame.app.domain.model.CompositionResult
import com.frame.app.domain.model.ReferenceProfile
import com.frame.app.domain.model.SubjectFrame
import com.frame.app.domain.model.TiltState
import com.frame.app.domain.service.CompositionEngine
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Composition checks for overhead (top-down) shots: food, flat lays, desks.
 *
 * What matters here is how flat the phone is, not where a person stands, so the
 * score comes from that. The phone is graded smoothly: perfect inside
 * [goodWithinDegrees], falling to zero at [zeroAtDegrees]. If a person happens
 * to be in view (someone lying down, say), centring them is added as a second
 * check.
 *
 * Pure and Android-free.
 */
class TopDownCompositionEngine(
    private val goodWithinDegrees: Float = 4f,
    private val zeroAtDegrees: Float = 15f,
    private val centerTolerance: Float = 0.12f,
) : CompositionEngine {

    override fun evaluate(
        subject: SubjectFrame,
        tilt: TiltState,
        frameAspectRatio: Float,
    ): CompositionResult {
        if (!tilt.isAvailable) return CompositionResult.NONE

        val flatness = flatnessScore(tilt)
        val flatCheck = flatCheck(tilt)
        val checks = mutableListOf(flatCheck)
        var score = flatness

        val box = subject.boundingBox
        if (box != null && tilt.isFlat) {
            val off = box.centerX - 0.5f
            val centered = abs(off) <= centerTolerance
            checks += AspectCheck(
                aspect = CompositionAspect.SUBJECT_POSITION,
                verdict = if (centered) AspectVerdict.GOOD else AspectVerdict.NEEDS_ADJUSTMENT,
                detail = when {
                    centered -> "Centered"
                    off > 0f -> "Move slightly left"
                    else -> "Move slightly right"
                },
            )
            score = (flatness + if (centered) 100 else 0) / 2
        }

        val suggestions = buildList {
            val flatFix = flatAdvice(tilt)
            if (flatFix != null) add(flatFix)
            checks.firstOrNull {
                it.aspect == CompositionAspect.SUBJECT_POSITION &&
                    it.verdict == AspectVerdict.NEEDS_ADJUSTMENT
            }?.detail?.let { add(it) }
        }

        return CompositionResult(
            overall = CompositionScoring.ratingFrom(score),
            aspects = checks,
            suggestions = suggestions,
            score = score,
        )
    }

    override fun evaluateAgainstReference(
        subject: SubjectFrame,
        tilt: TiltState,
        frameAspectRatio: Float,
        reference: ReferenceProfile,
    ): CompositionResult = evaluate(subject, tilt, frameAspectRatio)

    /** 100 when flat within tolerance, falling linearly to 0 at [zeroAtDegrees]. */
    internal fun flatnessScore(tilt: TiltState): Int {
        val dev = tilt.flatDeviationDegrees
        if (dev <= goodWithinDegrees) return 100
        if (dev >= zeroAtDegrees) return 0
        return (100f * (zeroAtDegrees - dev) / (zeroAtDegrees - goodWithinDegrees)).toInt()
    }

    private fun flatCheck(tilt: TiltState): AspectCheck {
        val flat = tilt.flatDeviationDegrees <= goodWithinDegrees
        return AspectCheck(
            aspect = CompositionAspect.CAMERA_TILT,
            verdict = if (flat) AspectVerdict.GOOD else AspectVerdict.NEEDS_ADJUSTMENT,
            detail = if (flat) "Nice and flat" else "Phone not flat",
        )
    }

    /** The one thing to fix, or null when already flat. */
    internal fun flatAdvice(tilt: TiltState): String? {
        if (tilt.flatDeviationDegrees <= goodWithinDegrees) return null
        // Not even near flat yet: roll isn't meaningful, so give the big hint.
        if (!tilt.isFlat) return "Hold the phone flat, camera pointing down"

        // High edge: roll = atan2(gx, gy), so (sin, cos) = (right, up) toward it.
        val roll = Math.toRadians(tilt.rollDegrees.toDouble())
        val right = sin(roll)
        val up = cos(roll)
        return if (abs(up) >= abs(right)) {
            if (up > 0) "Lower the top edge" else "Lower the bottom edge"
        } else {
            if (right > 0) "Lower the right edge" else "Lower the left edge"
        }
    }
}
