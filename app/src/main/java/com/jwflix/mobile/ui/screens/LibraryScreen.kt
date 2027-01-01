package com.jwflix.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.ui.Navigator
import com.jwflix.mobile.ui.components.ChannelTile
import com.jwflix.mobile.ui.components.Chip
import com.jwflix.mobile.ui.components.Notice
import com.jwflix.mobile.ui.components.Poster
import com.jwflix.mobile.ui.components.posterKey

@Composable
fun LibraryScreen(session: Session, navigator: Navigator) {
    val library by session.library.state.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<Kind?>(null) }
    val channels = library.favorites.filter { it.kind == Kind.LIVE }
    // Canais têm placa larga e filmes têm capa alta; juntos na mesma grade, as linhas ficam desalinhadas.
    val shown = when (filter) {
        null -> library.favorites.filter { it.kind != Kind.LIVE } + channels
        else -> library.favorites.filter { it.kind == filter }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Minha lista", navigator::back)
        if (library.favorites.isEmpty()) {
            Notice("Sua lista está vazia", "Toque no marcador de um filme, série ou canal para guardar aqui.")
            return@Column
        }
        Row(Modifier.padding(start = 20.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Tudo", filter == null) { filter = null }
            Chip("Filmes", filter == Kind.MOVIE) { filter = Kind.MOVIE }
            Chip("Séries", filter == Kind.SERIES) { filter = Kind.SERIES }
            Chip("Canais", filter == Kind.LIVE) { filter = Kind.LIVE }
        }
        if (shown.isEmpty()) {
            Notice("Nada guardado aqui ainda", "Os outros itens da sua lista continuam em Tudo.")
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(106.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 60.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(shown, key = { it.key }) { title ->
                if (title.kind == Kind.LIVE) ChannelTile(title) { navigator.playChannel(title, channels) }
                else Poster(title, sharedKey = posterKey("minha", title)) { navigator.open(title, "minha") }
            }
        }
    }
}
