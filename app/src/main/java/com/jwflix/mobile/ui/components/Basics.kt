@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.jwflix.mobile.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette

// ---------- Transição da capa entre telas ----------

val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Faz a capa com a mesma [key] voar de uma tela para a outra. Fora de uma navegação, não faz nada. */
@Composable
fun Modifier.sharedPoster(key: String?): Modifier {
    val shared = LocalSharedScope.current
    val screen = LocalNavScope.current
    if (key == null || shared == null || screen == null) return this
    val base = this
    return with(shared) {
        base.sharedElement(
            rememberSharedContentState(key),
            screen,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 380f) },
        )
    }
}

// ---------- Toque ----------

/** Clique com resposta física: o elemento afunda um pouco enquanto o dedo está nele. */
fun Modifier.pressable(enabled: Boolean = true, role: Role? = Role.Button, depth: Float = 0.95f, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) depth else 1f, spring(dampingRatio = 0.55f, stiffness = 700f), label = "toque")
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = onClick)
}

// ---------- Botões ----------

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = palette
    ButtonShell(text, icon, colors.onAccent, modifier.graphicsLayer { alpha = if (enabled) 1f else 0.5f }, enabled, onClick) {
        background(colors.accent)
    }
}

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color = palette.text, onClick: () -> Unit) {
    ButtonShell(text, icon, tint, modifier, true, onClick) { background(Color.White.copy(alpha = 0.12f)) }
}

@Composable
private fun ButtonShell(
    text: String,
    icon: ImageVector?,
    tint: Color,
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    fill: Modifier.() -> Modifier,
) {
    Row(
        modifier
            .pressable(enabled = enabled, onClick = onClick)
            .clip(CircleShape)
            .fill()
            .heightIn(min = 50.dp)
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint)
        Text(text, color = tint, style = Type.label.copy(fontSize = Type.body.fontSize), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun RoundButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    tint: Color = palette.text,
    fill: Color = Color.White.copy(alpha = 0.10f),
    onClick: () -> Unit,
) {
    Box(
        modifier
            .pressable(depth = 0.88f, onClick = onClick)
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.48f), tint)
    }
}

@Composable
fun Chip(text: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = palette
    val fill by animateColorAsState(if (active) colors.text else Color.White.copy(alpha = 0.08f), tween(220), label = "fundo")
    val ink by animateColorAsState(if (active) colors.background else colors.text, tween(220), label = "texto")
    Box(
        modifier
            .pressable(role = Role.Tab, onClick = onClick)
            .semantics { selected = active }
            .clip(CircleShape)
            .background(fill)
            .heightIn(min = 40.dp)
            .padding(horizontal = 17.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink, style = Type.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------- Estados ----------

/** Brilho que passa por cima de um bloco enquanto o conteúdo não chega. */
fun Modifier.shimmer(): Modifier = composed {
    val move by rememberInfiniteTransition(label = "espera").animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "brilho",
    )
    drawWithContent {
        drawContent()
        val x = size.width * move
        drawRect(
            Brush.linearGradient(
                0f to Color.Transparent,
                0.5f to Color.White.copy(alpha = 0.09f),
                1f to Color.Transparent,
                start = Offset(x - size.width * 0.35f, 0f),
                end = Offset(x + size.width * 0.35f, size.height),
            ),
        )
    }
}

@Composable
fun SkeletonRow(itemWidth: Dp, itemHeight: Dp, contentPadding: Dp = 20.dp) {
    Row(Modifier.padding(start = contentPadding), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(6) {
            Box(
                Modifier
                    .size(itemWidth, itemHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceHigh.copy(alpha = 0.6f))
                    .shimmer(),
            )
        }
    }
}

@Composable
fun Notice(title: String, text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = palette.text, style = Type.section, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text, color = palette.soft, style = Type.body, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(22.dp))
            QuietButton(action, icon = Icons.Refresh, onClick = onAction)
        }
    }
}

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    val colors = palette
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(500), label = "progresso")
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f)),
    ) {
        Box(Modifier.fillMaxWidth(shown).height(4.dp).clip(CircleShape).background(colors.accentLight))
    }
}

/** Selo "ao vivo" com o ponto pulsando. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "ao vivo").animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "ponto",
    )
    Row(
        modifier
            .clip(CircleShape)
            .background(Color(0xFFE5383B))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).graphicsLayer { alpha = pulse }.background(Color.White, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text("Ao vivo", color = Color.White, style = Type.tiny)
    }
}

/** Superfície translúcida usada em painéis e cartões. */
@Composable
fun Modifier.glass(radius: Dp = 20.dp): Modifier = this
    .clip(RoundedCornerShape(radius))
    .background(palette.surface.copy(alpha = 0.72f))
    .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(radius))

