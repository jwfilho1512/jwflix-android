@file:OptIn(ExperimentalMaterial3Api::class)

package com.jwflix.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.Catalog
import com.jwflix.mobile.data.HomeRow
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.valueOrNull
import com.jwflix.mobile.ui.Navigator
import com.jwflix.mobile.ui.components.Chip
import com.jwflix.mobile.ui.components.QuietButton
import com.jwflix.mobile.ui.components.RoundButton
import com.jwflix.mobile.ui.components.glass
import com.jwflix.mobile.ui.components.pressable
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette

/** Escolha das fileiras da tela inicial: ligar, desligar, mudar a ordem e incluir categorias do servidor. */
@Composable
fun RowsScreen(session: Session, navigator: Navigator) {
    val library by session.library.state.collectAsStateWithLifecycle()
    val live by session.catalog.catalog(Kind.LIVE).collectAsStateWithLifecycle()
    val movies by session.catalog.catalog(Kind.MOVIE).collectAsStateWithLifecycle()
    val series by session.catalog.catalog(Kind.SERIES).collectAsStateWithLifecycle()
    val catalogs = mapOf(Kind.LIVE to live.valueOrNull, Kind.MOVIE to movies.valueOrNull, Kind.SERIES to series.valueOrNull)
    val rows = library.rows
    var adding by remember { mutableStateOf(false) }

    fun move(index: Int, by: Int) {
        val target = index + by
        if (target !in rows.indices) return
        session.library.setRows(rows.toMutableList().apply { add(target, removeAt(index)) })
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Listas do início", navigator::back)
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 60.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(rows, key = { _, row -> row.id }) { index, row ->
                val name = rowName(row, catalogs)
                Row(
                    Modifier.animateItem().fillMaxWidth().glass(18.dp).heightIn(min = 62.dp).padding(start = 18.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        name,
                        Modifier.weight(1f).padding(vertical = 12.dp),
                        color = if (row.visible) palette.text else palette.soft,
                        style = Type.item,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    RoundButton(Icons.Up, "Subir $name", size = 40.dp, tint = if (index > 0) palette.text else palette.line, fill = Color.Transparent) { move(index, -1) }
                    RoundButton(Icons.Down, "Descer $name", size = 40.dp, tint = if (index < rows.lastIndex) palette.text else palette.line, fill = Color.Transparent) { move(index, 1) }
                    Spacer(Modifier.width(6.dp))
                    if (row.category != null) {
                        RoundButton(Icons.Close, "Tirar $name", size = 40.dp, tint = palette.soft, fill = Color.Transparent) {
                            session.library.setRows(rows.filter { it.id != row.id })
                        }
                    } else {
                        Box(
                            Modifier
                                .pressable(role = Role.Switch) {
                                    session.library.setRows(rows.map { if (it.id == row.id) it.copy(visible = !it.visible) else it })
                                }
                                .semantics {
                                    contentDescription = "Mostrar $name"
                                    stateDescription = if (row.visible) "Ligado" else "Desligado"
                                }
                                .padding(vertical = 8.dp),
                        ) { Toggle(row.visible) }
                    }
                }
            }
            item("incluir") {
                QuietButton("Incluir uma categoria", Modifier.fillMaxWidth().padding(top = 12.dp), Icons.Plus) { adding = true }
            }
        }
    }

    if (adding) ModalBottomSheet(onDismissRequest = { adding = false }, containerColor = palette.surface, contentColor = palette.text) {
        var kind by remember { mutableStateOf(Kind.MOVIE) }
        Row(Modifier.padding(start = 20.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Filmes", kind == Kind.MOVIE) { kind = Kind.MOVIE }
            Chip("Séries", kind == Kind.SERIES) { kind = Kind.SERIES }
            Chip("Canais", kind == Kind.LIVE) { kind = Kind.LIVE }
        }
        val catalog = catalogs[kind]
        val options = catalog?.categories.orEmpty().filter { category ->
            !catalog?.byCategory?.get(category.id).isNullOrEmpty() && rows.none { it.id == HomeRow.category(kind, category.id).id }
        }
        LazyColumn(Modifier.heightIn(max = 520.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            if (options.isEmpty()) item("nada") {
                Text("Nenhuma categoria para incluir aqui.", Modifier.padding(24.dp), color = palette.soft, style = Type.body)
            }
            items(options, key = { "${kind.key}:${it.id}" }) { category ->
                Text(
                    category.name,
                    Modifier
                        .fillMaxWidth()
                        .pressable(depth = 0.98f) {
                            session.library.setRows(rows + HomeRow.category(kind, category.id))
                            adding = false
                        }
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    color = palette.text,
                    style = Type.item,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun rowName(row: HomeRow, catalogs: Map<Kind, Catalog?>): String = when (row.id) {
    HomeRow.CONTINUE -> "Continuar assistindo"
    HomeRow.FAVORITES -> "Minha lista"
    HomeRow.LIVE -> "TV ao vivo"
    HomeRow.NEW_MOVIES -> "Filmes que acabaram de chegar"
    HomeRow.NEW_SERIES -> "Séries atualizadas"
    HomeRow.TOP_MOVIES -> "Filmes mais bem avaliados"
    HomeRow.TOP_SERIES -> "Séries mais bem avaliadas"
    else -> row.category?.let { (kind, id) -> catalogs[kind]?.categories?.firstOrNull { it.id == id }?.name } ?: "Categoria indisponível"
}
