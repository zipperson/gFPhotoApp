package com.frame.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SignatureLooksTest {

    private fun map(spec: SignatureLooks.Spec, r: Float, g: Float, b: Float) = spec.recipe.map(r, g, b)

    @Test
    fun `hsv round trip is lossless`() {
        val colours = listOf(
            floatArrayOf(0.9f, 0.2f, 0.1f), floatArrayOf(0.1f, 0.8f, 0.3f),
            floatArrayOf(0.2f, 0.3f, 0.9f), floatArrayOf(0.5f, 0.5f, 0.5f),
            floatArrayOf(0.95f, 0.1f, 0.7f), floatArrayOf(0f, 0f, 0f),
        )
        for (c in colours) {
            val back = SignatureLooks.fromHsv(SignatureLooks.toHsv(c[0], c[1], c[2]))
            for (i in 0..2) assertEquals(c[i], back[i], 1e-4f)
        }
    }

    @Test
    fun `hue weight peaks at centre, fades to zero, wraps around 360`() {
        assertEquals(1f, SignatureLooks.hueWeight(120f, 120f, 50f), 1e-6f)
        assertEquals(0f, SignatureLooks.hueWeight(170f, 120f, 50f), 1e-6f)
        // 355 deg is 10 deg from 5 deg across the wrap: cos bump gives 0.75.
        assertEquals(0.75f, SignatureLooks.hueWeight(355f, 5f, 30f), 1e-5f)
    }

    @Test
    fun `every look stays in range across the whole grid`() {
        for (spec in SignatureLooks.specs) {
            val lut = SignatureLooks.bake(spec.recipe, size = 9)
            for (r in 0..8) for (g in 0..8) for (b in 0..8) {
                val out = lut.sample(r / 8f, g / 8f, b / 8f)
                out.forEach { assertTrue("${spec.name} out of range", it in 0f..1f) }
            }
        }
    }

    @Test
    fun `build makes three non-removable looks with unique ids`() {
        val looks = SignatureLooks.build()
        assertEquals(3, looks.size)
        assertTrue(looks.all { it.builtIn })
        assertEquals(3, looks.map { it.id }.toSet().size)
        assertTrue(looks.all { it.lut.size == SignatureLooks.SIZE && it.lut.hasDefaultDomain })
    }

    @Test
    fun `warm film warms mid grey and fades blacks`() {
        val grey = map(SignatureLooks.WARM_FILM, 0.5f, 0.5f, 0.5f)
        assertTrue("red above blue", grey[0] > grey[2] + 0.03f)
        val black = map(SignatureLooks.WARM_FILM, 0f, 0f, 0f)
        assertTrue("faded black", black.all { it > 0.02f })
        val white = map(SignatureLooks.WARM_FILM, 1f, 1f, 1f)
        assertTrue("soft white", white[2] < 1f)
    }

    @Test
    fun `warm film turns greens toward olive`() {
        val green = floatArrayOf(0.25f, 0.6f, 0.25f)
        val inHue = SignatureLooks.toHsv(green[0], green[1], green[2])[0]
        val out = map(SignatureLooks.WARM_FILM, green[0], green[1], green[2])
        val outHue = SignatureLooks.toHsv(out[0], out[1], out[2])[0]
        assertTrue("hue moved toward yellow: $inHue -> $outHue", outHue < inHue - 5f)
    }

    @Test
    fun `portrait keeps mid grey neutral but splits shadows cool and highlights warm`() {
        val grey = map(SignatureLooks.PORTRAIT, 0.5f, 0.5f, 0.5f)
        assertTrue(abs(grey[0] - grey[2]) < 0.02f)
        val shadow = map(SignatureLooks.PORTRAIT, 0.15f, 0.15f, 0.15f)
        assertTrue("cool shadows", shadow[2] > shadow[0])
        val highlight = map(SignatureLooks.PORTRAIT, 0.85f, 0.85f, 0.85f)
        assertTrue("warm highlights", highlight[0] > highlight[2])
    }

    @Test
    fun `portrait keeps skin colour more than other colours`() {
        fun satDrop(r: Float, g: Float, b: Float): Float {
            val inSat = SignatureLooks.toHsv(r, g, b)[1]
            val o = map(SignatureLooks.PORTRAIT, r, g, b)
            return inSat - SignatureLooks.toHsv(o[0], o[1], o[2])[1]
        }
        val skin = satDrop(0.85f, 0.62f, 0.50f)
        val green = satDrop(0.30f, 0.65f, 0.30f)
        assertTrue("skin $skin vs green $green", skin < green)
    }

    @Test
    fun `dreamy lowers contrast, lifts shadows and mutes colour`() {
        val black = map(SignatureLooks.DREAMY, 0f, 0f, 0f)
        assertTrue(black.all { it > 0.06f })
        val white = map(SignatureLooks.DREAMY, 1f, 1f, 1f)
        val range = SignatureLooks.luma(white[0], white[1], white[2]) -
            SignatureLooks.luma(black[0], black[1], black[2])
        assertTrue("contrast reduced: $range", range < 0.9f)
        val red = map(SignatureLooks.DREAMY, 0.9f, 0.1f, 0.1f)
        val sat = SignatureLooks.toHsv(red[0], red[1], red[2])[1]
        assertTrue("pastel: $sat", sat < 0.8f)
        assertFalse("shadows lavender, not green", black[1] > black[2])
    }

    @Test
    fun `signature looks bring their own vignette and grain, scaled by strength`() {
        val look = SignatureLooks.build().first { it.id == SignatureLooks.WARM_FILM.id }
        val applied = AppliedFilter(custom = look, intensity = 0.5f)
        assertEquals(SignatureLooks.WARM_FILM.vignette * 0.5f, applied.vignette, 1e-6f)
        assertEquals(SignatureLooks.WARM_FILM.grain * 0.5f, applied.grain, 1e-6f)
        assertEquals(null, applied.matrix)
    }
}
