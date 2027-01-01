@file:OptIn(ExperimentalSerializationApi::class)

package com.jwflix.mobile.data.xtream

import com.jwflix.mobile.data.AccountInfo
import com.jwflix.mobile.data.Category
import com.jwflix.mobile.data.EpgEntry
import com.jwflix.mobile.data.Episode
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.MovieDetail
import com.jwflix.mobile.data.SeriesDetail
import com.jwflix.mobile.data.Title
import java.io.InputStream
import java.util.Base64
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.decodeToSequence

/** O servidor recusou o login. */
class LoginRejected(val status: String?) : Exception("login recusado")

/** A resposta chegou, mas não é de um servidor Xtream Codes. */
class NotXtream : Exception("resposta fora do formato Xtream Codes")

/**
 * Lê as respostas do player_api.php. Cada painel devolve os campos de um jeito (número como texto,
 * lista vazia no lugar de objeto, campo ausente), então nada aqui supõe o tipo do que chega.
 */
object XtreamParser {
    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    // ---------- Conta ----------

    fun account(stream: InputStream): AccountInfo {
        val root = element(stream) as? JsonObject ?: throw NotXtream()
        val user = root["user_info"] as? JsonObject ?: throw NotXtream()
        val status = user.str("status")
        if (user.str("auth") == "0" || user.str("auth") == "false") throw LoginRejected(status)
        // Cada painel inventa nomes para "ativa"; só os que significam conta fechada barram a entrada.
        if (status?.lowercase() in setOf("expired", "banned", "disabled")) throw LoginRejected(status)
        return AccountInfo(
            status = status,
            expiresAtSec = user.str("exp_date")?.toLongOrNull()?.takeIf { it > 0 },
            activeConnections = user.int("active_cons"),
            maxConnections = user.int("max_connections"),
            formats = (user["allowed_output_formats"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.lowercase() },
        )
    }

    // ---------- Listas ----------

    fun categories(stream: InputStream): List<Category> = objects(stream) { item ->
        val id = item.str("category_id") ?: return@objects null
        Category(id, item.str("category_name") ?: "Sem nome")
    }.distinctBy { it.id }

    /** Alguns servidores repetem o mesmo item na lista; fica só o primeiro, porque as telas usam o id como chave. */
    fun titles(kind: Kind, stream: InputStream): List<Title> = objects(stream) { title(kind, it) }.distinctBy { it.id }

    private fun title(kind: Kind, item: JsonObject): Title? {
        val id = item.int(if (kind == Kind.SERIES) "series_id" else "stream_id") ?: return null
        val name = item.str("name") ?: item.str("title") ?: return null
        return Title(
            kind = kind,
            id = id,
            name = name,
            image = item.url("stream_icon") ?: item.url("cover") ?: item.url("movie_image"),
            backdrop = item.firstUrl("backdrop_path"),
            categoryId = item.str("category_id")
                ?: ((item["category_ids"] as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.contentOrNull.orEmpty(),
            ext = item.str("container_extension"),
            rating = item.rating(),
            year = item.year() ?: yearInName(name),
            added = item.str("added")?.toLongOrNull() ?: item.str("last_modified")?.toLongOrNull() ?: 0L,
            number = item.int("num") ?: 0,
        )
    }

    // ---------- Detalhes ----------

    fun movie(stream: InputStream): MovieDetail {
        val root = element(stream) as? JsonObject ?: return MovieDetail()
        val info = root["info"] as? JsonObject ?: JsonObject(emptyMap())
        val data = root["movie_data"] as? JsonObject ?: JsonObject(emptyMap())
        return MovieDetail(
            plot = info.str("plot") ?: info.str("description"),
            backdrop = info.firstUrl("backdrop_path"),
            image = info.url("movie_image") ?: info.url("cover_big"),
            cast = info.str("cast") ?: info.str("actors"),
            director = info.str("director"),
            genre = info.str("genre"),
            year = info.year(),
            rating = info.rating(),
            durationSec = info.seconds(),
            ext = data.str("container_extension"),
        )
    }

    fun series(stream: InputStream): SeriesDetail {
        val root = element(stream) as? JsonObject ?: return SeriesDetail()
        val info = root["info"] as? JsonObject ?: JsonObject(emptyMap())
        // "episodes" vem como {"1": [...]} na maioria dos painéis e como [[...], [...]] em alguns.
        val groups: List<Pair<Int?, JsonArray>> = when (val value = root["episodes"]) {
            is JsonObject -> value.entries.mapNotNull { (season, list) -> (list as? JsonArray)?.let { season.toIntOrNull() to it } }
            is JsonArray ->
                if (value.any { it is JsonArray }) value.mapNotNull { list -> (list as? JsonArray)?.let { null to it } }
                else listOf(null to value)
            else -> emptyList()
        }
        val episodes = groups.flatMap { (season, list) ->
            list.mapIndexedNotNull { index, entry -> (entry as? JsonObject)?.let { episode(season, index, it) } }
        }
        return SeriesDetail(
            plot = info.str("plot"),
            backdrop = info.firstUrl("backdrop_path"),
            image = info.url("cover"),
            cast = info.str("cast"),
            genre = info.str("genre"),
            year = info.year(),
            rating = info.rating(),
            episodes = episodes.distinctBy { it.id }.sortedWith(compareBy({ it.season }, { it.number })),
        )
    }

    private fun episode(groupSeason: Int?, index: Int, item: JsonObject): Episode? {
        val id = item.str("id") ?: return null
        val info = item["info"] as? JsonObject ?: JsonObject(emptyMap())
        val number = item.int("episode_num") ?: (index + 1)
        return Episode(
            id = id,
            season = item.int("season") ?: groupSeason ?: 1,
            number = number,
            title = cleanEpisodeTitle(item.str("title") ?: info.str("name"), number),
            ext = item.str("container_extension"),
            image = info.url("movie_image") ?: info.url("cover_big"),
            plot = info.str("plot") ?: info.str("overview"),
            durationSec = info.seconds(),
        )
    }

    /** "Nome da Série - S01E03 - O Começo" vira "O Começo"; sem nome próprio, "Episódio 3". */
    internal fun cleanEpisodeTitle(raw: String?, number: Int): String {
        if (raw == null) return "Episódio $number"
        val match = Regex("""(?i)\bS\d{1,3}\s*[ .:-]?\s*E\d{1,4}\b""").find(raw) ?: return raw
        val rest = raw.substring(match.range.last + 1).trim(' ', '-', ':', '.', '|', '–')
        return rest.ifEmpty { "Episódio $number" }
    }

    // ---------- Programação ----------

    fun epg(stream: InputStream): List<EpgEntry> {
        val root = element(stream) as? JsonObject ?: return emptyList()
        return (root["epg_listings"] as? JsonArray).orEmpty().mapNotNull { entry ->
            val item = entry as? JsonObject ?: return@mapNotNull null
            val start = item.str("start_timestamp")?.toLongOrNull() ?: return@mapNotNull null
            val end = item.str("stop_timestamp")?.toLongOrNull() ?: return@mapNotNull null
            EpgEntry(decode64(item.str("title")) ?: return@mapNotNull null, decode64(item.str("description")), start, end)
        }.sortedBy { it.startSec }
    }

    private fun decode64(text: String?): String? {
        if (text == null) return null
        val decoded = runCatching { String(Base64.getDecoder().decode(text), Charsets.UTF_8) }.getOrNull()
        // Alguns painéis mandam o texto puro; se não decodifica direito, vale o original.
        val value = if (decoded == null || decoded.contains('\uFFFD')) text else decoded
        return value.trim().ifEmpty { null }
    }

    // ---------- Apoio ----------

    private fun element(stream: InputStream): JsonElement =
        try {
            json.decodeFromStream(JsonElement.serializer(), stream)
        } catch (e: IllegalArgumentException) {
            throw NotXtream()
        }

    /** Lê a lista um item por vez: catálogos grandes passam de 100 MB e não cabem inteiros como árvore. */
    private fun <T : Any> objects(stream: InputStream, map: (JsonObject) -> T?): List<T> {
        val result = ArrayList<T>()
        val input = if (stream.markSupported()) stream else stream.buffered()
        try {
            // Alguns painéis mandam {"1": {...}, "2": {...}} no lugar de [{...}, {...}].
            if (firstChar(input) == '{') {
                val root = element(input) as? JsonObject ?: return result
                root.values.forEach { entry -> (entry as? JsonObject)?.let(map)?.let(result::add) }
                return result
            }
            json.decodeToSequence(input, JsonElement.serializer(), DecodeSequenceMode.AUTO_DETECT).forEach { entry ->
                (entry as? JsonObject)?.let(map)?.let(result::add)
            }
        } catch (e: IllegalArgumentException) {
            throw NotXtream()
        }
        return result
    }

    private fun firstChar(input: InputStream): Char? {
        input.mark(64)
        var char: Int
        do char = input.read() while (char == ' '.code || char == '\n'.code || char == '\r'.code || char == '\t'.code)
        input.reset()
        return if (char < 0) null else char.toChar()
    }

    private fun JsonObject.str(name: String): String? =
        (this[name] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

    private fun JsonObject.int(name: String): Int? = str(name)?.let { it.toIntOrNull() ?: it.toDoubleOrNull()?.toInt() }

    private fun JsonObject.url(name: String): String? = str(name)?.takeIf { it.startsWith("http", ignoreCase = true) }

    private fun JsonObject.firstUrl(name: String): String? = when (val value = this[name]) {
        is JsonArray -> value.firstNotNullOfOrNull { entry ->
            (entry as? JsonPrimitive)?.contentOrNull?.takeIf { it.startsWith("http", ignoreCase = true) }
        }
        else -> url(name)
    }

    private fun JsonObject.rating(): Float {
        val ten = str("rating")?.replace(',', '.')?.toFloatOrNull()
        val five = str("rating_5based")?.replace(',', '.')?.toFloatOrNull()
        val value = ten?.takeIf { it > 0f } ?: five?.times(2) ?: 0f
        return if (value.isNaN()) 0f else value.coerceIn(0f, 10f)
    }

    private fun JsonObject.year(): String? =
        listOf("year", "releaseDate", "release_date", "releasedate")
            .firstNotNullOfOrNull { name -> str(name)?.let { Regex("""(19|20)\d{2}""").find(it)?.value } }

    private fun JsonObject.seconds(): Long {
        int("duration_secs")?.takeIf { it > 0 }?.let { return it.toLong() }
        val parts = str("duration")?.split(':')?.map { it.trim().toLongOrNull() ?: return 0 } ?: return 0
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            else -> 0
        }
    }

    private fun yearInName(name: String): String? = Regex("""[(\[]((?:19|20)\d{2})[)\]]""").find(name)?.groupValues?.get(1)
}
