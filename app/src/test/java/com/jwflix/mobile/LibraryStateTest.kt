package com.jwflix.mobile

import com.jwflix.mobile.data.Episode
import com.jwflix.mobile.data.HomeRow
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.LibraryState
import com.jwflix.mobile.data.Progress
import com.jwflix.mobile.data.Title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryStateTest {
    private val movie = Title(Kind.MOVIE, 1, "Filme \"Um\"", image = "http://i/1", rating = 7.5f, year = "2020", ext = "mkv", added = 10)
    private val series = Title(Kind.SERIES, 1, "Série")
    private val channel = Title(Kind.LIVE, 5, "Canal")
    private val episode = Episode("77", 2, 3, "O Meio", ext = "mp4")

    @Test
    fun salvaELeDeVolta() {
        val state = LibraryState()
            .toggleFavorite(movie)
            .played(series, episode, 100)
            .withProgress(episode.key, Progress(60_000, 600_000))
            .copy(rows = HomeRow.defaults.reversed().map { it.copy(visible = false) } + HomeRow.category(Kind.MOVIE, "9"))
        assertEquals(state, LibraryState.decode(state.encode()))
    }

    @Test
    fun arquivoEstragadoComecaDoZero() {
        assertEquals(LibraryState(), LibraryState.decode("{quebrado"))
        assertEquals(LibraryState(), LibraryState.decode("[]"))
    }

    @Test
    fun favoritoLigaEDesligaSemConfundirTipos() {
        val state = LibraryState().toggleFavorite(movie)
        assertTrue(state.isFavorite(movie))
        assertFalse(state.isFavorite(series))
        assertFalse(state.toggleFavorite(movie).isFavorite(movie))
    }

    @Test
    fun continuarAssistindo() {
        val state = LibraryState()
            .played(movie, null, 1).withProgress(movie.key, Progress(300_000, 6_000_000))
            .played(channel, null, 2)
            .played(series, episode, 3)
        assertEquals(listOf(series.key, movie.key), state.toContinue.map { it.title.key })
        assertEquals(listOf(movie.key), state.withProgress(episode.key, Progress(590_000, 600_000)).toContinue.map { it.title.key })
        assertEquals(listOf(channel), state.recentChannels)
        assertEquals(episode, state.lastEpisode(series))
    }

    @Test
    fun retomada() {
        assertEquals(0L, Progress(5_000, 600_000).resumeAtMs)
        assertEquals(60_000L, Progress(60_000, 600_000).resumeAtMs)
        assertEquals(0L, Progress(595_000, 600_000).resumeAtMs)
        assertEquals(0f, Progress(10, 0).fraction, 0f)
    }
}
