@file:OptIn(UnstableApi::class)

package com.jwflix.mobile.player

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.jwflix.mobile.data.EpgEntry
import com.jwflix.mobile.ui.components.ChannelLogo
import com.jwflix.mobile.ui.components.LiveBadge
import com.jwflix.mobile.ui.components.PrimaryButton
import com.jwflix.mobile.ui.components.ProgressLine
import com.jwflix.mobile.ui.components.QuietButton
import com.jwflix.mobile.ui.components.RoundButton
import com.jwflix.mobile.ui.components.pressable
import com.jwflix.mobile.ui.screens.clock
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Panel { NONE, CHANNELS, TRACKS }

private enum class Fit(val label: String, val mode: Int) {
    FIT("Ajustar", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("Preencher", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("Esticar", AspectRatioFrameLayout.RESIZE_MODE_FILL),
}

@Composable
fun PlayerScreen(
    controller: PlayerController,
    compact: Boolean,
    onBack: () -> Unit,
    onFloat: (() -> Unit)?,
    brightness: (Float) -> Float,
    volume: (Float) -> Float,
) {
    var controls by remember { mutableStateOf(true) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var fit by remember { mutableStateOf(Fit.FIT) }
    var touches by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(controls, controller.playing, touches, panel) {
        if (controls && controller.playing && panel == Panel.NONE) {
            delay(4_000)
            controls = false
        }
    }
    // Trocar de canal mostra o nome do que entrou.
    LaunchedEffect(controller.index) { controls = true; touches++ }
    LaunchedEffect(message) {
        if (message != null) {
            delay(900)
            message = null
        }
    }
    BackHandler(enabled = panel != Panel.NONE) { panel = Panel.NONE }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    useController = false
                    player = controller.player
                }
            },
            update = { it.resizeMode = fit.mode },
            modifier = Modifier.fillMaxSize(),
        )
        if (compact) return@Box

        Gestures(
            controller = controller,
            onTap = {
                if (panel != Panel.NONE) panel = Panel.NONE else controls = !controls
            },
            brightness = brightness,
            volume = volume,
        )
        AnimatedVisibility(controls && panel == Panel.NONE, enter = fadeIn(tween(180)), exit = fadeOut(tween(260))) {
            Controls(
                controller = controller,
                fit = fit,
                onBack = onBack,
                onFloat = onFloat,
                onFit = {
                    fit = Fit.entries[(fit.ordinal + 1) % Fit.entries.size]
                    message = fit.label
                    touches++
                },
                onPanel = { panel = it },
                onTouch = { touches++ },
            )
        }
        if (controller.buffering && controller.error == null && controller.countdown == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(74.dp), color = palette.accentLight, strokeWidth = 3.dp)
        }
        message?.let {
            Text(
                it,
                Modifier.align(Alignment.TopCenter).padding(top = 28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 18.dp, vertical = 9.dp),
                color = Color.White,
                style = Type.label,
            )
        }
        controller.error?.let { ErrorPanel(it, controller, onBack, Modifier.align(Alignment.Center)) }
        controller.countdown?.let { NextEpisode(it, controller, Modifier.align(Alignment.BottomEnd)) }
        AnimatedVisibility(
            panel != Panel.NONE,
            Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(300)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(240)) { it } + fadeOut(),
        ) {
            // O painel que está saindo continua desenhado até terminar de deslizar.
            val shown = remember { panel }
            SidePanel { if (shown == Panel.CHANNELS) Channels(controller) else TrackList(controller) }
        }
    }
}

// ---------- Gestos ----------

