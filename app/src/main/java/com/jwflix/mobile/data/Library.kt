package com.jwflix.mobile.data

import android.util.AtomicFile
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/** Minha lista, histórico, progresso e fileiras da home, salvos em um arquivo por conta. */
@OptIn(FlowPreview::class)
class Library(file: File, scope: CoroutineScope) {
    private val target = AtomicFile(file)
    private val mutable = MutableStateFlow(
        runCatching { LibraryState.decode(String(target.readFully())) }.getOrDefault(LibraryState()),
    )
    val state: StateFlow<LibraryState> = mutable.asStateFlow()

    init {
        val writer = Dispatchers.IO.limitedParallelism(1)
        mutable.drop(1).debounce(400).onEach { write(it) }.launchIn(CoroutineScope(scope.coroutineContext + writer))
    }

    fun toggleFavorite(title: Title) = mutable.update { it.toggleFavorite(title) }
    fun played(title: Title, episode: Episode?) = mutable.update { it.played(title, episode, System.currentTimeMillis()) }
    fun progress(key: String, value: Progress) = mutable.update { it.withProgress(key, value) }
    fun setRows(rows: List<HomeRow>) = mutable.update { it.copy(rows = rows) }
    fun clearHistory() = mutable.update { it.copy(history = emptyList(), progress = emptyMap()) }

    private fun write(state: LibraryState) {
        val stream = runCatching { target.startWrite() }.getOrNull() ?: return
        try {
            stream.write(state.encode().toByteArray())
            target.finishWrite(stream)
        } catch (e: Exception) {
            target.failWrite(stream)
        }
    }
}
