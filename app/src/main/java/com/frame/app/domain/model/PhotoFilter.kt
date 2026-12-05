package com.frame.app.domain.model

/**
 * A "digicam" look applied to the live preview and to the saved photo.
 *
 * A look has three parts, all cheap enough to preview live:
 *  1. a colour matrix, built from separate, named controls (see below)
 *  2. a vignette: how much the corners darken (0 = none, 1 = black corners)
 *  3. grain: how visible the film/sensor noise is (0 = none)
 *
 * The preview and the saved photo use the same three parts, so what you see is
 * what you get (the grain pattern itself differs, its strength does not). This
 * type stays free of Android types.
 *
 * ### Why the controls are separate
 * An earlier version stretched each colour channel on its own to get contrast.
 * That also stretches the DIFFERENCES between channels, which is saturation, so
 * every look came out over-saturated. Now contrast acts on brightness only,
 * saturation is its own dial (below 1 mutes colour), and the colour tint is a
 * separate, gentle channel balance. A look's overall strength is a slider
 * ([AppliedFilter.intensity]) that blends it with the untouched photo.
 */
enum class PhotoFilter(
    val displayName: String,
    /** Brightness contrast around mid grey. 1 = none; above 1 deepens blacks. */
    private val contrast: Float = 1f,
    /** Colour strength. 1 = unchanged, 0 = black and white, below 1 mutes. */
    private val saturation: Float = 1f,
    /** Per-channel gain (R, G, B): warms or cools the picture. */
    private val gainR: Float = 1f,
    private val gainG: Float = 1f,
    private val gainB: Float = 1f,
    /** Per-channel offset on a 0..255 scale: tints the shadows. */
    private val offsetR: Float = 0f,
    private val offsetG: Float = 0f,
    private val offsetB: Float = 0f,
    /** Corner darkening, 0..1. */
    val vignette: Float = 0f,
    /** Noise strength, 0..1. */
    val grain: Float = 0f,
) {
    NONE("Original"),

    /**
     * Sony Cybershot-style compact: contrast with deep blacks, slightly muted
     * colour, warm highlights and teal-tinted shadows.
     */
    DIGICAM(
        "Digicam",
        contrast = 1.12f, saturation = 0.92f,
        gainR = 1.05f, gainG = 1.0f, gainB = 0.95f,
        offsetR = -4f, offsetG = 0f, offsetB = 3f,
        vignette = 0.35f, grain = 0.25f,
    ),

    /** Warm golden wash: yellowed highlights, olive greens, strong vignette. */
    GOLDEN_HOUR(
        "Golden",
        contrast = 1.06f, saturation = 0.88f,
        gainR = 1.15f, gainG = 1.02f, gainB = 0.80f,
        offsetR = -2f, offsetG = -4f, offsetB = 0f,
        vignette = 0.50f, grain = 0.30f,
    ),

    /** Burnt orange with near-black shadows, like lamplit film. */
    ORANGE(
        "Orange",
        contrast = 1.18f, saturation = 0.90f,
        gainR = 1.22f, gainG = 0.96f, gainB = 0.60f,
        offsetR = -10f, offsetG = -8f, offsetB = -6f,
        vignette = 0.60f, grain = 0.30f,
    ),

    /** Cool compact: cyan-blue shadows and a clean cool white. */
    COOL_CAM(
        "Cool Cam",
        contrast = 1.08f, saturation = 0.90f,
        gainR = 0.95f, gainG = 1.0f, gainB = 1.06f,
        offsetR = -2f, offsetG = 2f, offsetB = 6f,
        vignette = 0.35f, grain = 0.25f,
    ),

    /** Contrasty black and white with grain. */
    MONO(
        "Mono",
        contrast = 1.15f, saturation = 0f,
        vignette = 0.40f, grain = 0.35f,
    );

    val isActive: Boolean get() = this != NONE

    /**
     * The 4x5 Android `ColorMatrix` (row-major R, G, B, A; each row `[r, g, b, a,
     * offset]`, offsets on a 0..255 scale) for this look at [intensity], or null
     * when nothing should be applied.
     *
     * For each colour row `i`, with brightness `Y` (luma) and input `v`:
     *     out = gain * ( contrast * Y + saturation * (v - Y) + 128 * (1 - contrast) ) + offset
     * Contrast moves only `Y`; `v - Y` is the colour, scaled by saturation.
     * [intensity] (0..1) blends this with the identity, so 0 leaves the photo alone.
     */
    fun matrix(intensity: Float = 1f): FloatArray? {
        if (!isActive || intensity <= 0f) return null
        val t = intensity.coerceAtMost(1f)

        val luma = floatArrayOf(LUMA_R, LUMA_G, LUMA_B)
        val gains = floatArrayOf(gainR, gainG, gainB)
        val offsets = floatArrayOf(offsetR, offsetG, offsetB)

        val full = FloatArray(20)
        for (i in 0..2) {
            for (j in 0..2) {
                val identity = if (i == j) 1f else 0f
                full[i * 5 + j] = gains[i] * (saturation * identity + (contrast - saturation) * luma[j])
            }
            full[i * 5 + 4] = gains[i] * 128f * (1f - contrast) + offsets[i]
        }
        full[18] = 1f // alpha passes through

        val identityMatrix = FloatArray(20).also {
            it[0] = 1f; it[6] = 1f; it[12] = 1f; it[18] = 1f
        }
        return FloatArray(20) { k -> identityMatrix[k] + t * (full[k] - identityMatrix[k]) }
    }

    /** Applies the look to one 0..255 RGB pixel (clamped). Used for tests. */
    fun apply(r: Int, g: Int, b: Int, intensity: Float = 1f): Triple<Int, Int, Int> {
        val m = matrix(intensity) ?: return Triple(r, g, b)
        fun row(i: Int) = (m[i] * r + m[i + 1] * g + m[i + 2] * b + m[i + 4])
            .toInt().coerceIn(0, 255)
        return Triple(row(0), row(5), row(10))
    }

    private companion object {
        // Rec. 601 luma weights, the same ones Android's own saturation matrix uses.
        const val LUMA_R = 0.299f
        const val LUMA_G = 0.587f
        const val LUMA_B = 0.114f
    }
}

/**
 * A look together with how strongly it is applied. This is what the preview and
 * the saved photo both use. [intensity] is 0..1 and scales the colour change, the
 * vignette and the grain together.
 */
data class AppliedFilter(
    val filter: PhotoFilter = PhotoFilter.NONE,
    val intensity: Float = DEFAULT_INTENSITY,
    /** An imported `.cube` look. When set it replaces [filter]. */
    val custom: CustomLook? = null,
) {
    /** A look is chosen (built-in or imported), whatever the strength. */
    val hasLook: Boolean get() = custom != null || filter.isActive

    /** Something will actually change the picture. */
    val isActive: Boolean get() = hasLook && intensity > 0f

    /** Colour matrix for built-in looks; null for imported ones (they use [lut]). */
    val matrix: FloatArray? get() = if (custom != null) null else filter.matrix(intensity)

    /** The imported look's table, or null. */
    val lut: CubeLut? get() = if (intensity > 0f) custom?.lut else null

    // Imported looks carry no vignette or grain: the LUT is the whole look.
    val vignette: Float get() = if (custom != null) 0f else filter.vignette * intensity
    val grain: Float get() = if (custom != null) 0f else filter.grain * intensity

    companion object {
        /** Starts below full strength: a look should enhance a photo, not overwhelm it. */
        const val DEFAULT_INTENSITY = 0.7f
    }
}
