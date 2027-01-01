package com.jwflix.mobile.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.Browse
import com.jwflix.mobile.data.Catalog
import com.jwflix.mobile.data.HomeRow
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.LibraryState
import com.jwflix.mobile.data.Load
import com.jwflix.mobile.data.Title
import com.jwflix.mobile.data.valueOrNull
import com.jwflix.mobile.friendlyError
import com.jwflix.mobile.ui.Navigator
import com.jwflix.mobile.ui.components.Artwork
import com.jwflix.mobile.ui.components.ContinueCard
import com.jwflix.mobile.ui.components.Logo
import com.jwflix.mobile.ui.components.Notice
import com.jwflix.mobile.ui.components.PrimaryButton
import com.jwflix.mobile.ui.components.QuietButton
import com.jwflix.mobile.ui.components.RoundButton
import com.jwflix.mobile.ui.components.SectionHeader
import com.jwflix.mobile.ui.components.SkeletonRow
import com.jwflix.mobile.ui.components.TitleRow
import com.jwflix.mobile.ui.components.formatRating
import com.jwflix.mobile.ui.components.posterKey
import com.jwflix.mobile.ui.components.pressable
import com.jwflix.mobile.ui.components.sharedPoster
import com.jwflix.mobile.ui.theme.AmbientGlow
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import com.jwflix.mobile.ui.theme.rememberImageColor
import kotlin.math.absoluteValue
import kotlinx.coroutines.delay

private const val ROW_SIZE = 30

/** Uma fileira pronta para desenhar. */
private class Shelf(val id: String, val name: String, val titles: List<Title>, val kind: Kind, val category: String? = null)