/** Um toque mostra os controles, dois nos lados pulam 10 s, e arrastar na vertical muda brilho ou volume. */
@Composable
private fun Gestures(controller: PlayerController, onTap: () -> Unit, brightness: (Float) -> Float, volume: (Float) -> Float) {
    val tap by rememberUpdatedState(onTap)
    val scope = rememberCoroutineScope()
    val left = remember { Animatable(0f) }
    val right = remember { Animatable(0f) }
    var level by remember { mutableStateOf<Pair<ImageVector, Float>?>(null) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) {
        if (!dragging) {
            delay(500)
            level = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = { at ->
                        if (controller.isLive) {
                            tap()
                        } else {
                            val back = at.x < size.width / 2
                            controller.seekBy(if (back) -10_000 else 10_000)
                            val flash = if (back) left else right
                            scope.launch {
                                flash.snapTo(1f)
                                flash.animateTo(0f, tween(650))
                            }
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                var onLeft = false
                detectVerticalDragGestures(
                    onDragStart = {
                        onLeft = it.x < size.width / 2
                        dragging = true
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, amount ->
                    change.consume()
                    val step = -amount / size.height * 1.3f
                    level = if (onLeft) Icons.Sun to brightness(step) else Icons.Volume to volume(step)
                }
            },
    ) {
        SkipFlash(Icons.Rewind, left, Modifier.align(Alignment.CenterStart).padding(start = 90.dp))
        SkipFlash(Icons.Skip, right, Modifier.align(Alignment.CenterEnd).padding(end = 90.dp))
        level?.let { (icon, value) ->
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = 28.dp).width(220.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, Modifier.size(20.dp), Color.White)
                Spacer(Modifier.width(12.dp))
                ProgressLine(value)
            }
        }
    }
}

@Composable
private fun SkipFlash(icon: ImageVector, flash: Animatable<Float, *>, modifier: Modifier) {
    Column(
        modifier.graphicsLayer {
            alpha = flash.value
            scaleX = 1f + (1f - flash.value) * 0.2f
            scaleY = scaleX
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(40.dp), Color.White)
        Text("10 s", color = Color.White, style = Type.label)
    }
}

// ---------- Controles ----------

@Composable
private fun Controls(
    controller: PlayerController,
    fit: Fit,
    onBack: () -> Unit,
    onFloat: (() -> Unit)?,
    onFit: () -> Unit,
    onPanel: (Panel) -> Unit,
    onTouch: () -> Unit,
) {
    val item = controller.current ?: return
    val clear = Color.Transparent
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.72f), 0.32f to clear, 0.62f to clear, 1f to Color.Black.copy(alpha = 0.82f)))
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = 22.dp, vertical = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Back, "Voltar", tint = Color.White, onClick = onBack)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title.name, color = Color.White, style = Type.section, maxLines = 1, overflow = TextOverflow.Ellipsis)
                item.episode?.let {
                    Text("T${it.season} E${it.number}  ${it.title}", color = Color.White.copy(alpha = 0.75f), style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (controller.audio.size > 1 || controller.subtitles.isNotEmpty()) {
                RoundButton(Icons.Tracks, "Áudio e legendas", tint = Color.White) { onPanel(Panel.TRACKS) }
                Spacer(Modifier.width(10.dp))
            }
            RoundButton(Icons.Aspect, "Tamanho da imagem: ${fit.label}", tint = Color.White, onClick = onFit)
            if (onFloat != null) {
                Spacer(Modifier.width(10.dp))
                RoundButton(Icons.Float, "Janela flutuante", tint = Color.White, onClick = onFloat)
            }
            if (controller.isLive && controller.items.size > 1) {
                Spacer(Modifier.width(10.dp))
                RoundButton(Icons.List, "Canais", tint = Color.White) { onPanel(Panel.CHANNELS) }
            }
        }

        if (controller.error == null && controller.countdown == null) Row(
            Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(34.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (controller.items.size > 1) {
                RoundButton(
                    Icons.Previous,
                    if (controller.isLive) "Canal anterior" else "Episódio anterior",
                    Modifier.graphicsLayer { alpha = if (controller.hasPrevious) 1f else 0.35f },
                    size = 54.dp,
                    tint = Color.White,
                ) { onTouch(); controller.previous() }
            }
            Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                // Durante a espera, o anel de carregamento ocupa este lugar.
                if (!controller.buffering) RoundButton(
                    if (controller.playing) Icons.Pause else Icons.Play,
                    if (controller.playing) "Pausar" else "Tocar",
                    size = 78.dp,
                    tint = palette.onAccent,
                    fill = palette.accent,
                ) { onTouch(); controller.togglePlay() }
            }
            if (controller.items.size > 1) {
                RoundButton(
                    Icons.Next,
                    if (controller.isLive) "Próximo canal" else "Próximo episódio",
                    Modifier.graphicsLayer { alpha = if (controller.hasNext) 1f else 0.35f },
                    size = 54.dp,
                    tint = Color.White,
                ) { onTouch(); controller.next() }
            }
        }

        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            if (controller.isLive) LiveInfo(controller.guide) else Timeline(controller, onTouch)
        }
    }
}

@Composable
private fun Timeline(controller: PlayerController, onTouch: () -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val duration = controller.durationMs
    val fraction = drag ?: if (duration > 0) controller.positionMs.toFloat() / duration else 0f
    val shownMs = drag?.let { (it * duration).toLong() } ?: controller.positionMs
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(clock(shownMs / 1000), color = Color.White, style = Type.label)
            Spacer(Modifier.weight(1f))
            if (duration > 0) Text("-${clock((duration - shownMs).coerceAtLeast(0) / 1000)}", color = Color.White.copy(alpha = 0.75f), style = Type.label)
        }
        val accent = palette.accentLight
        val buffered = if (duration > 0) controller.bufferedMs.toFloat() / duration else 0f
        val currentDuration by rememberUpdatedState(duration)
        val touch by rememberUpdatedState(onTouch)
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .semantics {
                    contentDescription = "Posição"
                    stateDescription = clock(shownMs / 1000)
                }
                .pointerInput(Unit) {
                    detectTapGestures { at ->
                        touch()
                        if (currentDuration > 0) controller.seekTo((at.x / size.width * currentDuration).toLong())
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = {
                            drag?.let { controller.seekTo((it * currentDuration).toLong()) }
                            drag = null
                            touch()
                        },
                        onDragCancel = { drag = null },
                    ) { change, _ ->
                        change.consume()
                        touch()
                        drag = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                }
                .drawBehind {
                    val thick = (if (drag != null) 8.dp else 5.dp).toPx()
                    val top = (size.height - thick) / 2
                    val round = CornerRadius(thick / 2)
                    fun bar(to: Float, color: Color) = drawRoundRect(color, Offset(0f, top), Size(size.width * to.coerceIn(0f, 1f), thick), round)
                    bar(1f, Color.White.copy(alpha = 0.22f))
                    bar(buffered, Color.White.copy(alpha = 0.28f))
                    bar(fraction, accent)
                    drawCircle(Color.White, (if (drag != null) 11.dp else 7.dp).toPx(), Offset(size.width * fraction.coerceIn(0f, 1f), size.height / 2))
                },
        )
    }
}

