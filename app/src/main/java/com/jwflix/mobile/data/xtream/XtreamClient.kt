package com.jwflix.mobile.data.xtream

import com.jwflix.mobile.data.AccountInfo
import com.jwflix.mobile.data.EpgEntry
import com.jwflix.mobile.data.MovieDetail
import com.jwflix.mobile.data.SeriesDetail
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** O servidor respondeu com erro. Guarda só o código: a URL tem a senha e não pode sair daqui. */
class HttpError(val code: Int) : IOException("HTTP $code")

class XtreamClient(private val http: OkHttpClient) {

    suspend fun login(account: Account): AccountInfo = get(XtreamUrls.api(account), XtreamParser::account)

    suspend fun movie(account: Account, id: Int): MovieDetail =
        get(XtreamUrls.api(account, "get_vod_info", mapOf("vod_id" to "$id")), XtreamParser::movie)

    suspend fun series(account: Account, id: Int): SeriesDetail =
        get(XtreamUrls.api(account, "get_series_info", mapOf("series_id" to "$id")), XtreamParser::series)

    suspend fun epg(account: Account, channelId: Int): List<EpgEntry> =
        get(XtreamUrls.api(account, "get_short_epg", mapOf("stream_id" to "$channelId", "limit" to "4")), XtreamParser::epg)

    /** Baixa a resposta de uma ação direto para o arquivo, sem passar o catálogo inteiro pela memória. */
    suspend fun download(account: Account, action: String, target: File) {
        get(XtreamUrls.api(account, action)) { input -> target.outputStream().use { input.copyTo(it) } }
    }

    private suspend fun <T> get(url: String, read: (InputStream) -> T): T = withContext(Dispatchers.IO) {
        val call = http.newCall(Request.Builder().url(url).build())
        val watcher = coroutineContext.job.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw HttpError(response.code)
                read(response.body?.byteStream() ?: throw NotXtream())
            }
        } finally {
            watcher.dispose()
        }
    }
}