@Composable
fun HomeScreen(session: Session, navigator: Navigator) {
    val live by session.catalog.catalog(Kind.LIVE).collectAsStateWithLifecycle()
    val movies by session.catalog.catalog(Kind.MOVIE).collectAsStateWithLifecycle()
    val series by session.catalog.catalog(Kind.SERIES).collectAsStateWithLifecycle()
    val library by session.library.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()

    val loads = listOf(live, movies, series)
    val day = remember { System.currentTimeMillis() / 86_400_000L }
    val highlights = remember(movies, series) {
        Browse.highlights(movies.valueOrNull?.items.orEmpty(), series.valueOrNull?.items.orEmpty(), day)
    }
    val sorted = remember(live, movies, series) { Shelves(live.valueOrNull, movies.valueOrNull, series.valueOrNull) }
    val failure = loads.filterIsInstance<Load.Failed>().firstOrNull()
    val waiting = loads.any { it is Load.Loading }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 130.dp)) {
            item("hero") {
                when {
                    highlights.isNotEmpty() -> Hero(highlights, library, navigator, session, list)
                    waiting -> HeroSkeleton()
                    else -> Spacer(Modifier.statusBarsPadding().height(72.dp))
                }
            }
            library.rows.filter { it.visible }.forEach { row ->
                if (row.id == HomeRow.CONTINUE) {
                    val entries = library.toContinue.take(20)
                    if (entries.isNotEmpty()) item(row.id) {
                        Column(Modifier.padding(top = 18.dp)) {
                            SectionHeader("Continuar assistindo")
                            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(entries, key = { it.title.key }) { entry ->
                                    ContinueCard(entry, library.progress[entry.progressKey]?.fraction ?: 0f, Modifier.width(226.dp)) {
                                        if (entry.title.kind == Kind.MOVIE) navigator.playMovie(entry.title)
                                        else navigator.open(entry.title, "continue")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val shelf = sorted.build(row, library)
                    if (shelf != null && shelf.titles.isNotEmpty()) item(row.id) {
                        TitleRow(
                            name = shelf.name,
                            items = shelf.titles,
                            origin = row.id.replace(':', '-'),
                            onOpen = { title, origin -> navigator.open(title, origin, shelf.titles) },
                            modifier = Modifier.padding(top = 18.dp),
                            onSeeAll = {
                                when {
                                    row.id == HomeRow.FAVORITES -> navigator.go("library")
                                    shelf.category != null -> navigator.browse(shelf.kind, shelf.category)
                                    else -> navigator.tab(tabOf(shelf.kind))
                                }
                            },
                        )
                    }
                }
            }
            if (waiting) item("espera") {
                Column(Modifier.padding(top = 18.dp)) {
                    SectionHeader("Carregando seu catálogo")
                    SkeletonRow(122.dp, 183.dp)
                }
            }
            if (failure != null) item("erro") {
                Notice(
                    title = if (highlights.isEmpty()) "Não deu para carregar o catálogo" else "Parte do catálogo não carregou",
                    text = friendlyError(failure.error),
                    action = "Tentar de novo",
                    onAction = { session.catalog.refresh() },
                )
            }
            if (!waiting && failure == null && loads.all { it.valueOrNull?.items.isNullOrEmpty() }) item("vazio") {
                Notice("Sua lista está vazia", "O servidor aceitou a conta, mas não mandou nenhum canal, filme ou série.", action = "Atualizar") {
                    session.catalog.refresh(force = true)
                }
            }
            if (!waiting && loads.any { !it.valueOrNull?.items.isNullOrEmpty() }) item("personalizar") {
                Box(Modifier.fillMaxWidth().padding(top = 34.dp), contentAlignment = Alignment.Center) {
                    QuietButton("Escolher as listas desta tela", icon = Icons.Settings) { navigator.go("rows") }
                }
            }
        }
        TopBar(list, navigator)
    }
}

fun tabOf(kind: Kind): String = when (kind) {
    Kind.LIVE -> "live"
    Kind.MOVIE -> "movies"
    Kind.SERIES -> "series"
}

/** Ordena cada lista uma vez por catálogo, e não a cada vez que a home é redesenhada. */
private class Shelves(live: Catalog?, movies: Catalog?, series: Catalog?) {
    private val catalogs = mapOf(Kind.LIVE to live, Kind.MOVIE to movies, Kind.SERIES to series)
    private val newest = HashMap<Kind, List<Title>>()
    private val best = HashMap<Kind, List<Title>>()

    private fun newest(kind: Kind) = newest.getOrPut(kind) {
        catalogs[kind]?.items.orEmpty().sortedByDescending { it.added }.take(ROW_SIZE)
    }

    private fun best(kind: Kind) = best.getOrPut(kind) {
        // Nota 10 costuma ser erro de cadastro; fica de fora para não ocupar o topo inteiro.
        catalogs[kind]?.items.orEmpty().filter { it.rating in 7f..9.7f && it.image != null }
            .sortedWith(compareByDescending<Title> { it.rating }.thenByDescending { it.added }).take(ROW_SIZE)
    }

    fun build(row: HomeRow, library: LibraryState): Shelf? = when (row.id) {
        HomeRow.FAVORITES -> Shelf(row.id, "Minha lista", library.favorites.take(ROW_SIZE), Kind.MOVIE)
        HomeRow.LIVE -> {
            val recent = library.recentChannels.take(12)
            val rest = catalogs[Kind.LIVE]?.items.orEmpty().take(ROW_SIZE)
            Shelf(row.id, "TV ao vivo", (recent + rest).distinctBy { it.key }.take(ROW_SIZE), Kind.LIVE)
        }
        HomeRow.NEW_MOVIES -> Shelf(row.id, "Filmes novos", newest(Kind.MOVIE), Kind.MOVIE)
        HomeRow.NEW_SERIES -> Shelf(row.id, "Séries novas", newest(Kind.SERIES), Kind.SERIES)
        HomeRow.TOP_MOVIES -> Shelf(row.id, "Filmes com nota alta", best(Kind.MOVIE), Kind.MOVIE)
        HomeRow.TOP_SERIES -> Shelf(row.id, "Séries com nota alta", best(Kind.SERIES), Kind.SERIES)
        else -> row.category?.let { (kind, category) ->
            val catalog = catalogs[kind] ?: return@let null
            val name = catalog.categories.firstOrNull { it.id == category }?.name ?: return@let null
            Shelf(row.id, name, catalog.byCategory[category].orEmpty().take(ROW_SIZE), kind, category)
        }
    }
}

// ---------- Destaque ----------

/** Carrossel de capas em profundidade. A capa do meio pinta o fundo do app. */
@Composable
private fun Hero(items: List<Title>, library: LibraryState, navigator: Navigator, session: Session, list: LazyListState) {
    val loops = 400
    val pager = rememberPagerState(initialPage = items.size * loops / 2) { items.size * loops }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    val current = items[pager.currentPage % items.size]
    AmbientGlow(rememberImageColor(current.image))

    LaunchedEffect(pager.settledPage, dragged) {
        if (dragged) return@LaunchedEffect
        delay(7_000)
        // Parado quando a pessoa já rolou para baixo.
        if (list.firstVisibleItemIndex == 0 && pager.currentPage + 1 < pager.pageCount) {
            pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(900, easing = FastOutSlowInEasing))
        }
    }

    Column(
        Modifier
            .statusBarsPadding()
            .padding(top = 74.dp)
            .graphicsLayer {
                // Ao rolar, o destaque recua e some aos poucos.
                if (list.firstVisibleItemIndex == 0) {
                    val gone = (list.firstVisibleItemScrollOffset / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    alpha = 1f - gone * 0.9f
                    scaleX = 1f - gone * 0.12f
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cover = minOf(maxWidth * 0.64f, 290.dp)
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = (maxWidth - cover) / 2),
                pageSpacing = 4.dp,
                beyondViewportPageCount = 1,
            ) { page ->
                val title = items[page % items.size]
                fun distance() = (pager.currentPage - page) + pager.currentPageOffsetFraction
                Box(
                    Modifier
                        .graphicsLayer {
                            val offset = distance().coerceIn(-1.5f, 1.5f)
                            val away = offset.absoluteValue
                            val zoom = lerp(1f, 0.82f, away.coerceAtMost(1f))
                            scaleX = zoom
                            scaleY = zoom
                            rotationY = offset * 24f
                            transformOrigin = TransformOrigin(if (offset > 0) 1f else 0f, 0.5f).takeIf { away > 0.01f } ?: TransformOrigin.Center
                            cameraDistance = 14f * density
                            alpha = lerp(1f, 0.45f, away.coerceAtMost(1f))
                        }
                        .pressable(depth = 0.97f) { navigator.open(title, "hero") }
                        .semantics { contentDescription = title.name }
                        .width(cover)
                        .aspectRatio(2f / 3f)
                        .shadow(28.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        .sharedPoster(if (page == pager.currentPage) posterKey("hero", title) else null)
                        .clip(RoundedCornerShape(26.dp)),
                ) {
                    Artwork(
                        title.image,
                        title.name,
                        Modifier.fillMaxSize().graphicsLayer {
                            // A imagem desliza dentro da moldura, como se estivesse atrás dela.
                            scaleX = 1.06f
                            scaleY = 1.06f
                            translationX = distance().coerceIn(-1f, 1f) * size.width * 0.03f
                        },
                    )
                }
            }
        }
        AnimatedContent(
            targetState = current,
            transitionSpec = {
                (fadeIn(tween(380, 120)) + slideInVertically(tween(420, 90, FastOutSlowInEasing)) { it / 5 }) togetherWith
                    fadeOut(tween(160)) using SizeTransform(clip = false)
            },
            contentKey = { it.key },
            label = "texto do destaque",
        ) { title ->
            Column(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title.name,
                    color = palette.text,
                    style = Type.hero,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(facts(title), color = palette.soft, style = Type.label)
            }
        }
        Row(
            Modifier.padding(top = 20.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrimaryButton(if (current.kind == Kind.MOVIE) "Assistir" else "Ver episódios", icon = Icons.Play) {
                if (current.kind == Kind.MOVIE) navigator.playMovie(current) else navigator.open(current, "hero")
            }
            val saved = library.isFavorite(current)
            RoundButton(
                icon = if (saved) Icons.BookmarkFilled else Icons.Bookmark,
                label = if (saved) "Tirar da minha lista" else "Guardar na minha lista",
                size = 50.dp,
                tint = if (saved) palette.accentLight else palette.text,
            ) { session.library.toggleFavorite(current) }
        }
    }
}

fun facts(title: Title): String = listOfNotNull(
    when (title.kind) {
        Kind.MOVIE -> "Filme"
        Kind.SERIES -> "Série"
        Kind.LIVE -> "Canal"
    },
    title.year,
    title.rating.takeIf { it > 0f }?.let { "Nota ${formatRating(it)}" },
).joinToString("   ")

@Composable
private fun HeroSkeleton() {
    Box(Modifier.statusBarsPadding().padding(top = 74.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
        SkeletonRow(252.dp, 378.dp, contentPadding = 70.dp)
    }
}

@Composable
private fun TopBar(list: LazyListState, navigator: Navigator) {
    val background = palette.background
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val amount = if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / (size.height * 2f)).coerceIn(0f, 1f)
                drawRect(Brush.verticalGradient(listOf(background.copy(alpha = 0.95f * amount), Color.Transparent)))
            }
            .statusBarsPadding()
            .padding(start = 20.dp, end = 14.dp, top = 10.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Logo(Modifier.width(112.dp))
        Spacer(Modifier.weight(1f))
        RoundButton(Icons.Bookmark, "Minha lista", fill = Color.Transparent) { navigator.go("library") }
        RoundButton(Icons.Settings, "Ajustes", fill = Color.Transparent) { navigator.go("settings") }
    }
}
