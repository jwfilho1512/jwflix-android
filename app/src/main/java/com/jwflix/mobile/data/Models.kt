package com.jwflix.mobile.data

enum class Kind(val key: String) {
    LIVE("live"), MOVIE("movie"), SERIES("series");

    companion object {
        fun of(key: String?): Kind? = entries.firstOrNull { it.key == key }
    }
}

data class Category(val id: String, val name: String)

/** Um canal, filme ou série, como aparece nas listas do servidor. */
data class Title(
    val kind: Kind,
    val id: Int,
    val name: String,
    val image: String? = null,
    val backdrop: String? = null,
    val categoryId: String = "",
    val ext: String? = null,
    /** Nota de 0 a 10; zero quando o servidor não informa. */
    val rating: Float = 0f,
    val year: String? = null,
    /** Momento em que entrou no catálogo, em segundos. */
    val added: Long = 0,
    val number: Int = 0,
) {
    val key: String get() = "${kind.key}:$id"
}

data class Episode(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val ext: String? = null,
    val image: String? = null,
    val plot: String? = null,
    val durationSec: Long = 0,
) {
    val key: String get() = "episode:$id"
}

data class MovieDetail(
    val plot: String? = null,
    val backdrop: String? = null,
    val image: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val rating: Float = 0f,
    val durationSec: Long = 0,
    val ext: String? = null,
)

data class SeriesDetail(
    val plot: String? = null,
    val backdrop: String? = null,
    val image: String? = null,
    val cast: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val rating: Float = 0f,
    val episodes: List<Episode> = emptyList(),
) {
    val seasons: List<Int> = episodes.map { it.season }.distinct().sorted()
    fun season(number: Int): List<Episode> = episodes.filter { it.season == number }
}

data class EpgEntry(val title: String, val plot: String?, val startSec: Long, val endSec: Long) {
    fun progress(nowSec: Long): Float =
        if (endSec <= startSec) 0f else ((nowSec - startSec).toFloat() / (endSec - startSec)).coerceIn(0f, 1f)
}

data class AccountInfo(
    val status: String?,
    val expiresAtSec: Long?,
    val activeConnections: Int?,
    val maxConnections: Int?,
    val formats: List<String>,
)

class Catalog(val categories: List<Category>, val items: List<Title>) {
    val byCategory: Map<String, List<Title>> by lazy { items.groupBy { it.categoryId } }
    val byId: Map<Int, Title> by lazy { items.associateBy { it.id } }
}
