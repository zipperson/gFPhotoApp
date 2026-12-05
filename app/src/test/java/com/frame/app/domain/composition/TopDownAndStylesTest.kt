package com.frame.app.domain.composition

import com.frame.app.domain.model.CompositionRating
import com.frame.app.domain.model.FlatLevel
import com.frame.app.domain.model.NormalizedRect
import com.frame.app.domain.model.PhotoStyle
import com.frame.app.domain.model.SubjectFrame
import com.frame.app.domain.model.TiltState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopDownAndStylesTest {

    private val engine = TopDownCompositionEngine()

    private fun tilt(pitch: Float, roll: Float = 0f) =
        TiltState(rollDegrees = roll, pitchDegrees = pitch, isAvailable = true)

    private fun result(t: TiltState, subject: SubjectFrame = SubjectFrame.empty(0L)) =
        engine.evaluate(subject, t, 9f / 16f)

    // --- TiltState flat helpers ---

    @Test
    fun tilt_isFlatOnlyNearHorizontal() {
        assertTrue(tilt(90f).isFlat)
        assertTrue(tilt(65f).isFlat)
        assertFalse(tilt(30f).isFlat)
        assertFalse(TiltState.UNAVAILABLE.isFlat)
        assertEquals(10f, tilt(80f).flatDeviationDegrees, 1e-4f)
    }

    // --- FlatLevel bubble ---

    @Test
    fun flatLevel_perfectlyFlat_isCentredAndFlat() {
        val level = FlatLevel.from(tilt(90f, roll = 37f))
        assertEquals(0f, level.offsetX, 1e-4f)
        assertEquals(0f, level.offsetY, 1e-4f)
        assertTrue(level.isFlat)
    }

    @Test
    fun flatLevel_bubbleFloatsToTheHighSide() {
        // roll 0: the top edge is the high side -> bubble goes UP (negative y).
        val top = FlatLevel.from(tilt(80f, roll = 0f))
        assertEquals(0f, top.offsetX, 1e-4f)
        assertTrue(top.offsetY < 0f)
        // roll 90: the right edge is the high side -> bubble goes RIGHT.
        val right = FlatLevel.from(tilt(80f, roll = 90f))
        assertTrue(right.offsetX > 0f)
        assertEquals(0f, right.offsetY, 1e-4f)
    }

    @Test
    fun flatLevel_bubbleStopsAtTheRing() {
        val far = FlatLevel.from(tilt(62f, roll = 0f))
        assertEquals(1f, kotlin.math.hypot(far.offsetX, far.offsetY), 1e-4f)
        assertFalse(far.isFlat)
    }

    // --- Engine ---

    @Test
    fun engine_noSensor_hasNoRead() {
        assertEquals(CompositionRating.UNKNOWN, result(TiltState.UNAVAILABLE).overall)
    }

    @Test
    fun engine_perfectlyFlat_isGoodWithNoAdvice() {
        val r = result(tilt(90f))
        assertEquals(100, r.score)
        assertEquals(CompositionRating.GOOD, r.overall)
        assertTrue(r.suggestions.isEmpty())
    }

    @Test
    fun engine_scoreFallsSmoothlyWithTilt() {
        val a = result(tilt(86f)).score!!   // 4 degrees: still perfect
        val b = result(tilt(82f)).score!!   // 8 degrees
        val c = result(tilt(75f)).score!!   // 15 degrees: zero
        assertEquals(100, a)
        assertTrue(b in 30..90)
        assertEquals(0, c)
    }

    @Test
    fun engine_notNearFlat_saysHoldItFlat() {
        val r = result(tilt(20f))
        assertEquals("Hold the phone flat, camera pointing down", r.suggestions.first())
    }

    @Test
    fun engine_tellsYouWhichEdgeToLower() {
        assertEquals("Lower the top edge", result(tilt(80f, roll = 0f)).suggestions.first())
        assertEquals("Lower the bottom edge", result(tilt(80f, roll = 180f)).suggestions.first())
        assertEquals("Lower the right edge", result(tilt(80f, roll = 90f)).suggestions.first())
        assertEquals("Lower the left edge", result(tilt(80f, roll = -90f)).suggestions.first())
    }

    @Test
    fun engine_aPersonOffCentre_isAskedToMove() {
        val box = NormalizedRect(0.6f, 0.3f, 0.9f, 0.7f)
        val subject = SubjectFrame(boundingBox = box, landmarks = emptyList(), timestampMs = 0L)
        val r = result(tilt(90f), subject)
        assertTrue(r.suggestions.contains("Move slightly left"))
        assertEquals(50, r.score)
    }

    // --- New style presets ---

    @Test
    fun everyNewStyle_hasAMeaningfulPreset() {
        listOf(PhotoStyle.WAIST_UP, PhotoStyle.CLOSE_UP, PhotoStyle.SCENIC_WIDE, PhotoStyle.TOP_DOWN)
            .forEach { style ->
                val t = style.toThresholds()
                assertTrue(style.name, t.sizeIdealMin < t.sizeIdealMax)
                assertTrue(style.name, t.sizeTooSmall < t.sizeIdealMin)
                assertTrue(style.name, style.displayName.isNotBlank() && style.tagline.isNotBlank())
                assertTrue(style.name, style.toBrief().isNotBlank())
            }
    }

    @Test
    fun closeUp_isTighterThanWaistUp_andScenicIsWidest() {
        val closeUp = PhotoStyle.CLOSE_UP.toThresholds().sizeIdealMin
        val waistUp = PhotoStyle.WAIST_UP.toThresholds().sizeIdealMin
        val scenic = PhotoStyle.SCENIC_WIDE.toThresholds().sizeIdealMax
        assertTrue(closeUp > waistUp)
        assertTrue(scenic < PhotoStyle.WAIST_UP.toThresholds().sizeIdealMax)
    }

    @Test
    fun scenicWide_wantsTheLevelestHorizon() {
        val others = PhotoStyle.entries.filter { it != PhotoStyle.SCENIC_WIDE }
        assertTrue(others.all {
            PhotoStyle.SCENIC_WIDE.toThresholds().levelToleranceDegrees <= it.toThresholds().levelToleranceDegrees
        })
    }

    @Test
    fun topDownBrief_describesAnOverheadShot() {
        val brief = PhotoStyle.TOP_DOWN.toBrief()
        assertTrue(brief.contains("top-down"))
        assertNull(Regex("vertical third").find(brief))
    }

    @Test
    fun flatPhone_isIgnoredByTheNormalEnginesTiltCheck() {
        val normal = DefaultCompositionEngine(PhotoStyle.CLASSIC_PORTRAIT.toThresholds())
        val r = normal.evaluate(SubjectFrame.empty(0L), tilt(90f, roll = 40f), 9f / 16f)
        assertTrue(r.aspects.isEmpty())
    }
}