private val hourFormat = DateTimeFormatter.ofPattern("HH:mm")
private fun hour(seconds: Long): String = hourFormat.format(Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()))

@Composable
private fun LiveInfo(guide: List<EpgEntry>) {
    val now = System.currentTimeMillis() / 1000
    val current = guide.firstOrNull { now >= it.startSec && now < it.endSec }
    val next = guide.firstOrNull { it.startSec > now }
    Column(Modifier.padding(bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiveBadge()
            if (current != null) {
                Spacer(Modifier.width(12.dp))
                Text(current.title, Modifier.weight(1f, fill = false), color = Color.White, style = Type.item, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(12.dp))
                Text("${hour(current.startSec)} a ${hour(current.endSec)}", color = Color.White.copy(alpha = 0.7f), style = Type.small)
            }
        }
        if (current != null) ProgressLine(current.progress(now), Modifier.padding(top = 12.dp))
        if (next != null) Text(
            "Às ${hour(next.startSec)}: ${next.title}",
            Modifier.padding(top = 9.dp),
            color = Color.White.copy(alpha = 0.7f),
            style = Type.small,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------- Avisos ----------

@Composable
private fun ErrorPanel(text: String, controller: PlayerController, onBack: () -> Unit, modifier: Modifier) {
    Column(
        modifier.padding(24.dp).clip(RoundedCornerShape(26.dp)).background(palette.surface.copy(alpha = 0.96f)).padding(28.dp).width(380.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Não deu para tocar", color = palette.text, style = Type.section)
        Text(text, Modifier.padding(top = 8.dp, bottom = 22.dp), color = palette.soft, style = Type.body, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuietButton("Voltar", onClick = onBack)
            PrimaryButton("Tentar de novo", icon = Icons.Refresh) { controller.retry() }
        }
    }
}

@Composable
private fun NextEpisode(seconds: Int, controller: PlayerController, modifier: Modifier) {
    val next = controller.items.getOrNull(controller.index + 1)?.episode ?: return
    Column(modifier.padding(26.dp).clip(RoundedCornerShape(24.dp)).background(palette.surface.copy(alpha = 0.96f)).padding(22.dp).width(320.dp)) {
        Text("Próximo episódio em $seconds", color = palette.soft, style = Type.label)
        Text("${next.number}. ${next.title}", Modifier.padding(top = 4.dp, bottom = 16.dp), color = palette.text, style = Type.section, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Ver agora", icon = Icons.Play) { controller.next() }
            QuietButton("Parar") { controller.cancelCountdown() }
        }
    }
}

// ---------- Painéis laterais ----------

@Composable
private fun SidePanel(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxHeight()
            .width(360.dp)
            .background(Brush.horizontalGradient(0f to palette.background.copy(alpha = 0.88f), 0.25f to palette.background.copy(alpha = 0.97f)))
            .pointerInput(Unit) { detectTapGestures { } }
            .windowInsetsPadding(WindowInsets.displayCutout),
    ) { content() }
}

@Composable
private fun Channels(controller: PlayerController) {
    val list = rememberLazyListState((controller.index - 2).coerceAtLeast(0))
    LazyColumn(state = list, contentPadding = PaddingValues(vertical = 18.dp)) {
        itemsIndexed(controller.items, key = { _, item -> item.key }) { index, item ->
            val active = index == controller.index
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .pressable(depth = 0.97f) { if (!active) controller.open(index) }
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (active) palette.accent.copy(alpha = 0.55f) else Color.Transparent)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChannelLogo(item.title, Modifier.size(width = 76.dp, height = 48.dp))
                Spacer(Modifier.width(12.dp))
                Text(item.title.name, color = palette.text, style = Type.item, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TrackList(controller: PlayerController) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 22.dp)) {
        listOf("Áudio" to controller.audio, "Legendas" to controller.subtitles).forEach { (title, options) ->
            if (options.isNotEmpty()) {
                Text(title, Modifier.padding(top = 6.dp, bottom = 6.dp), color = palette.text, style = Type.section)
                options.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().pressable(depth = 0.98f, onClick = option.apply).padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(option.label, Modifier.weight(1f), color = if (option.selected) palette.accentLight else palette.text, style = Type.item)
                        if (option.selected) Icon(Icons.Check, null, Modifier.size(20.dp), palette.accentLight)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
