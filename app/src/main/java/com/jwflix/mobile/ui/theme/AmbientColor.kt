package com.jwflix.mobile.ui.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Escolhe a cor que a capa "emite": a faixa de matiz com mais cor viva, ignorando preto, branco e cinza.
 * Recebe pixels ARGB e devolve ARGB, ou null quando a capa não tem cor que valha a pena.
 */
object AmbientColor {
    private const val BUCKETS = 24

    fun pick(pixels: IntArray): Int? {
        val weight = FloatArray(BUCKETS)
        val red = FloatArray(BUCKETS)
        val green = FloatArray(BUCKETS)
        val blue = FloatArray(BUCKETS)
        for (pixel in pixels) {
            if (pixel ushr 24 < 128) continue
            val r = (pixel shr 16 and 0xFF) / 255f
            val g = (pixel shr 8 and 0xFF) / 255f
            val b = (pixel and 0xFF) / 255f
            val high = max(r, max(g, b))
            val low = min(r, min(g, b))
            val chroma = high - low
            if (chroma < 0.12f || high < 0.15f) continue
            val hue = when (high) {
                r -> ((g - b) / chroma).mod(6f)
                g -> (b - r) / chroma + 2f
                else -> (r - g) / chroma + 4f
            }
            val bucket = (hue / 6f * BUCKETS).toInt().coerceIn(0, BUCKETS - 1)
            // Tons médios pesam mais que os quase pretos e os estourados.
            val w = chroma * (1f - abs((high + low) / 2f - 0.5f))
            weight[bucket] += w
            red[bucket] += r * w
            green[bucket] += g * w
            blue[bucket] += b * w
        }
        val best = weight.indices.maxByOrNull { weight[it] } ?: return null
        if (weight[best] < 0.4f) return null
        return vivid(red[best] / weight[best], green[best] / weight[best], blue[best] / weight[best])
    }

    /** Mantém o matiz e leva a cor para um brilho que aparece sobre o fundo escuro sem ofuscar o texto. */
    private fun vivid(r: Float, g: Float, b: Float): Int {
        val high = max(r, max(g, b)).coerceAtLeast(0.01f)
        val scale = 0.82f / high
        fun channel(value: Float) = (value * scale * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }
}
