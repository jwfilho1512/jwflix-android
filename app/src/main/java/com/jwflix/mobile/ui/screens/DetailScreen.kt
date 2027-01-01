package com.jwflix.mobile.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.Episode
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.LibraryState
import com.jwflix.mobile.data.Load
import com.jwflix.mobile.data.MovieDetail
import com.jwflix.mobile.data.SeriesDetail
import com.jwflix.mobile.data.Title
import com.jwflix.mobile.data.valueOrNull
import com.jwflix.mobile.friendlyError
import com.jwflix.mobile.ui.Navigator
import com.jwflix.mobile.ui.components.Artwork
import com.jwflix.mobile.ui.components.Chip
import com.jwflix.mobile.ui.components.Notice
import com.jwflix.mobile.ui.components.PrimaryButton
import com.jwflix.mobile.ui.components.ProgressLine
import com.jwflix.mobile.ui.components.RoundButton
import com.jwflix.mobile.ui.components.formatRating
import com.jwflix.mobile.ui.components.posterKey
import com.jwflix.mobile.ui.components.pressable
import com.jwflix.mobile.ui.components.sharedPoster
import com.jwflix.mobile.ui.components.shimmer
import com.jwflix.mobile.ui.theme.AmbientGlow
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import com.jwflix.mobile.ui.theme.rememberImageColor
import kotlinx.coroutines.CancellationException

/** O que filme e série têm em comum na página. */
private class Sheet(
    val plot: String?,
    val backdrop: String?,
    val cast: String?,
    val director: String?,
    val genre: String?,
    val year: String?,
    val rating: Float,
    val durationSec: Long,
)

private fun MovieDetail.sheet() = Sheet(plot, backdrop, cast, director, genre, year, rating, durationSec)
private fun SeriesDetail.sheet() = Sheet(plot, backdrop, cast, null, genre, year, rating, 0)

