package com.jwflix.mobile.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class Progress(val positionMs: Long, val durationMs: Long) {
    val fraction: Float get() = if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    val finished: Boolean get() = durationMs > 0 && (fraction >= 0.95f || durationMs - positionMs < 20_000)

    /** Só vale retomar o que começou de verdade e ainda não acabou. */
    val resumeAtMs: Long get() = if (!finished && positionMs > 10_000) positionMs else 0
}

data class HistoryEntry(val title: Title, val episode: Episode?, val atMs: Long) {
    val progressKey: String get() = episode?.key ?: title.key
}

/** Tudo que o app lembra sobre uma conta neste aparelho. */
data class LibraryState(
    val favorites: List<Title> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val progress: Map<String, Progress> = emptyMap(),
    val rows: List<HomeRow> = HomeRow.defaults,
) {
    fun isFavorite(title: Title): Boolean = favorites.any { it.key == title.key }

    fun toggleFavorite(title: Title): LibraryState =
        if (isFavorite(title)) copy(favorites = favorites.filter { it.key != title.key })
        else copy(favorites = listOf(title) + favorites)

    fun played(title: Title, episode: Episode?, atMs: Long): LibraryState =
        copy(history = (listOf(HistoryEntry(title, episode, atMs)) + history.filter { it.title.key != title.key }).take(MAX_HISTORY))

    fun withProgress(key: String, value: Progress): LibraryState = copy(progress = progress + (key to value))

    fun lastEpisode(series: Title): Episode? = history.firstOrNull { it.title.key == series.key }?.episode

    /** Filmes pela metade e séries em andamento, do mais recente para o mais antigo. */
    val toContinue: List<HistoryEntry>
        get() = history.filter { entry ->
            val value = progress[entry.progressKey]
            when {
                entry.title.kind == Kind.LIVE -> false
                entry.episode != null -> value?.finished != true
                else -> value != null && value.resumeAtMs > 0
            }
        }

    val recentChannels: List<Title> get() = history.filter { it.title.kind == Kind.LIVE }.map { it.title }

    fun encode(): String = buildJsonObject {
        put("favorites", JsonArray(favorites.map { it.toJson() }))
        put("history", JsonArray(history.map { entry ->
            buildJsonObject {
                put("title", entry.title.toJson())
                entry.episode?.let { put("episode", it.toJson()) }
                put("at", entry.atMs)
            }
        }))
        put("progress", JsonObject(progress.mapValues { (_, value) ->
            buildJsonObject {
                put("p", value.positionMs)
                put("d", value.durationMs)
            }
        }))
        put("rows", JsonArray(rows.map { row ->
            buildJsonObject {
                put("id", row.id)
                put("visible", row.visible)
            }
        }))
    }.toString()

    companion object {
        private const val MAX_HISTORY = 100

        fun decode(text: String): LibraryState {
            val root = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return LibraryState()
            val rows = root.list("rows").mapNotNull { row -> row.text("id")?.let { HomeRow(it, row.bool("visible") ?: true) } }
            return LibraryState(
                favorites = root.list("favorites").mapNotNull(::titleOf),
                history = root.list("history").mapNotNull { entry ->
                    val title = (entry["title"] as? JsonObject)?.let(::titleOf) ?: return@mapNotNull null
                    HistoryEntry(title, (entry["episode"] as? JsonObject)?.let(::episodeOf), entry.long("at") ?: 0)
                },
                progress = (root["progress"] as? JsonObject).orEmpty().mapNotNull { (key, value) ->
                    val item = value as? JsonObject ?: return@mapNotNull null
                    key to Progress(item.long("p") ?: 0, item.long("d") ?: 0)
                }.toMap(),
                // Fileiras novas de uma versão mais nova do app entram no fim da lista de quem já personalizou.
                rows = if (rows.isEmpty()) HomeRow.defaults else rows + HomeRow.defaults.filter { d -> rows.none { it.id == d.id } },
            )
        }

        private fun titleOf(item: JsonObject): Title? {
            return Title(
                kind = Kind.of(item.text("kind")) ?: return null,
                id = item.int("id") ?: return null,
                name = item.text("name") ?: return null,
                image = item.text("image"),
                backdrop = item.text("backdrop"),
                categoryId = item.text("category").orEmpty(),
                ext = item.text("ext"),
                rating = item.float("rating") ?: 0f,
                year = item.text("year"),
                added = item.long("added") ?: 0,
                number = item.int("number") ?: 0,
            )
        }

        private fun episodeOf(item: JsonObject): Episode? {
            return Episode(
                id = item.text("id") ?: return null,
                season = item.int("season") ?: 1,
                number = item.int("number") ?: 1,
                title = item.text("title").orEmpty(),
                ext = item.text("ext"),
                image = item.text("image"),
                durationSec = item.long("duration") ?: 0,
            )
        }

        private fun JsonObject.list(name: String): List<JsonObject> = (this[name] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        private fun JsonObject.primitive(name: String): JsonPrimitive? = this[name] as? JsonPrimitive
        private fun JsonObject.text(name: String): String? = primitive(name)?.contentOrNull
        private fun JsonObject.int(name: String): Int? = primitive(name)?.intOrNull
        private fun JsonObject.long(name: String): Long? = primitive(name)?.longOrNull
        private fun JsonObject.float(name: String): Float? = primitive(name)?.floatOrNull
        private fun JsonObject.bool(name: String): Boolean? = primitive(name)?.booleanOrNull
    }
}

private fun JsonObjectBuilder.putText(name: String, value: String?) {
    if (value != null) put(name, value)
}

private fun Title.toJson(): JsonElement = buildJsonObject {
    put("kind", kind.key)
    put("id", id)
    put("name", name)
    putText("image", image)
    putText("backdrop", backdrop)
    put("category", categoryId)
    putText("ext", ext)
    put("rating", rating)
    putText("year", year)
    put("added", added)
    put("number", number)
}

private fun Episode.toJson(): JsonElement = buildJsonObject {
    put("id", id)
    put("season", season)
    put("number", number)
    put("title", title)
    putText("ext", ext)
    putText("image", image)
    put("duration", durationSec)
}
