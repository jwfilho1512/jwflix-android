package com.jwflix.mobile

import com.jwflix.mobile.data.Browse
import com.jwflix.mobile.data.Catalog
import com.jwflix.mobile.data.Category
import com.jwflix.mobile.data.HomeRow
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.SearchIndex
import com.jwflix.mobile.data.Sort
import com.jwflix.mobile.data.Title
import com.jwflix.mobile.ui.theme.AmbientColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseTest {
    private fun movie(id: Int, name: String, added: Long = id.toLong(), rating: Float = 7f, category: String = "1", image: String? = "http://i/$id") =
        Title(Kind.MOVIE, id, name, image = image, added = added, rating = rating, categoryId = category)

    @Test
    fun buscaSemAcentoEComInicioPrimeiro() {
        val index = SearchIndex(listOf(movie(1, "Uma Ação Qualquer"), movie(2, "Ação Total"), movie(3, "Drama"), movie(4, "Reação")))
        assertEquals(listOf(2, 1, 4), index.search("acao").map { it.id })
        assertEquals(listOf(2), index.search("total açao").map { it.id })
        assertTrue(index.search("  ").isEmpty())
    }

    @Test
    fun escondeCategoriasAdultas() {
        val catalog = Catalog(
            listOf(Category("1", "Filmes | Ação"), Category("2", "XXX | Adultos"), Category("3", "Canais +18")),
            listOf(movie(1, "a"), movie(2, "b", category = "2"), movie(3, "c", category = "3")),
        )
        val clean = Browse.withoutAdult(catalog)
        assertEquals(listOf("1"), clean.categories.map { it.id })
        assertEquals(listOf(1), clean.items.map { it.id })
    }

    @Test
    fun ordena() {
        val items = listOf(movie(1, "Zebra", rating = 5f), movie(2, "Água", rating = 9f), movie(3, "Bola", rating = 7f))
        assertEquals(listOf(3, 2, 1), Browse.sort(items, Sort.RECENT).map { it.id })
        assertEquals(listOf(2, 3, 1), Browse.sort(items, Sort.NAME).map { it.id })
        assertEquals(listOf(2, 3, 1), Browse.sort(items, Sort.RATING).map { it.id })
    }

    @Test
    fun destaquesMisturamEFicamParadosNoDia() {
        val movies = (1..50).map { movie(it, "f$it") } + movie(99, "sem capa", image = null)
        val series = (1..50).map { movie(it, "s$it").copy(kind = Kind.SERIES) }
        val today = Browse.highlights(movies, series, day = 20000)
        assertEquals(7, today.size)
        assertEquals(today, Browse.highlights(movies, series, day = 20000))
        assertTrue(today != Browse.highlights(movies, series, day = 20001))
        assertTrue(today.any { it.kind == Kind.MOVIE } && today.any { it.kind == Kind.SERIES })
        assertEquals(3, Browse.highlights(movies.take(3), emptyList(), 1).size)
        assertTrue(Browse.highlights(emptyList(), emptyList(), 1).isEmpty())
    }

    @Test
    fun fileiraDeCategoria() {
        assertEquals(Kind.SERIES to "12:a", HomeRow.category(Kind.SERIES, "12:a").category)
        assertNull(HomeRow(HomeRow.LIVE).category)
    }

    @Test
    fun corDaCapa() {
        val orange = 0xFFE0661A.toInt()
        val pixels = IntArray(200) { if (it < 60) orange else if (it < 130) 0xFF050505.toInt() else 0xFFF5F5F5.toInt() }
        val picked = AmbientColor.pick(pixels)!!
        assertTrue((picked shr 16 and 0xFF) > (picked shr 8 and 0xFF) && (picked shr 8 and 0xFF) > (picked and 0xFF))
        assertNull(AmbientColor.pick(IntArray(100) { 0xFF808080.toInt() }))
        assertNull(AmbientColor.pick(IntArray(0)))
    }
}