@Composable
fun DetailScreen(session: Session, navigator: Navigator, kind: Kind, id: Int, origin: String) {
    // Depois de o sistema fechar o app, o catálogo ainda está carregando quando esta tela volta.
    val catalog by session.catalog.catalog(kind).collectAsStateWithLifecycle()
    val library by session.library.state.collectAsStateWithLifecycle()
    val title = remember(catalog, id) {
        session.catalog.find(kind, id)
            ?: library.favorites.firstOrNull { it.kind == kind && it.id == id }
            ?: library.history.firstOrNull { it.title.kind == kind && it.title.id == id }?.title
    }
    if (title == null) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("", navigator::back)
            if (catalog !is Load.Loading) Notice("Não achei esse título", "Ele pode ter saído do seu servidor.")
        }
        return
    }

    var movie by remember { mutableStateOf<Load<MovieDetail>>(Load.Loading) }
    var series by remember { mutableStateOf<Load<SeriesDetail>>(Load.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(id, attempt) {
        try {
            if (kind == Kind.MOVIE) movie = Load.Ready(session.catalog.movie(id)) else series = Load.Ready(session.catalog.series(id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (kind == Kind.MOVIE) movie = Load.Failed(e) else series = Load.Failed(e)
        }
    }
    val sheet = movie.valueOrNull?.sheet() ?: series.valueOrNull?.sheet()
    val episodes = series.valueOrNull?.episodes.orEmpty()
    val seasons = series.valueOrNull?.seasons.orEmpty()
    val last = library.lastEpisode(title)
    var season by rememberSaveable(id) { mutableIntStateOf(-1) }
    val openSeason = season.takeIf { it in seasons } ?: last?.season?.takeIf { it in seasons } ?: seasons.firstOrNull() ?: 1
    val next = remember(episodes, library) { nextEpisode(episodes, library, last) }

    AmbientGlow(rememberImageColor(title.image))
    val list = rememberLazyListState()
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(650, 120, FastOutSlowInEasing)) }
    val rise = Modifier.graphicsLayer {
        alpha = enter.value
        translationY = (1f - enter.value) * 48f
    }

    Box(Modifier.fillMaxSize()) {
        Backdrop(sheet?.backdrop ?: title.backdrop ?: title.image, title.name) { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 40.dp)) {
            item("topo") {
                Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 150.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Box(
                            Modifier
                                .width(132.dp)
                                .aspectRatio(2f / 3f)
                                .shadow(24.dp, RoundedCornerShape(18.dp))
                                .sharedPoster(posterKey(origin, title))
                                .clip(RoundedCornerShape(18.dp)),
                        ) { Artwork(title.image, title.name, Modifier.fillMaxSize()) }
                        Spacer(Modifier.width(18.dp))
                        Column(rise.weight(1f)) {
                            Text(title.name, color = palette.text, style = Type.screen, maxLines = 5, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(10.dp))
                            Text(summary(title, sheet, seasons.size), color = palette.soft, style = Type.label)
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(rise, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (kind == Kind.MOVIE) {
                            val resume = library.progress[title.key]?.resumeAtMs ?: 0
                            PrimaryButton(
                                if (resume > 0) "Continuar de ${clock(resume / 1000)}" else "Assistir",
                                Modifier.weight(1f),
                                Icons.Play,
                            ) { navigator.playMovie(title.copy(ext = movie.valueOrNull?.ext ?: title.ext)) }
                        } else {
                            PrimaryButton(
                                next?.let { "Assistir T${it.season} E${it.number}" } ?: "Assistir",
                                Modifier.weight(1f),
                                Icons.Play,
                                enabled = next != null,
                            ) { next?.let { navigator.playEpisode(title, episodes, it) } }
                        }
                        val saved = library.isFavorite(title)
                        RoundButton(
                            icon = if (saved) Icons.BookmarkFilled else Icons.Bookmark,
                            label = if (saved) "Tirar da minha lista" else "Guardar na minha lista",
                            size = 50.dp,
                            tint = if (saved) palette.accentLight else palette.text,
                        ) { session.library.toggleFavorite(title) }
                    }
                    if (kind == Kind.MOVIE) library.progress[title.key]?.takeIf { it.resumeAtMs > 0 }?.let {
                        ProgressLine(it.fraction, Modifier.padding(top = 16.dp))
                    }
                }
            }
            item("sobre") {
                Column(rise.padding(start = 20.dp, end = 20.dp, top = 22.dp).widthIn(max = 680.dp)) {
                    val failed = (if (kind == Kind.MOVIE) movie else series) as? Load.Failed
                    when {
                        sheet != null -> About(sheet)
                        failed != null && kind == Kind.MOVIE ->
                            Text("A descrição não carregou, mas dá para assistir.", color = palette.soft, style = Type.body)
                        failed == null -> repeat(3) {
                            Box(
                                Modifier
                                    .padding(bottom = 10.dp)
                                    .fillMaxWidth(if (it == 2) 0.6f else 1f)
                                    .height(14.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceHigh)
                                    .shimmer(),
                            )
                        }
                    }
                }
            }
            if (kind == Kind.SERIES) {
                (series as? Load.Failed)?.let { failed ->
                    item("erro") {
                        Notice("Os episódios não carregaram", friendlyError(failed.error), action = "Tentar de novo") {
                            series = Load.Loading
                            attempt++
                        }
                    }
                }
                if (series is Load.Ready && episodes.isEmpty()) item("vazio") {
                    Notice("Sem episódios", "O servidor ainda não colocou episódios nesta série.")
                }
                if (seasons.size > 1) item("temporadas") {
                    LazyRow(
                        Modifier.padding(top = 24.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(seasons) { number -> Chip(if (number == 0) "Especiais" else "Temporada $number", number == openSeason) { season = number } }
                    }
                }
                items(episodes.filter { it.season == openSeason }, key = { it.id }) { episode ->
                    EpisodeRow(episode, library, title, episode.id == next?.id) { navigator.playEpisode(title, episodes, episode) }
                }
            }
            item("fim") { Spacer(Modifier.navigationBarsPadding()) }
        }
        RoundButton(
            Icons.Back,
            "Voltar",
            Modifier.statusBarsPadding().padding(start = 14.dp, top = 12.dp),
            fill = Color.Black.copy(alpha = 0.38f),
            onClick = navigator::back,
        )
    }
}

/** De onde seguir: o episódio pela metade, ou o seguinte ao último terminado, ou o primeiro. */
private fun nextEpisode(episodes: List<Episode>, library: LibraryState, last: Episode?): Episode? {
    if (episodes.isEmpty()) return null
    val index = episodes.indexOfFirst { it.id == last?.id }
    if (index < 0) return episodes.firstOrNull { it.season > 0 } ?: episodes.first()
    val finished = library.progress[episodes[index].key]?.finished == true
    return if (finished) episodes.getOrNull(index + 1) ?: episodes[index] else episodes[index]
}

private fun summary(title: Title, sheet: Sheet?, seasons: Int): String {
    val rating = sheet?.rating?.takeIf { it > 0f } ?: title.rating
    return listOfNotNull(
        sheet?.year ?: title.year,
        sheet?.durationSec?.takeIf { it > 0 }?.let(::duration),
        seasons.takeIf { it > 0 }?.let { if (it == 1) "1 temporada" else "$it temporadas" },
        rating.takeIf { it > 0f }?.let { "Nota ${formatRating(it)}" },
    ).joinToString("   ")
}

fun duration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    return when {
        hours == 0L -> "$minutes min"
        minutes == 0L -> "$hours h"
        else -> "$hours h $minutes min"
    }
}

