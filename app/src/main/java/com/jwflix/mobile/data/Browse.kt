package com.jwflix.mobile.data

import java.text.Normalizer
import kotlin.random.Random

enum class Sort(val label: String) { RECENT("Recentes"), NAME("A a Z"), RATING("Nota") }

/** Regras de navegação pelo catálogo, sem nada de Android, para dar para testar. */
object Browse {
    private val adultWords = Regex("""(?i)adult|xxx|\+\s*18|18\s*\+|porn|hentai|er[oó]tic""")
    private val marks = Regex("""\p{M}+""")

    fun isAdult(category: Category): Boolean = adultWords.containsMatchIn(category.name)

    /** Tira as categorias adultas e tudo que está nelas. */
    fun withoutAdult(catalog: Catalog): Catalog {
        val hidden = catalog.categories.filter(::isAdult).map { it.id }.toSet()
        if (hidden.isEmpty()) return catalog
        return Catalog(catalog.categories.filter { it.id !in hidden }, catalog.items.filter { it.categoryId !in hidden })
    }

    fun sort(items: List<Title>, sort: Sort): List<Title> = when (sort) {
        // Canais mantêm a ordem do servidor, que costuma ser a numeração.
        Sort.RECENT -> if (items.firstOrNull()?.kind == Kind.LIVE) items else items.sortedByDescending { it.added }
        Sort.NAME -> items.sortedBy { fold(it.name) }
        Sort.RATING -> items.sortedByDescending { it.rating }
    }

    /** Minúsculas e sem acento, para "acao" achar "Ação". */
    fun fold(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase()

    /**
     * Destaques da home: lançamentos com capa, misturando filmes e séries. Muda a cada dia,
     * mas fica parado dentro do mesmo dia, para o carrossel não embaralhar sozinho.
     */
    fun highlights(movies: List<Title>, series: List<Title>, day: Long, count: Int = 7): List<Title> {
        fun pool(items: List<Title>, seed: Long): List<Title> {
            val recent = items.filter { it.image != null }.sortedByDescending { it.added }.take(80)
            val good = recent.filter { it.rating >= 6f }.ifEmpty { recent }
            return good.shuffled(Random(seed))
        }
        val a = pool(movies, day)
        val b = pool(series, day + 1)
        return buildList {
            for (i in 0 until maxOf(a.size, b.size)) {
                a.getOrNull(i)?.let(::add)
                b.getOrNull(i)?.let(::add)
                if (size >= count) break
            }
        }.take(count)
    }
}

/** Busca por nome. Monta o índice uma vez por catálogo e responde na hora a cada letra. */
class SearchIndex(items: List<Title>) {
    private class Entry(val title: Title, val text: String)

    private val entries = items.map { Entry(it, Browse.fold(it.name)) }

    fun search(query: String, limit: Int = 60): List<Title> {
        val words = Browse.fold(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val phrase = words.joinToString(" ")
        return entries.asSequence()
            .filter { entry -> words.all { it in entry.text } }
            .map { entry ->
                val score = when {
                    entry.text.startsWith(phrase) -> 0
                    entry.text.contains(" $phrase") -> 1
                    else -> 2
                }
                score to entry
            }
            .sortedWith(compareBy({ it.first }, { it.second.text.length }))
            .take(limit)
            .map { it.second.title }
            .toList()
    }
}

/** Uma fileira da home. [id] é fixo ("continue", "favorites"…) ou "cat:<tipo>:<categoria>". */
data class HomeRow(val id: String, val visible: Boolean = true) {
    companion object {
        const val CONTINUE = "continue"
        const val FAVORITES = "favorites"
        const val LIVE = "live"
        const val NEW_MOVIES = "new_movies"
        const val NEW_SERIES = "new_series"
        const val TOP_MOVIES = "top_movies"
        const val TOP_SERIES = "top_series"

        val defaults = listOf(CONTINUE, FAVORITES, NEW_MOVIES, LIVE, NEW_SERIES, TOP_MOVIES, TOP_SERIES).map { HomeRow(it) }

        fun category(kind: Kind, categoryId: String) = HomeRow("cat:${kind.key}:$categoryId")
    }

    /** Tipo e categoria, quando a fileira é de uma categoria escolhida pela pessoa. */
    val category: Pair<Kind, String>?
        get() {
            if (!id.startsWith("cat:")) return null
            val parts = id.split(':', limit = 3)
            val kind = Kind.of(parts.getOrNull(1)) ?: return null
            return parts.getOrNull(2)?.let { kind to it }
        }
}
