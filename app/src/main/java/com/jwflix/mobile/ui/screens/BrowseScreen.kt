package com.jwflix.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.Browse
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.Load
import com.jwflix.mobile.data.Sort
import com.jwflix.mobile.data.Title
import com.jwflix.mobile.friendlyError
import com.jwflix.mobile.ui.Navigator
import com.jwflix.mobile.ui.components.Notice
import com.jwflix.mobile.ui.components.Poster
import com.jwflix.mobile.ui.components.QuietButton
import com.jwflix.mobile.ui.components.posterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Filmes ou séries em grade, por categoria. */
@Composable
fun BrowseScreen(session: Session, navigator: Navigator, kind: Kind, initialCategory: String?, isTab: Boolean) {
    val load by session.catalog.catalog(kind).collectAsStateWithLifecycle()
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var sort by rememberSaveable { mutableStateOf(Sort.RECENT) }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val origin = if (isTab) "grade" else "lista"
    fun toTop() {
        scope.launch { grid.scrollToItem(0) }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(if (kind == Kind.MOVIE) "Filmes" else "Séries", if (isTab) null else navigator::back) {
            if (load is Load.Ready) {
                QuietButton(sort.label) {
                    sort = Sort.entries[(sort.ordinal + 1) % Sort.entries.size]
                    toTop()
                }
            }
        }
        when (val state = load) {
            is Load.Loading -> GridSkeleton(wide = false)
            is Load.Failed -> Notice("A lista não carregou", friendlyError(state.error), action = "Tentar de novo") {
                session.catalog.refresh(kind, force = false)
            }
            is Load.Ready -> {
                val catalog = state.value
                CategoryBar(catalog, category) {
                    category = it
                    toTop()
                }
                // Ordenar dezenas de milhares de títulos leva tempo demais para a thread da tela.
                val titles by produceState<List<Title>?>(null, catalog, category, sort) {
                    value = withContext(Dispatchers.Default) {
                        Browse.sort(category?.let { catalog.byCategory[it].orEmpty() } ?: catalog.items, sort)
                    }
                }
                val shown = titles
                when {
                    shown == null -> GridSkeleton(wide = false)
                    shown.isEmpty() -> Notice("Nada por aqui", "Essa categoria está vazia no seu servidor.")
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(106.dp),
                        state = grid,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 130.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(shown, key = { it.id }, contentType = { "capa" }) { title ->
                            Poster(title, sharedKey = posterKey(origin, title)) { navigator.open(title, origin) }
                        }
                    }
                }
            }
        }
    }
}
