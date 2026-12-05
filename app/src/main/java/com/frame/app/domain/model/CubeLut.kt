package com.frame.app.domain.model

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A 3D colour lookup table (LUT): for every input colour, the colour to turn it
 * into. This is the standard way looks are shared (Lightroom, Photoshop,
 * DaVinci and phone editors all export them as `.cube` files), and it
 * reproduces a look exactly, which a simple colour matrix can't.
 *
 * [data] holds `size^3` RGB triples (0..1), with red changing fastest, then
 * green, then blue, as the `.cube` format defines. Input colours are first
 * mapped through [domainMin]..[domainMax] (usually 0..1).
 *
 * Pure Kotlin, no Android types, so it's unit tested.
 */
class CubeLut(
    val title: String?,
    val size: Int,
    private val data: FloatArray,
    private val domainMin: FloatArray = floatArrayOf(0f, 0f, 0f),
    private val domainMax: FloatArray = floatArrayOf(1f, 1f, 1f),
) {
    init {
        require(size in MIN_SIZE..MAX_SIZE) { "LUT size $size is out of range" }
        require(data.size == size * size * size * 3) { "LUT data doesn't match its size" }
    }

    /**
     * The look's output for an input colour (each 0..1), blended with the input
     * by [intensity] (0 = untouched, 1 = full look). Trilinear interpolation
     * between the eight nearest table entries, so gradients stay smooth.
     */
    fun sample(r: Float, g: Float, b: Float, intensity: Float = 1f): FloatArray {
        val n = size - 1
        val x = normalize(r, 0) * n
        val y = normalize(g, 1) * n
        val z = normalize(b, 2) * n

        val x0 = floor(x).toInt().coerceIn(0, n); val x1 = (x0 + 1).coerceAtMost(n); val fx = x - x0
        val y0 = floor(y).toInt().coerceIn(0, n); val y1 = (y0 + 1).coerceAtMost(n); val fy = y - y0
        val z0 = floor(z).toInt().coerceIn(0, n); val z1 = (z0 + 1).coerceAtMost(n); val fz = z - z0

        val out = FloatArray(3)
        val t = intensity.coerceIn(0f, 1f)
        val input = floatArrayOf(r, g, b)
        for (c in 0..2) {
            fun at(xi: Int, yi: Int, zi: Int) = data[((zi * size + yi) * size + xi) * 3 + c]
            val c00 = lerp(at(x0, y0, z0), at(x1, y0, z0), fx)
            val c10 = lerp(at(x0, y1, z0), at(x1, y1, z0), fx)
            val c01 = lerp(at(x0, y0, z1), at(x1, y0, z1), fx)
            val c11 = lerp(at(x0, y1, z1), at(x1, y1, z1), fx)
            val looked = lerp(lerp(c00, c10, fy), lerp(c01, c11, fy), fz).coerceIn(0f, 1f)
            out[c] = lerp(input[c], looked, t)
        }
        return out
    }

    /**
     * Applies the look to a packed ARGB pixel (as Android bitmaps store them),
     * keeping its alpha. Used to bake the look into a saved photo.
     */
    fun applyArgb(argb: Int, intensity: Float = 1f): Int {
        val a = argb ushr 24
        val out = sample(
            ((argb shr 16) and 0xFF) / 255f,
            ((argb shr 8) and 0xFF) / 255f,
            (argb and 0xFF) / 255f,
            intensity,
        )
        return (a shl 24) or (to8(out[0]) shl 16) or (to8(out[1]) shl 8) or to8(out[2])
    }

    /**
     * Applies the look to a run of packed ARGB pixels in place. Same result as
     * [applyArgb] per pixel, but allocation-free, for baking a whole photo
     * (tens of millions of lookups) without stalling on garbage collection.
     */
    fun applyRow(pixels: IntArray, intensity: Float = 1f, count: Int = pixels.size) {
        val t = intensity.coerceIn(0f, 1f)
        val n = size - 1
        val sizeSq = size * size
        for (i in 0 until count) {
            val p = pixels[i]
            val ri = ((p shr 16) and 0xFF) / 255f
            val gi = ((p shr 8) and 0xFF) / 255f
            val bi = (p and 0xFF) / 255f
            val x = normalize(ri, 0) * n
            val y = normalize(gi, 1) * n
            val z = normalize(bi, 2) * n
            val x0 = x.toInt().coerceIn(0, n); val x1 = (x0 + 1).coerceAtMost(n); val fx = x - x0
            val y0 = y.toInt().coerceIn(0, n); val y1 = (y0 + 1).coerceAtMost(n); val fy = y - y0
            val z0 = z.toInt().coerceIn(0, n); val z1 = (z0 + 1).coerceAtMost(n); val fz = z - z0
            // Corner offsets into data (times 3 for RGB).
            val i000 = (z0 * sizeSq + y0 * size + x0) * 3
            val i100 = (z0 * sizeSq + y0 * size + x1) * 3
            val i010 = (z0 * sizeSq + y1 * size + x0) * 3
            val i110 = (z0 * sizeSq + y1 * size + x1) * 3
            val i001 = (z1 * sizeSq + y0 * size + x0) * 3
            val i101 = (z1 * sizeSq + y0 * size + x1) * 3
            val i011 = (z1 * sizeSq + y1 * size + x0) * 3
            val i111 = (z1 * sizeSq + y1 * size + x1) * 3
            var out = p and (0xFF shl 24)
            for (c in 0..2) {
                val c00 = lerp(data[i000 + c], data[i100 + c], fx)
                val c10 = lerp(data[i010 + c], data[i110 + c], fx)
                val c01 = lerp(data[i001 + c], data[i101 + c], fx)
                val c11 = lerp(data[i011 + c], data[i111 + c], fx)
                val looked = lerp(lerp(c00, c10, fy), lerp(c01, c11, fy), fz).coerceIn(0f, 1f)
                val input = when (c) { 0 -> ri; 1 -> gi; else -> bi }
                out = out or (to8(lerp(input, looked, t)) shl (16 - 8 * c))
            }
            pixels[i] = out
        }
    }

    /**
     * The table as a 2D image for the GPU preview: `size * size` wide and
     * `size` tall, one horizontal slice per blue step. Pixel (x, y) holds the
     * entry for red = x % size, green = y, blue = x / size.
     */
    fun toTexturePixels(): IntArray {
        val width = size * size
        val pixels = IntArray(width * size)
        for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
            val i = ((b * size + g) * size + r) * 3
            pixels[g * width + b * size + r] =
                (0xFF shl 24) or (to8(data[i]) shl 16) or (to8(data[i + 1]) shl 8) or to8(data[i + 2])
        }
        return pixels
    }

    /** True when the domain is the default 0..1, which the GPU preview assumes. */
    val hasDefaultDomain: Boolean
        get() = domainMin.all { it == 0f } && domainMax.all { it == 1f }

    private fun normalize(v: Float, channel: Int): Float {
        val lo = domainMin[channel]
        val hi = domainMax[channel]
        return ((v - lo) / (hi - lo)).coerceIn(0f, 1f)
    }

    companion object {
        const val MIN_SIZE = 2

        /** Bigger tables add nothing visible on a phone and cost memory (65^3 is ~3 MB). */
        const val MAX_SIZE = 65

        private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
        private fun to8(v: Float) = (v.coerceIn(0f, 1f) * 255f).roundToInt()
    }
}

