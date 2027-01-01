package com.jwflix.mobile.data

import com.jwflix.mobile.data.xtream.Account
import com.jwflix.mobile.data.xtream.XtreamClient
import com.jwflix.mobile.data.xtream.XtreamParser
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val error: Throwable) : Load<Nothing>
}

val <T> Load<T>.valueOrNull: T? get() = (this as? Load.Ready<T>)?.value

/**
 * Listas de canais, filmes e séries da conta. Cada lista é baixada inteira, guardada no cache do
 * aparelho por [MAX_AGE_MS] e mantida na memória. Sem internet, vale a última que foi baixada.
 */
class CatalogRepository(
    private val client: XtreamClient,
    private val account: Account,
    private val folder: File,
    private val scope: CoroutineScope,
    showAdult: StateFlow<Boolean>,
) {
    private val raw = Kind.entries.associateWith { MutableStateFlow<Load<Catalog>>(Load.Loading) }
    private val locks = Kind.entries.associateWith { Mutex() }

    /** O que as telas mostram: sem as categorias adultas, a menos que a pessoa ligue nos ajustes. */
    private val visible: Map<Kind, StateFlow<Load<Catalog>>> = raw.mapValues { (_, flow) ->
        combine(flow, showAdult) { load, adult ->
            if (adult || load !is Load.Ready) load else Load.Ready(Browse.withoutAdult(load.value))
        }.stateIn(CoroutineScope(scope.coroutineContext + Dispatchers.Default), SharingStarted.Eagerly, Load.Loading)
    }

    private val movieDetails = HashMap<Int, MovieDetail>()
    private val seriesDetails = HashMap<Int, SeriesDetail>()

    fun catalog(kind: Kind): StateFlow<Load<Catalog>> = visible.getValue(kind)

    fun find(kind: Kind, id: Int): Title? = raw.getValue(kind).value.valueOrNull?.byId?.get(id)

    fun refresh(force: Boolean = false) {
        Kind.entries.forEach { kind -> scope.launch { load(kind, force) } }
    }

    fun refresh(kind: Kind, force: Boolean) {
        scope.launch { load(kind, force) }
    }

    private suspend fun load(kind: Kind, force: Boolean) = locks.getValue(kind).withLock {
        val flow = raw.getValue(kind)
        if (!force && flow.value is Load.Ready) return@withLock
        if (flow.value is Load.Failed) flow.value = Load.Loading
        try {
            flow.value = Load.Ready(fetch(kind, force))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Com uma lista na tela, uma atualização que falha não apaga o que já estava lá.
            if (flow.value !is Load.Ready) flow.value = Load.Failed(e)
        }
    }

    private suspend fun fetch(kind: Kind, force: Boolean): Catalog = withContext(Dispatchers.IO) {
        val (categoriesAction, itemsAction) = when (kind) {
            Kind.LIVE -> "get_live_categories" to "get_live_streams"
            Kind.MOVIE -> "get_vod_categories" to "get_vod_streams"
            Kind.SERIES -> "get_series_categories" to "get_series"
        }
        coroutineScope {
            val categories = async { cached(categoriesAction, force) { XtreamParser.categories(it) } }
            val items = async { cached(itemsAction, force) { XtreamParser.titles(kind, it) } }
            Catalog(categories.await(), items.await())
        }
    }

    private suspend fun <T> cached(action: String, force: Boolean, parse: (java.io.InputStream) -> T): T {
        folder.mkdirs()
        val file = File(folder, "$action.json")
        fun read() = file.inputStream().buffered(64 * 1024).use(parse)

        val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS
        if (fresh && !force) runCatching { return read() }

        val partial = File(folder, "$action.part")
        return try {
            client.download(account, action, partial)
            // Só substitui a lista guardada depois de conseguir ler a nova inteira.
            val value = partial.inputStream().buffered(64 * 1024).use(parse)
            partial.renameTo(file)
            value
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (file.exists()) runCatching { read() }.getOrElse { throw e } else throw e
        } finally {
            partial.delete()
        }
    }

    suspend fun movie(id: Int): MovieDetail =
        movieDetails[id] ?: client.movie(account, id).also { movieDetails[id] = it }

    suspend fun series(id: Int): SeriesDetail =
        seriesDetails[id] ?: client.series(account, id).also { seriesDetails[id] = it }

    private val epgCache = HashMap<Int, List<EpgEntry>>()
    private val epgSlots = Semaphore(2)

    /** Programação do canal. O que já foi lido vale até o programa no ar acabar. */
    suspend fun epg(channelId: Int): List<EpgEntry> {
        epgCache[channelId]?.let { known -> if (known.isEmpty() || current(known) != null) return known }
        // Dois pedidos por vez: muitos servidores bloqueiam quem pede a grade de dezenas de canais juntos.
        return epgSlots.withPermit { client.epg(account, channelId) }.also { epgCache[channelId] = it }
    }

    fun knownNow(channelId: Int): EpgEntry? = epgCache[channelId]?.let(::current)

    /** Programa no ar, ou null quando o servidor não informa. A falta da grade não é um erro para quem assiste. */
    suspend fun now(channelId: Int): EpgEntry? = try {
        current(epg(channelId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private fun current(entries: List<EpgEntry>): EpgEntry? {
        val now = System.currentTimeMillis() / 1000
        return entries.firstOrNull { now >= it.startSec && now < it.endSec }
    }

    private companion object {
        const val MAX_AGE_MS = 12 * 60 * 60 * 1000L
    }
}
