package com.jwflix.mobile.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.jwflix.mobile.ui.theme.palette

// O desenho é o logo do JWFlix de PC: traços de 13 em uma área de 308 x 82 (142 x 82 só com o "JW").
private val JW = listOf("M40 16V60a16.5 16.5 0 0 1-32 6", "M64 16L80 77L99 40L118 77L134 16")
private val FLIX = listOf("M164 77V16H198", "M164 46H192", "M219 16V77", "M244 42V77", "M268 42L299 77", "M299 42L268 77")
private const val PLAY_SHORT = "M94 10L94 24L106 17Z"
private const val PLAY_FULL = "M239 12L239 26L251 19Z"

private fun parse(data: String): Path = PathParser().parsePathString(data).toPath()

/** Logo do JWFlix. Com [animated], ele se desenha traço a traço quando aparece. */
@Composable
fun Logo(modifier: Modifier = Modifier, short: Boolean = false, animated: Boolean = false) {
    val colors = palette
    val width = if (short) 142f else 308f
    val accentStrokes = remember { JW.map(::parse) }
    val textStrokes = remember(short) { if (short) emptyList() else FLIX.map(::parse) }
    val play = remember(short) { parse(if (short) PLAY_SHORT else PLAY_FULL) }
    val reveal = remember { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(Unit) { if (animated) reveal.animateTo(1f, tween(1500, easing = FastOutSlowInEasing)) }

    Canvas(modifier.aspectRatio(width / 82f).semantics { contentDescription = "JWFlix" }) {
        val factor = size.width / width
        scale(factor, factor, pivot = Offset.Zero) {
            translate(top = -4f) {
                val line = Stroke(13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val strokes = accentStrokes.map { it to colors.accentLight } + textStrokes.map { it to colors.text }
                strokes.forEachIndexed { index, (path, color) ->
                    // Cada traço começa um pouco depois do anterior e todos terminam juntos.
                    val start = index * 0.55f / strokes.size
                    val part = ((reveal.value - start) / (1f - start)).coerceIn(0f, 1f)
                    when {
                        part >= 1f -> drawPath(path, color, style = line)
                        part > 0f -> {
                            val measure = PathMeasure().apply { setPath(path, false) }
                            val cut = Path()
                            measure.getSegment(0f, measure.length * part, cut, true)
                            drawPath(cut, color, style = line)
                        }
                    }
                }
                val dot = ((reveal.value - 0.8f) / 0.2f).coerceIn(0f, 1f)
                if (dot > 0f) {
                    drawPath(play, colors.accentLight, alpha = dot)
                    drawPath(play, colors.accentLight, alpha = dot, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}
