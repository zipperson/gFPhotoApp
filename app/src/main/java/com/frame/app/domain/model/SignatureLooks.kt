package com.frame.app.domain.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow

/**
 * Siyot's own LUT looks, shipped with the app.
 *
 * Each look is a colour recipe written here from scratch (tone curve, hue
 * shifts, split toning), not derived from anyone else's LUT file, so we're
 * free to distribute it. At startup each recipe is evaluated over a
 * [SIZE]-point grid into a [CubeLut], so it previews and bakes exactly like an
 * imported `.cube`.
 *
 * All maths is on 0..1 RGB. Pure Kotlin, unit tested.
 */
object SignatureLooks {

    /** 33 points is the common LUT size: smooth, and ~36k entries per look. */
    const val SIZE = 33

    /** A recipe: input RGB (0..1) to output RGB (0..1). */
    fun interface Recipe {
        fun map(r: Float, g: Float, b: Float): FloatArray
    }

    /** One shipped look, before it's turned into a table. */
    class Spec(
        val id: String,
        val name: String,
        val vignette: Float,
        val grain: Float,
        val recipe: Recipe,
    )

    /**
     * Warm consumer film: faded blacks, warm mids and highlights, greens leaning
     * olive, blues leaning cyan, a touch of grain.
     */
    val WARM_FILM = Spec("siyot:warm-film", "Warm Film", vignette = 0.25f, grain = 0.25f) { r, g, b ->
        val hsv = toHsv(r, g, b)
        val greens = hueWeight(hsv[0], 120f, 50f)
        val blues = hueWeight(hsv[0], 220f, 45f)
        val warms = hueWeight(hsv[0], 40f, 40f)
        hsv[0] -= 14f * greens + 10f * blues
        hsv[1] *= (1f - 0.18f * greens) * (1f - 0.10f * blues) * (1f + 0.10f * warms)
        val c = fromHsv(hsv)
        for (i in 0..2) c[i] = fade(sCurve(c[i], 0.25f), black = 0.035f, white = 0.975f)
        floatArrayOf(
            c[0] * 1.03f + 0.010f,
            c[1] * 1.00f + 0.005f,
            c[2] * 0.90f + 0.020f,
        ).clamped()
    }

    /**
     * Cinematic portrait: gentle contrast with a soft shoulder, cool shadows and
     * warm highlights that cancel out on mid grey, skin tones kept, other
     * colours calmed, blues pulled toward teal.
     */
    val PORTRAIT = Spec("siyot:portrait", "Portrait", vignette = 0.20f, grain = 0.08f) { r, g, b ->
        val hsv = toHsv(r, g, b)
        val skin = hueWeight(hsv[0], 25f, 30f)
        val blues = hueWeight(hsv[0], 205f, 50f)
        val greens = hueWeight(hsv[0], 110f, 45f)
        hsv[0] += 16f * greens - 12f * blues
        hsv[1] *= lerp(0.82f, 0.95f, skin) * (1f - 0.32f * greens)
        val c = fromHsv(hsv)
        for (i in 0..2) c[i] = fade(sCurve(c[i], 0.30f), black = 0.02f, white = 0.985f)
        val y = luma(c[0], c[1], c[2])
        val shadow = (1f - y) * (1f - y)
        val highlight = y * y
        floatArrayOf(
            c[0] - 0.025f * shadow + 0.030f * highlight,
            c[1] + 0.010f * shadow + 0.008f * highlight,
            c[2] + 0.035f * shadow - 0.035f * highlight,
        ).clamped()
    }

    /**
     * Dreamy: pastel colour, low contrast with lifted shadows, highlights that
     * glow toward a soft warm white, lavender in the shadows.
     */
    val DREAMY = Spec("siyot:dreamy", "Dreamy", vignette = 0f, grain = 0.10f) { r, g, b ->
        // Pastel: pull colour toward grey.
        val y0 = luma(r, g, b)
        val c = floatArrayOf(lerp(y0, r, 0.78f), lerp(y0, g, 0.78f), lerp(y0, b, 0.78f))
        for (i in 0..2) c[i] = fade(c[i].coerceIn(0f, 1f).pow(0.88f), black = 0.07f, white = 0.95f)
        val y = luma(c[0], c[1], c[2])
        val glow = 0.30f * smoothstep(0.55f, 1f, y)
        val warmWhite = floatArrayOf(1f, 0.95f, 0.95f)
        for (i in 0..2) c[i] = lerp(c[i], warmWhite[i], glow)
        val shadow = (1f - y) * (1f - y)
        floatArrayOf(
            (c[0] + 0.015f * shadow) * 1.02f,
            c[1] - 0.005f * shadow,
            c[2] + 0.035f * shadow,
        ).clamped()
    }

    val specs: List<Spec> = listOf(WARM_FILM, PORTRAIT, DREAMY)

    /** Evaluates [recipe] on a [size]^3 grid, red fastest (the `.cube` order). */
    fun bake(recipe: Recipe, size: Int = SIZE, title: String? = null): CubeLut {
        val n = (size - 1).toFloat()
        val data = FloatArray(size * size * size * 3)
        var i = 0
        for (bi in 0 until size) for (gi in 0 until size) for (ri in 0 until size) {
            val out = recipe.map(ri / n, gi / n, bi / n)
            data[i++] = out[0]; data[i++] = out[1]; data[i++] = out[2]
        }
        return CubeLut(title, size, data)
    }

    /** All shipped looks as ready-to-use [CustomLook]s. ~100k recipe calls: run off the main thread. */
    fun build(): List<CustomLook> = specs.map { spec ->
        CustomLook(
            id = spec.id,
            name = spec.name,
            lut = bake(spec.recipe, title = spec.name),
            builtIn = true,
            vignette = spec.vignette,
            grain = spec.grain,
        )
    }

    // ---- colour helpers ----

    /** Rec. 709 luma. */
    internal fun luma(r: Float, g: Float, b: Float) = 0.2126f * r + 0.7152f * g + 0.0722f * b

    /** Blends [x] toward a smoothstep S-curve by [amount]: more contrast, no clipping. */
    internal fun sCurve(x: Float, amount: Float): Float {
        val v = x.coerceIn(0f, 1f)
        return lerp(v, v * v * (3f - 2f * v), amount)
    }

    /** Maps 0..1 onto [black]..[white]: faded blacks and soft whites. */
    internal fun fade(x: Float, black: Float, white: Float) = black + (white - black) * x

    internal fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** 1 at [center] degrees, easing to 0 at [width] degrees away (around the hue circle). */
    internal fun hueWeight(hue: Float, center: Float, width: Float): Float {
        val d = abs(((hue - center) % 360f + 540f) % 360f - 180f)
        return if (d >= width) 0f else 0.5f * (1f + cos(PI.toFloat() * d / width))
    }

    /** RGB to [hue 0..360, saturation 0..1, value 0..1]. */
    internal fun toHsv(r: Float, g: Float, b: Float): FloatArray {
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val h = when {
            delta == 0f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }
        val s = if (max == 0f) 0f else delta / max
        return floatArrayOf((h + 360f) % 360f, s, max)
    }

    internal fun fromHsv(hsv: FloatArray): FloatArray {
        val h = ((hsv[0] % 360f) + 360f) % 360f
        val s = hsv[1].coerceIn(0f, 1f)
        val v = hsv[2]
        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r, g, b) = when ((h / 60f).toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return floatArrayOf(r + m, g + m, b + m)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun FloatArray.clamped(): FloatArray {
        for (i in indices) this[i] = this[i].coerceIn(0f, 1f)
        return this
    }
}