fun clock(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** Imagem de fundo que se dissolve no ambiente, recua e cresce de leve conforme a página rola. */
@Composable
private fun Backdrop(url: String?, name: String, scroll: () -> Pair<Int, Int>) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(400.dp)
            .graphicsLayer {
                val (index, offset) = scroll()
                val moved = if (index > 0) size.height else offset.toFloat()
                translationY = -moved * 0.45f
                alpha = (1f - moved / (size.height * 0.9f)).coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.75f), 0.45f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        if (url != null) Artwork(url, name, Modifier.fillMaxSize(), ContentScale.Crop)
    }
}

@Composable
private fun About(sheet: Sheet) {
    var open by rememberSaveable { mutableStateOf(false) }
    val plot = sheet.plot
    if (plot != null) {
        Text(
            plot,
            Modifier.animateContentSize(tween(260)).pressable(depth = 0.99f) { open = !open },
            color = palette.text.copy(alpha = 0.9f),
            style = Type.body,
            maxLines = if (open) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
    listOf("Gênero" to sheet.genre, "Elenco" to sheet.cast, "Direção" to sheet.director).forEach { (label, value) ->
        if (value != null) Row(Modifier.padding(top = 12.dp)) {
            Text(label, Modifier.width(74.dp), color = palette.soft, style = Type.label)
            Text(value, color = palette.text, style = Type.small, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EpisodeRow(episode: Episode, library: LibraryState, series: Title, isNext: Boolean, onPlay: () -> Unit) {
    val progress = library.progress[episode.key]
    Row(
        Modifier.fillMaxWidth().pressable(depth = 0.98f, onClick = onPlay).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(138.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp))) {
            Artwork(episode.image ?: series.backdrop ?: series.image, "${episode.number}", Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (progress?.finished == true) 0.55f else 0.18f)))
            Icon(
                if (progress?.finished == true) Icons.Check else Icons.Play,
                null,
                Modifier.align(Alignment.Center).size(24.dp),
                Color.White,
            )
            if (progress != null && !progress.finished && progress.positionMs > 0) {
                ProgressLine(progress.fraction, Modifier.align(Alignment.BottomCenter).padding(8.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${episode.number}. ${episode.title}",
                color = if (isNext) palette.accentLight else palette.text,
                style = Type.item,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (episode.durationSec > 0) Text(duration(episode.durationSec), Modifier.padding(top = 3.dp), color = palette.soft, style = Type.small)
            episode.plot?.let {
                Text(it, Modifier.padding(top = 3.dp), color = palette.soft, style = Type.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
