package com.frame.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeLutTest {

    /** Builds a .cube file whose every entry is [f] of its own grid position. */
    private fun cube(size: Int, header: String = "", f: (Float, Float, Float) -> Triple<Float, Float, Float>): String {
        val sb = StringBuilder(header).append("LUT_3D_SIZE $size\n")
        val n = (size - 1).toFloat()
        for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
            val (o1, o2, o3) = f(r / n, g / n, b / n)
            sb.append("$o1 $o2 $o3\n")
        }
        return sb.toString()
    }

    private fun parseOk(text: String): CubeLut {
        val result = CubeParser.parse(text)
        assertTrue("expected Ok, got $result", result is CubeParseResult.Ok)
        return (result as CubeParseResult.Ok).lut
    }

    private fun parseError(text: String): String {
        val result = CubeParser.parse(text)
        assertTrue("expected Error, got $result", result is CubeParseResult.Error)
        return (result as CubeParseResult.Error).message
    }

    // --- Parsing ---

    @Test
    fun parses_titleSizeAndData_ignoringCommentsAndBlankLines() {
        val text = "# made by test\nTITLE \"Warm Film\"\n\n" + cube(2) { r, g, b -> Triple(r, g, b) }
        val lut = parseOk(text)
        assertEquals("Warm Film", lut.title)
        assertEquals(2, lut.size)
    }

    @Test
    fun tolerates_trailingCommentsAndWindowsLineEndings() {
        val text = cube(2) { r, g, b -> Triple(r, g, b) }.replace("\n", " # c\r\n")
        assertEquals(2, parseOk(text).size)
    }

    @Test
    fun ignores_unknownKeywords() {
        val text = "LUT_IN_VIDEO_RANGE\n" + cube(2) { r, g, b -> Triple(r, g, b) }
        assertEquals(2, parseOk(text).size)
    }

    @Test
    fun rejects_1dLuts() {
        assertTrue(parseError("LUT_1D_SIZE 4\n0 0 0\n").contains("1D"))
    }

    @Test
    fun rejects_missingSize() {
        assertTrue(parseError("0 0 0\n1 1 1\n").contains("LUT_3D_SIZE"))
    }

    @Test
    fun rejects_outOfRangeSizes() {
        assertTrue(parseError("LUT_3D_SIZE 1\n").contains("isn't supported"))
        assertTrue(parseError("LUT_3D_SIZE 129\n").contains("isn't supported"))
    }

    @Test
    fun rejects_incompleteAndOverlongTables() {
        val full = cube(2) { r, g, b -> Triple(r, g, b) }
        val short = full.lines().dropLast(2).joinToString("\n")
        assertTrue(parseError(short).contains("incomplete"))
        assertTrue(parseError(full + "0 0 0\n").contains("more colours"))
    }

    @Test
    fun rejects_garbageDataLines() {
        val text = "LUT_3D_SIZE 2\n0 0\n"
        assertTrue(parseError(text).contains("three numbers"))
    }

    @Test
    fun rejects_anInvertedDomain() {
        val text = "DOMAIN_MIN 1 1 1\nDOMAIN_MAX 0 0 0\n" + cube(2) { r, g, b -> Triple(r, g, b) }
        assertTrue(parseError(text).contains("DOMAIN"))
    }

    // --- Sampling ---

    @Test
    fun identityLut_returnsTheInput() {
        val lut = parseOk(cube(17) { r, g, b -> Triple(r, g, b) })
        val out = lut.sample(0.2f, 0.55f, 0.9f)
        assertEquals(0.2f, out[0], 1e-4f)
        assertEquals(0.55f, out[1], 1e-4f)
        assertEquals(0.9f, out[2], 1e-4f)
    }

    @Test
    fun ordering_isRedFastestThenGreenThenBlue() {
        // Output = (b, r, g): swaps channels, so a wrong order would show up immediately.
        val lut = parseOk(cube(2) { r, g, b -> Triple(b, r, g) })
        val out = lut.sample(1f, 0f, 0f)   // pure red in
        assertEquals(0f, out[0], 1e-4f)
        assertEquals(1f, out[1], 1e-4f)
        assertEquals(0f, out[2], 1e-4f)
    }

    @Test
    fun interpolation_isLinearBetweenEntries() {
        // A 2-point LUT that inverts: halfway in, halfway out.
        val lut = parseOk(cube(2) { r, g, b -> Triple(1 - r, 1 - g, 1 - b) })
        val out = lut.sample(0.25f, 0.5f, 0.75f)
        assertEquals(0.75f, out[0], 1e-4f)
        assertEquals(0.5f, out[1], 1e-4f)
        assertEquals(0.25f, out[2], 1e-4f)
    }

    @Test
    fun intensity_blendsWithTheOriginal() {
        val lut = parseOk(cube(2) { _, _, _ -> Triple(1f, 1f, 1f) }) // everything to white
        assertEquals(0.2f, lut.sample(0.2f, 0.2f, 0.2f, intensity = 0f)[0], 1e-4f)
        assertEquals(0.6f, lut.sample(0.2f, 0.2f, 0.2f, intensity = 0.5f)[0], 1e-4f)
        assertEquals(1f, lut.sample(0.2f, 0.2f, 0.2f, intensity = 1f)[0], 1e-4f)
    }

    @Test
    fun domain_rescalesTheInput() {
        val text = "DOMAIN_MIN 0 0 0\nDOMAIN_MAX 2 2 2\n" + cube(2) { r, g, b -> Triple(r, g, b) }
        val lut = parseOk(text)
        // 1.0 sits halfway through a 0..2 domain.
        assertEquals(0.5f, lut.sample(1f, 1f, 1f)[0], 1e-4f)
        assertTrue(!lut.hasDefaultDomain)
    }

    @Test
    fun outputs_areClampedToZeroToOne() {
        val lut = parseOk(cube(2) { _, _, _ -> Triple(1.4f, -0.3f, 0.5f) })
        val out = lut.sample(0.5f, 0.5f, 0.5f)
        assertEquals(1f, out[0], 1e-6f)
        assertEquals(0f, out[1], 1e-6f)
    }

    // --- Pixels ---

    @Test
    fun applyArgb_keepsAlpha_andMatchesSample() {
        val lut = parseOk(cube(2) { r, g, b -> Triple(1 - r, 1 - g, 1 - b) })
        val out = lut.applyArgb(0x80FF0000.toInt())
        assertEquals(0x80, out ushr 24)
        assertEquals(0, (out shr 16) and 0xFF)
        assertEquals(255, (out shr 8) and 0xFF)
        assertEquals(255, out and 0xFF)
    }

    @Test
    fun applyRow_matchesApplyArgb_forEveryPixel() {
        // A non-trivial look (channel mix + curve) so interpolation is exercised.
        val lut = parseOk(cube(9) { r, g, b -> Triple((r * r + b) / 2f, g * 0.8f + 0.1f, 1 - r * g) })
        val pixels = IntArray(500) { i -> (0xFF shl 24) or ((i * 7919) and 0xFFFFFF) }
        val expected = pixels.map { lut.applyArgb(it, 0.7f) }
        lut.applyRow(pixels, 0.7f)
        assertEquals(expected, pixels.toList())
    }

    @Test
    fun applyRow_honoursCount_andLeavesTheRestAlone() {
        val lut = parseOk(cube(2) { _, _, _ -> Triple(1f, 1f, 1f) })
        val pixels = intArrayOf(0xFF000000.toInt(), 0xFF000000.toInt())
        lut.applyRow(pixels, 1f, count = 1)
        assertEquals(0xFFFFFFFF.toInt(), pixels[0])
        assertEquals(0xFF000000.toInt(), pixels[1])
    }

    @Test
    fun texture_layoutPutsBlueSlicesSideBySide() {
        val lut = parseOk(cube(2) { r, g, b -> Triple(r, g, b) })
        val px = lut.toTexturePixels()
        assertEquals(2 * 2 * 2, px.size) // width 4, height 2
        // (x = b * size + r, y = g): pick r=1, g=0, b=1 -> x=3, y=0.
        val p = px[0 * 4 + 3]
        assertEquals(255, (p shr 16) and 0xFF)
        assertEquals(0, (p shr 8) and 0xFF)
        assertEquals(255, p and 0xFF)
    }
}
