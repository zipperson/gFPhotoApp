package com.frame.app.platform.filter

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import com.frame.app.domain.model.CustomLook

/**
 * Live preview of an imported `.cube` look on the GPU.
 *
 * A colour matrix can't express a LUT, so the preview uses an AGSL shader
 * (`RuntimeShader`), which Android only offers from 13 (API 33). On older
 * versions [isSupported] is false and the preview stays unfiltered; the saved
 * photo still gets the look, because [PhotoFilterProcessor] applies it on the CPU.
 *
 * The LUT is uploaded as a 2D texture: one `size x size` slice per blue step,
 * side by side. The shader does bilinear red/green lookups with the GPU's
 * texture filtering and blends between the two nearest blue slices, which is
 * a full trilinear lookup, matching [com.frame.app.domain.model.CubeLut.sample].
 */
object LutPreview {

    val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private const val SHADER = """
        uniform shader content;
        uniform shader lut;
        uniform float size;
        uniform float intensity;

        half4 main(float2 coord) {
            half4 c = content.eval(coord);
            float3 rgb = clamp(float3(c.rgb), 0.0, 1.0);
            float n = size - 1.0;
            float bz = rgb.b * n;
            float b0 = floor(bz);
            float b1 = min(b0 + 1.0, n);
            float f = bz - b0;
            // +0.5 samples texel centres, so filtering never bleeds between slices.
            float2 rg = float2(rgb.r * n + 0.5, rgb.g * n + 0.5);
            float3 s0 = float3(lut.eval(float2(b0 * size, 0.0) + rg).rgb);
            float3 s1 = float3(lut.eval(float2(b1 * size, 0.0) + rg).rgb);
            float3 looked = mix(s0, s1, f);
            return half4(half3(mix(rgb, looked, intensity)), c.a);
        }
    """

    // One look is on screen at a time; keep its texture until another is chosen.
    private var cachedId: String? = null
    private var cachedShader: BitmapShader? = null
    private var cachedBitmap: Bitmap? = null

    /** A render effect that shows [look] at [intensity], or null if unsupported. */
    fun effectFor(look: CustomLook, intensity: Float): RenderEffect? {
        if (!isSupported || !look.lut.hasDefaultDomain) return null
        return runCatching { build(look, intensity) }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun build(look: CustomLook, intensity: Float): RenderEffect {
        val lutShader = textureFor(look)
        val shader = RuntimeShader(SHADER).apply {
            setInputShader("lut", lutShader)
            setFloatUniform("size", look.lut.size.toFloat())
            setFloatUniform("intensity", intensity.coerceIn(0f, 1f))
        }
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    @Synchronized
    private fun textureFor(look: CustomLook): BitmapShader {
        cachedShader?.let { if (cachedId == look.id) return it }
        val size = look.lut.size
        val bitmap = Bitmap.createBitmap(
            look.lut.toTexturePixels(), size * size, size, Bitmap.Config.ARGB_8888,
        )
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
        // Not recycled: a render effect still on screen may hold the old texture.
        cachedId = look.id
        cachedBitmap = bitmap
        cachedShader = shader
        return shader
    }
}
