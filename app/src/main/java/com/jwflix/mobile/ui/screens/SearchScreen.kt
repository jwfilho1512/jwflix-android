package com.jwflix.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.Catalog
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.Load
import com.jwflix.mobile.data.SearchIndex
import com.jwflix.mobile.data.Title
import com.jwflix.mobile.data.valueOrNull
import com.jwflix.mobile.ui.Navigator
import com.jwflix.mobile.ui.components.ChannelTile
import com.jwflix.mobile.ui.components.Notice
import com.jwflix.mobile.ui.components.Poster
import com.jwflix.mobile.ui.components.RoundButton
import com.jwflix.mobile.ui.components.posterKey
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private class Results(val channels: List<Title>, val movies: List<Title>, val series: List<Title>) {
    val isEmpty get() = channels.isEmpty() && movies.isEmpty() && series.isEmpty()
}

@Composable
fun SearchScreen(session: Session, navigator: Navigator) {
    val live by session.catalog.catalog(Kind.LIVE).collectAsStateWithLifecycle()
    val movies by session.catalog.catalog(Kind.MOVIE).collectAsStateWithLifecycle()
    val series by session.catalog.catalog(Kind.SERIES).collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    val liveIndex by rememberIndex(live)
    val movieIndex by rememberIndex(movies)
    val seriesIndex by rememberIndex(series)
    val results by produceState<Results?>(null, query, liveIndex, movieIndex, seriesIndex) {
        if (query.isBlank()) {
            value = null
            return@produceState
        }
        delay(120)
        value = withContext(Dispatchers.Default) {
            Results(
                liveIndex?.search(query, 30).orEmpty(),
                movieIndex?.search(query, 90).orEmpty(),
                seriesIndex?.search(query, 60).orEmpty(),
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Busca", null)
        SearchField(query) { query = it }
        val found = results
        val total = listOf(live, movies, series).sumOf { it.valueOrNull?.items?.size ?: 0 }
        when {
            query.isBlank() -> Notice(
                "O que você quer ver?",
                if (total > 0) "Procure entre ${"%,d".format(total).replace(',', '.')} canais, filmes e séries da sua lista." else "Seu catálogo ainda está carregando.",
            )
            found == null -> Unit
            found.isEmpty -> Notice("Não achei \"${query.trim()}\"", "Tente só uma parte do nome ou o título original.")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(106.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 130.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (found.channels.isNotEmpty()) item(key = "canais", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        ResultLabel("Canais")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(found.channels, key = { it.key }) { title ->
                                ChannelTile(title, Modifier.width(136.dp)) { navigator.playChannel(title, found.channels) }
                            }
                        }
                    }
                }
                listOf("Filmes" to found.movies, "Séries" to found.series).forEach { (label, list) ->
                    if (list.isNotEmpty()) {
                        item(key = label, span = { GridItemSpan(maxLineSpan) }) { ResultLabel(label) }
                        items(list, key = { it.key }) { title ->
                            Poster(title, sharedKey = posterKey("busca", title)) { navigator.open(title, "busca") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberIndex(load: Load<Catalog>) = produceState<SearchIndex?>(null, load) {
    val catalog = load.valueOrNull ?: return@produceState
    value = withContext(Dispatchers.Default) { SearchIndex(catalog.items) }
}

@Composable
private fun ResultLabel(text: String) {
    Text(text, Modifier.padding(top = 4.dp, bottom = 8.dp), color = palette.text, style = Type.section)
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Row(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            .fillMaxWidth()
            .clip(CircleShape)
            .background(palette.surface.copy(alpha = 0.8f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
            .heightIn(min = 56.dp)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Search, null, Modifier.size(20.dp), palette.soft)
        BasicTextField(
            value = query,
            onValueChange = onChange,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 16.dp).semantics { contentDescription = "Buscar" },
            textStyle = Type.body.copy(color = palette.text),
            singleLine = true,
            cursorBrush = SolidColor(palette.accentLight),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) Text("Canal, filme ou série", color = palette.soft, style = Type.body)
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) RoundButton(Icons.Close, "Limpar busca", size = 44.dp, tint = palette.soft, fill = Color.Transparent) { onChange("") }
    }
}
