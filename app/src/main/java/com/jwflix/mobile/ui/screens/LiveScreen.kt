package com.jwflix.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.EpgEntry
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.Load
import com.jwflix.mobile.data.Title
import com.jwflix.mobile.friendlyError
import com.jwflix.mobile.ui.Navigator
import com.jwflix.mobile.ui.components.ChannelLogo
import com.jwflix.mobile.ui.components.ChannelTile
import com.jwflix.mobile.ui.components.Notice
import com.jwflix.mobile.ui.components.ProgressLine
import com.jwflix.mobile.ui.components.RoundButton
import com.jwflix.mobile.ui.components.SectionHeader
import com.jwflix.mobile.ui.components.SkeletonRow
import com.jwflix.mobile.ui.components.pressable
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import kotlinx.coroutines.delay

@Composable
fun LiveScreen(session: Session, navigator: Navigator, initialCategory: String? = null, isTab: Boolean = true) {
    val load by session.catalog.catalog(Kind.LIVE).collectAsStateWithLifecycle()
    val library by session.library.state.collectAsStateWithLifecycle()
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    val grid = rememberLazyGridState()

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("TV ao vivo", if (isTab) null else navigator::back)
        when (val state = load) {
            is Load.Loading -> GridSkeleton(wide = true)
            is Load.Failed -> Notice("Os canais não carregaram", friendlyError(state.error), action = "Tentar de novo") {
                session.catalog.refresh(Kind.LIVE, force = false)
            }
            is Load.Ready -> {
                val catalog = state.value
                val channels = remember(catalog, category) {
                    category?.let { catalog.byCategory[it].orEmpty() } ?: catalog.items
                }
                CategoryBar(catalog, category) { category = it }
                LaunchedEffect(category) { grid.scrollToItem(0) }
                if (channels.isEmpty()) {
                    Notice("Nenhum canal aqui", "Essa categoria está vazia no seu servidor.")
                    return@Column
                }
                val recent = if (category == null) library.recentChannels.take(12) else emptyList()
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(310.dp),
                    state = grid,
                    contentPadding = PaddingValues(start = 20.dp, end = 12.dp, bottom = 130.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (recent.isNotEmpty()) item(key = "recentes", span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(bottom = 10.dp)) {
                            SectionHeader("Últimos que você viu", Modifier.padding(start = 0.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(recent, key = { it.key }) { title ->
                                    ChannelTile(title, Modifier.width(132.dp)) { navigator.playChannel(title, recent) }
                                }
                            }
                        }
                    }
                    items(channels, key = { it.id }, contentType = { "canal" }) { title ->
                        ChannelRow(
                            title = title,
                            session = session,
                            saved = library.isFavorite(title),
                            onSave = { session.library.toggleFavorite(title) },
                            onPlay = { navigator.playChannel(title, channels) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelRow(title: Title, session: Session, saved: Boolean, onSave: () -> Unit, onPlay: () -> Unit) {
    val now by rememberNowPlaying(session, title)
    Row(
        Modifier.fillMaxWidth().height(82.dp).pressable(depth = 0.97f, onClick = onPlay),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(title, Modifier.size(width = 96.dp, height = 62.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title.name, color = palette.text, style = Type.item, maxLines = 1, overflow = TextOverflow.Ellipsis)
            now?.let { entry ->
                Text(
                    entry.title,
                    Modifier.padding(top = 2.dp, bottom = 6.dp),
                    color = palette.soft,
                    style = Type.small,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ProgressLine(entry.progress(System.currentTimeMillis() / 1000), Modifier.padding(end = 10.dp))
            }
        }
        RoundButton(
            icon = if (saved) Icons.BookmarkFilled else Icons.Bookmark,
            label = if (saved) "Tirar da minha lista" else "Guardar na minha lista",
            tint = if (saved) palette.accentLight else palette.soft,
            fill = Color.Transparent,
            onClick = onSave,
        )
    }
}

/** O programa no ar. Espera a rolagem parar, para não disparar um pedido por canal que passa. */
@Composable
private fun rememberNowPlaying(session: Session, title: Title) = produceState<EpgEntry?>(session.catalog.knownNow(title.id), title.id) {
    if (value != null) return@produceState
    delay(600)
    value = session.catalog.now(title.id)
}

/** Espaço reservado enquanto a lista não chega. */
@Composable
fun GridSkeleton(wide: Boolean) {
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        repeat(if (wide) 7 else 4) {
            Box {
                if (wide) SkeletonRow(400.dp, 64.dp)
                else SkeletonRow(108.dp, 162.dp)
            }
        }
    }
}
