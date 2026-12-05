package com.frame.app.platform.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomPresetsTest {

    @Test
    fun logicalUltraWide_becomesTheWideChip() {
        val presets = ZoomPresets.build(minZoom = 0.6f, maxZoom = 10f, wideLensRatio = null)
        assertEquals(listOf(0.6f, 1f, 2f), presets.map { it.ratio })
        assertFalse(presets.first().usesWideLens)
    }

    @Test
    fun separateUltraWide_isUsedWhenTheMainCameraCantZoomOut() {
        val presets = ZoomPresets.build(minZoom = 1f, maxZoom = 8f, wideLensRatio = 0.5f)
        assertEquals(0.5f, presets.first().ratio, 1e-6f)
        assertTrue(presets.first().usesWideLens)
    }

    @Test
    fun logicalZoomWins_overASeparateLens() {
        val presets = ZoomPresets.build(minZoom = 0.6f, maxZoom = 8f, wideLensRatio = 0.5f)
        assertFalse(presets.first().usesWideLens)
    }

    @Test
    fun noUltraWide_meansNoWideChip() {
        assertEquals(listOf(1f, 2f), ZoomPresets.build(1f, 8f, null).map { it.ratio })
        // A "wide" lens that isn't actually wider is ignored.
        assertEquals(listOf(1f, 2f), ZoomPresets.build(1f, 8f, 1.2f).map { it.ratio })
    }

    @Test
    fun noZoomRange_meansOnlyOneX() {
        assertEquals(listOf(1f), ZoomPresets.build(1f, 1f, null).map { it.ratio })
    }

    @Test
    fun activeChip_isTheLastOneAtOrBelowTheZoom() {
        val presets = ZoomPresets.build(0.5f, 10f, null) // .5, 1, 2
        assertEquals(0, ZoomPresets.activeIndex(presets, 0.5f))
        assertEquals(0, ZoomPresets.activeIndex(presets, 0.8f))
        assertEquals(1, ZoomPresets.activeIndex(presets, 1f))
        assertEquals(1, ZoomPresets.activeIndex(presets, 1.6f))
        assertEquals(2, ZoomPresets.activeIndex(presets, 5f))
        assertEquals(0, ZoomPresets.activeIndex(presets, 0.3f))
        assertEquals(-1, ZoomPresets.activeIndex(emptyList(), 1f))
    }

    @Test
    fun labels_lookLikeTheStockCamera() {
        assertEquals(".5", ZoomPresets.format(0.5f))
        assertEquals(".6", ZoomPresets.format(0.6f))
        assertEquals("1x", ZoomPresets.format(1f))
        assertEquals("2x", ZoomPresets.format(2f))
        assertEquals("1.4x", ZoomPresets.format(1.4f))
    }

    @Test
    fun theLitChip_showsTheLiveZoom_otherChipsShowTheirOwn() {
        val one = ZoomPreset(1f)
        assertEquals("1.4x", ZoomPresets.label(one, isActive = true, zoom = 1.4f))
        assertEquals("1x", ZoomPresets.label(one, isActive = false, zoom = 1.4f))
        assertEquals("1x", ZoomPresets.label(one, isActive = true, zoom = 1.02f))
    }

    @Test
    fun relativeZoom_fromFocalLengths() {
        // Main: 6 mm lens on a 6.4 mm wide sensor. Wide: 2.2 mm on a 4.7 mm sensor.
        val r = ZoomPresets.relativeZoom(2.2f, 4.7f, 6f, 6.4f)!!
        assertEquals(0.499f, r, 0.01f)
        assertNull(ZoomPresets.relativeZoom(0f, 4.7f, 6f, 6.4f))
    }
}
