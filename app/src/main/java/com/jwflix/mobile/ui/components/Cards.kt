package com.jwflix.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jwflix.mobile.data.HistoryEntry
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.Title
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import com.jwflix.mobile.ui.theme.rememberImageColor
import java.util.Locale

private val posterShape = RoundedCornerShape(16.dp)

/** Imagem que mostra o nome quando o servidor não manda capa ou quando ela não abre. */
@Composable
fun Artwork(url: String?, name: String, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop) {
    val colors = palette
    var broken by remember(url) { mutableStateOf(url == null) }
    Box(
        modifier.background(Brush.linearGradient(listOf(colors.surfaceHigh, colors.surface))),
        contentAlignment = Alignment.Center,
    ) {
        if (broken) {
            Text(
                name,
                Modifier.padding(10.dp),
                color = colors.soft,
                style = Type.small,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = scale,
                onError = { broken = true },
            )
        }
    }
}

@Composable
fun Poster(title: Title, modifier: Modifier = Modifier, sharedKey: String? = null, showName: Boolean = true, onClick: () -> Unit) {
    Column(modifier.pressable(onClick = onClick).semantics(mergeDescendants = true) { contentDescription = title.name }) {
        Box(Modifier.sharedPoster(sharedKey).fillMaxWidth().aspectRatio(2f / 3f).clip(posterShape)) {
            Artwork(title.image, title.name, Modifier.fillMaxSize())
            if (title.rating > 0f) Rating(title.rating, Modifier.align(Alignment.TopEnd).padding(7.dp))
        }
        if (showName) {
            Text(
                title.name,
                Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
                color = palette.text,
                style = Type.small,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Rating(value: Float, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.62f)).padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Star, null, Modifier.size(10.dp), Color(0xFFFFC94D))
        Spacer(Modifier.width(3.dp))
        Text(formatRating(value), color = Color.White, style = Type.tiny)
    }
}

fun formatRating(value: Float): String = String.format(Locale("pt", "BR"), "%.1f", value)

/** Logo do canal em uma placa. Os logos vêm com fundo transparente e proporções variadas. */
@Composable
fun ChannelTile(title: Title, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.pressable(onClick = onClick).semantics(mergeDescendants = true) { contentDescription = title.name }) {
        ChannelLogo(title, Modifier.fillMaxWidth().aspectRatio(1.6f))
        Text(
            title.name,
            Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
            color = palette.text,
            style = Type.small,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ChannelLogo(title: Title, modifier: Modifier = Modifier) {
    val glow = rememberImageColor(title.image)
    val colors = palette
    Box(
        modifier
            .clip(posterShape)
            .background(colors.surfaceHigh)
            .background(Brush.radialGradient(listOf((glow ?: colors.accent).copy(alpha = 0.38f), Color.Transparent))),
        contentAlignment = Alignment.Center,
    ) {
        var broken by remember(title.image) { mutableStateOf(title.image == null) }
        if (broken) {
            Icon(Icons.Tv, null, Modifier.size(26.dp), colors.soft)
        } else {
            AsyncImage(
                model = title.image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 11.dp),
                contentScale = ContentScale.Fit,
                onError = { broken = true },
            )
        }
    }
}

/** Cartão largo de "continuar assistindo", com a barra de onde parou. */
@Composable
fun ContinueCard(entry: HistoryEntry, fraction: Float, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val image = entry.episode?.image ?: entry.title.backdrop ?: entry.title.image
    Column(modifier.pressable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(posterShape)) {
            Artwork(image, entry.title.name, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
            Box(
                Modifier.align(Alignment.Center).size(44.dp).clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Play, null, Modifier.size(20.dp), Color.White) }
            ProgressLine(fraction, Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
        Text(
            entry.title.name,
            Modifier.padding(top = 8.dp, start = 2.dp),
            color = palette.text,
            style = Type.item,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        entry.episode?.let {
            Text(
                "T${it.season} E${it.number}  ${it.title}",
                Modifier.padding(start = 2.dp, top = 1.dp),
                color = palette.soft,
                style = Type.small,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, onSeeAll: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp).height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = palette.text, style = Type.section, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onSeeAll != null) {
            Row(
                Modifier.pressable(onClick = onSeeAll).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Ver tudo", color = palette.accentLight, style = Type.label)
                Icon(Icons.Forward, null, Modifier.size(16.dp), palette.accentLight)
            }
        }
    }
}

/** Fileira horizontal: capas para filmes e séries, placas para canais. [origin] separa as chaves de transição. */
@Composable
fun TitleRow(
    name: String,
    items: List<Title>,
    origin: String,
    onOpen: (Title, String) -> Unit,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
) {
    Column(modifier) {
        SectionHeader(name, onSeeAll = onSeeAll)
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.key }) { title ->
                if (title.kind == Kind.LIVE) {
                    ChannelTile(title, Modifier.width(144.dp)) { onOpen(title, origin) }
                } else {
                    Poster(title, Modifier.width(122.dp), sharedKey = posterKey(origin, title)) { onOpen(title, origin) }
                }
            }
        }
    }
}

fun posterKey(origin: String, title: Title): String = "$origin/${title.key}"
