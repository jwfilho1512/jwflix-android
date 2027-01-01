package com.jwflix.mobile.ui.theme

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A luz do ambiente: a cor da capa em destaque se espalha pelo fundo do app inteiro. */
@Stable
class AmbientState {
    internal var color by mutableStateOf<Color?>(null)
    private var owner: Any? = null

    fun glow(source: Any, value: Color) {
        owner = source
        color = value
    }

    /** Só apaga se a luz ainda é de quem pediu; a tela seguinte pode já ter acendido a dela. */
    fun release(source: Any) {
        if (owner === source) {
            owner = null
            color = null
        }
    }
}

val LocalAmbient = staticCompositionLocalOf { AmbientState() }

/** Acende o ambiente com [color] enquanto a tela estiver visível. */
@Composable
fun AmbientGlow(color: Color?) {
    val ambient = LocalAmbient.current
    val source = remember { Any() }
    // Sem cor ainda (capa carregando) ou capa neutra: a luz de antes fica, em vez de piscar na cor do tema.
    LaunchedEffect(color) { if (color != null) ambient.glow(source, color) }
    DisposableEffect(Unit) { onDispose { ambient.release(source) } }
}

private val knownColors = LruCache<String, Int>(400)
private const val NO_COLOR = 0

/** Cor que a imagem emite, ou null enquanto carrega ou se ela é neutra. */
@Composable
fun rememberImageColor(url: String?): Color? {
    val context = LocalContext.current
    // A cor já conhecida entra no primeiro quadro, junto com a tela.
    var color by remember { mutableStateOf(url?.let(knownColors::get)?.takeIf { it != NO_COLOR }?.let { Color(it) }) }
    LaunchedEffect(url) {
        if (url == null) {
            color = null
            return@LaunchedEffect
        }
        val known = knownColors.get(url)
        if (known != null) {
            color = known.takeIf { it != NO_COLOR }?.let { Color(it) }
            return@LaunchedEffect
        }
        val request = ImageRequest.Builder(context).data(url).size(48).allowHardware(false).build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: return@LaunchedEffect
        val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@LaunchedEffect
        val picked = withContext(Dispatchers.Default) { AmbientColor.pick(pixels(bitmap)) }
        knownColors.put(url, picked ?: NO_COLOR)
        color = picked?.let { Color(it) }
    }
    return color
}

private fun pixels(source: Bitmap): IntArray {
    val small = Bitmap.createScaledBitmap(source, 32, 32, true)
    return IntArray(32 * 32).also { small.getPixels(it, 0, 32, 0, 0, 32, 32) }
}

/** Grão bem fino por cima dos degradês escuros, para não aparecerem faixas em telas OLED. */
private fun grain(): ShaderBrush {
    val size = 96
    val random = Random(7)
    val noise = IntArray(size * size) {
        val value = random.nextInt(256)
        (10 shl 24) or (value shl 16) or (value shl 8) or value
    }
    val bitmap = Bitmap.createBitmap(noise, size, size, Bitmap.Config.ARGB_8888)
    return ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/** Fundo vivo do app: três luzes que se movem devagar e assumem a cor do que está em destaque. */
@Composable
fun AmbientBackground(state: AmbientState, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = palette
    val main by animateColorAsState(state.color ?: colors.accent, tween(1100), label = "luz principal")
    val drift = rememberInfiniteTransition(label = "fundo")
    val angle by drift.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(32_000, easing = LinearEasing), RepeatMode.Restart),
        label = "deriva",
    )
    val texture = remember { grain() }
    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(colors.background)
                light(main, 0.46f, Offset(0.22f + 0.14f * cos(angle), 0.10f + 0.05f * sin(angle)), 0.95f)
                light(colors.accent, 0.22f, Offset(0.92f + 0.10f * sin(angle), 0.42f + 0.08f * cos(angle)), 0.75f)
                light(main, 0.14f, Offset(0.30f + 0.20f * sin(angle), 1.02f), 0.80f)
                drawRect(texture)
            },
        content = content,
    )
}

private fun DrawScope.light(color: Color, alpha: Float, center: Offset, radius: Float) {
    val at = Offset(center.x * size.width, center.y * size.height)
    // O raio acompanha o lado menor até certo ponto, para tablets e telas deitadas não virarem uma cor só.
    val reach = radius * minOf(size.maxDimension * 0.62f, size.minDimension * 1.35f)
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = alpha),
            0.45f to color.copy(alpha = alpha * 0.38f),
            1f to Color.Transparent,
            center = at,
            radius = reach,
        ),
        radius = reach,
        center = at,
    )
}
