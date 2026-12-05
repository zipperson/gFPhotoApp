package com.frame.app.platform.sensor

import org.junit.Assert.assertEquals
import org.junit.Test

/** The level must read 0 when the phone is held straight, in every orientation. */
class TiltLandscapeTest {

    private val g = 9.81f

    @Test
    fun portraitUpright_isLevel() {
        assertEquals(0f, TiltMath.toTiltState(0f, g, 0f, displayRotation = 0).rollDegrees, 0.01f)
    }

    @Test
    fun turnedLeft_landscapeUpright_isLevel() {
        // Phone rotated 90 degrees counter-clockwise: gravity lies along +x.
        assertEquals(0f, TiltMath.toTiltState(g, 0f, 0f, displayRotation = 1).rollDegrees, 0.01f)
    }

    @Test
    fun turnedRight_landscapeUpright_isLevel() {
        assertEquals(0f, TiltMath.toTiltState(-g, 0f, 0f, displayRotation = 3).rollDegrees, 0.01f)
    }

    @Test
    fun upsideDown_isLevel() {
        assertEquals(0f, TiltMath.toTiltState(0f, -g, 0f, displayRotation = 2).rollDegrees, 0.01f)
    }

    @Test
    fun landscapeHeldWithoutRotationInfo_wouldReadNinetyDegrees() {
        // The bug this fixes: without the rotation, landscape reads as a 90 degree tilt.
        assertEquals(90f, TiltMath.toTiltState(g, 0f, 0f, displayRotation = 0).rollDegrees, 0.01f)
    }

    @Test
    fun aSmallTiltInLandscape_readsAsASmallTilt() {
        val rad = Math.toRadians(5.0)
        val gx = (g * Math.cos(rad)).toFloat()
        val gy = (-g * Math.sin(rad)).toFloat()
        val roll = TiltMath.toTiltState(gx, gy, 0f, displayRotation = 1).rollDegrees
        assertEquals(5f, kotlin.math.abs(roll), 0.05f)
    }

    @Test
    fun flatOnATable_isFlatInAnyOrientation() {
        for (rotation in 0..3) {
            val t = TiltMath.toTiltState(0f, 0f, g, displayRotation = rotation)
            assertEquals(90f, t.pitchDegrees, 0.01f)
        }
    }
}
