@file:OptIn(ExperimentalMaterial3Api::class)

package com.jwflix.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jwflix.mobile.data.Catalog
import com.jwflix.mobile.ui.components.Chip
import com.jwflix.mobile.ui.components.RoundButton
import com.jwflix.mobile.ui.components.pressable
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import kotlinx.coroutines.launch

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (onBack == null) 20.dp else 10.dp, end = 14.dp, top = 12.dp, bottom = 8.dp).height(50.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            RoundButton(Icons.Back, "Voltar", fill = Color.Transparent, onClick = onBack)
            Spacer(Modifier.width(4.dp))
        }
        Text(title, Modifier.weight(1f), color = palette.text, style = Type.screen, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

/** Categorias em fichas roláveis, com um botão que abre a lista completa: há servidores com mais de cem. */
@Composable
fun CategoryBar(catalog: Catalog, selected: String?, onSelect: (String?) -> Unit) {
    val categories = remember(catalog) { catalog.categories.filter { !catalog.byCategory[it.id].isNullOrEmpty() } }
    if (categories.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(selected, categories) {
        val index = categories.indexOfFirst { it.id == selected }
        list.animateScrollToItem((index + 1).coerceAtLeast(0))
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            Modifier.weight(1f),
            state = list,
            contentPadding = PaddingValues(start = 20.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item("todas") { Chip("Todas", selected == null) { onSelect(null) } }
            items(categories, key = { it.id }) { category ->
                Chip(category.name, selected == category.id) { onSelect(category.id) }
            }
        }
        RoundButton(Icons.List, "Ver todas as categorias", Modifier.padding(end = 14.dp), size = 42.dp) { open = true }
    }
    if (open) {
        val sheet = rememberModalBottomSheetState()
        val scope = rememberCoroutineScope()
        fun choose(id: String?) {
            onSelect(id)
            scope.launch { sheet.hide() }.invokeOnCompletion { open = false }
        }
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = sheet, containerColor = palette.surface, contentColor = palette.text) {
            Text("Categorias", Modifier.padding(start = 24.dp, bottom = 8.dp), color = palette.text, style = Type.section)
            LazyColumn(Modifier.heightIn(max = 560.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
                item("todas") { CategoryLine("Todas", catalog.items.size, selected == null) { choose(null) } }
                items(categories, key = { it.id }) { category ->
                    CategoryLine(category.name, catalog.byCategory[category.id].orEmpty().size, selected == category.id) { choose(category.id) }
                }
            }
        }
    }
}

@Composable
private fun CategoryLine(name: String, count: Int, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(depth = 0.98f, onClick = onClick).padding(horizontal = 24.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name,
            Modifier.weight(1f).padding(end = 12.dp),
            color = if (active) palette.accentLight else palette.text,
            style = Type.item,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (active) Icon(Icons.Check, null, Modifier.padding(end = 10.dp).size(18.dp), palette.accentLight)
        Text("$count", color = palette.soft, style = Type.small)
    }
}