/**
 * A LUT look: one the user imported from a `.cube` file, or one of Siyot's
 * own ([SignatureLooks], [builtIn] = true, which can't be removed).
 *
 * @property id stable id (the stored file's name), used for selection and deletion
 * @property name what the chip shows: the file's TITLE, or its file name
 * @property vignette corner darkening at full strength, 0..1 (imported looks: 0)
 * @property grain noise strength at full strength, 0..1 (imported looks: 0)
 */
class CustomLook(
    val id: String,
    val name: String,
    val lut: CubeLut,
    val builtIn: Boolean = false,
    val vignette: Float = 0f,
    val grain: Float = 0f,
) {
    override fun equals(other: Any?) = other is CustomLook && other.id == id
    override fun hashCode() = id.hashCode()
    override fun toString() = "CustomLook($id, $name)"
}

/** Result of reading a `.cube` file. [message] is safe to show the user. */
sealed interface CubeParseResult {
    data class Ok(val lut: CubeLut) : CubeParseResult
    data class Error(val message: String) : CubeParseResult
}

/** Reads the Adobe/Resolve `.cube` text format (3D LUTs only). */
object CubeParser {

    fun parse(text: String): CubeParseResult {
        var title: String? = null
        var size = 0
        var domainMin = floatArrayOf(0f, 0f, 0f)
        var domainMax = floatArrayOf(1f, 1f, 1f)
        var values: FloatArray? = null
        var count = 0

        for ((lineIndex, raw) in text.lineSequence().withIndex()) {
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) continue
            val keyword = line.substringBefore(' ').substringBefore('\t').uppercase()
            val rest = line.substring(keyword.length).trim()

            when (keyword) {
                "TITLE" -> title = rest.trim('"').takeIf { it.isNotBlank() }
                "LUT_1D_SIZE" -> return CubeParseResult.Error(
                    "That's a 1D LUT. Siyot needs a 3D LUT (.cube with LUT_3D_SIZE)."
                )
                "LUT_3D_SIZE" -> {
                    size = rest.toIntOrNull()
                        ?: return CubeParseResult.Error("The LUT size isn't a number (line ${lineIndex + 1}).")
                    if (size !in CubeLut.MIN_SIZE..CubeLut.MAX_SIZE) {
                        return CubeParseResult.Error(
                            "LUT size $size isn't supported. Use ${CubeLut.MIN_SIZE} to ${CubeLut.MAX_SIZE}."
                        )
                    }
                    values = FloatArray(size * size * size * 3)
                }
                "DOMAIN_MIN" -> domainMin = triple(rest)
                    ?: return CubeParseResult.Error("DOMAIN_MIN needs three numbers.")
                "DOMAIN_MAX" -> domainMax = triple(rest)
                    ?: return CubeParseResult.Error("DOMAIN_MAX needs three numbers.")
                "LUT_3D_INPUT_RANGE" -> {
                    val parts = rest.split(Regex("\\s+")).mapNotNull { it.toFloatOrNull() }
                    if (parts.size != 2) return CubeParseResult.Error("LUT_3D_INPUT_RANGE needs two numbers.")
                    domainMin = floatArrayOf(parts[0], parts[0], parts[0])
                    domainMax = floatArrayOf(parts[1], parts[1], parts[1])
                }
                else -> {
                    val rgb = triple(line)
                        ?: if (keyword.first().isLetter()) continue // unknown keyword: ignore, like other apps
                        else return CubeParseResult.Error("Line ${lineIndex + 1} isn't three numbers.")
                    val table = values
                        ?: return CubeParseResult.Error("The file has colour data before LUT_3D_SIZE.")
                    if (count >= size * size * size) {
                        return CubeParseResult.Error("The file has more colours than its size says.")
                    }
                    rgb.copyInto(table, count * 3)
                    count++
                }
            }
        }

        val table = values ?: return CubeParseResult.Error("This doesn't look like a .cube LUT (no LUT_3D_SIZE).")
        if (count != size * size * size) {
            return CubeParseResult.Error(
                "The file is incomplete: expected ${size * size * size} colours, found $count."
            )
        }
        for (c in 0..2) {
            if (domainMax[c] <= domainMin[c]) return CubeParseResult.Error("DOMAIN_MAX must be above DOMAIN_MIN.")
        }
        return CubeParseResult.Ok(CubeLut(title, size, table, domainMin, domainMax))
    }

    private fun triple(text: String): FloatArray? {
        val parts = text.trim().split(Regex("\\s+"))
        if (parts.size != 3) return null
        val nums = parts.map { it.toFloatOrNull() ?: return null }
        if (nums.any { it.isNaN() || it.isInfinite() }) return null
        return nums.toFloatArray()
    }
}
