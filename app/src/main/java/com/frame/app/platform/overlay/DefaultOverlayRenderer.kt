package com.frame.app.platform.overlay

import com.frame.app.domain.model.CompositionResult
import com.frame.app.domain.model.FlatLevel
import com.frame.app.domain.model.SubjectFrame
import com.frame.app.domain.model.TiltState
import com.frame.app.domain.service.HorizonSpec
import com.frame.app.domain.service.OverlayRenderer
import com.frame.app.domain.service.OverlaySettings
import com.frame.app.domain.service.OverlaySpec
import com.frame.app.domain.service.TargetSpec

/**
 * Default [OverlayRenderer]: pure logic that turns the current frame state and
 * user [OverlaySettings] into a declarative [OverlaySpec]. No drawing here — the
 * Compose Canvas consumes the spec — which keeps "what to show" unit-testable.
 *
 * Phase 1 emits the static guides (thirds, crosshair, horizon). Subject box and
 * reference outline are already plumbed through so Phases 3/5 only need to feed
 * real data; today they stay null unless a subject is present.
 */
class DefaultOverlayRenderer : OverlayRenderer {

    override fun buildSpec(
        subject: SubjectFrame,
        tilt: TiltState,
        composition: CompositionResult,
        settings: OverlaySettings,
        target: TargetSpec?,
        aiTarget: TargetSpec?,
    ): OverlaySpec {
        // Held flat for a top-down shot, roll is meaningless, so show a bubble
        // level instead of the horizon line.
        val flat = settings.showHorizon && tilt.isFlat
        val horizon = if (settings.showHorizon && tilt.isAvailable && !tilt.isFlat) {
            HorizonSpec(rollDegrees = tilt.rollDegrees, isLevel = tilt.isLevel())
        } else null
        val flatLevel = if (flat) FlatLevel.from(tilt) else null

        val subjectBox = if (settings.showSubjectBox) subject.boundingBox else null
        val landmarks = if (settings.showSubjectBox && settings.showLandmarks) {
            subject.landmarks
        } else emptyList()

        return OverlaySpec(
            showThirds = settings.showThirds,
            showCenterCrosshair = settings.showCenterCrosshair,
            horizon = horizon,
            flatLevel = flatLevel,
            subjectBox = subjectBox,
            landmarks = landmarks,
            faces = if (settings.showSubjectBox) subject.group?.faces.orEmpty() else emptyList(),
            // Target guidance rides with subject-box visibility. An active AI
            // target supersedes it so two competing zones never show at once.
            target = if (settings.showSubjectBox && aiTarget == null) target else null,
            aiTarget = aiTarget, // AI suggestion shows regardless of guide toggles
            referenceOutline = null, // Phase 5 reference feature
            opacity = settings.opacity.coerceIn(0f, 1f),
        )
    }
}
