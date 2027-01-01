package com.jwflix.mobile

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import com.jwflix.mobile.data.AccountInfo
import com.jwflix.mobile.data.AccountStore
import com.jwflix.mobile.data.CatalogRepository
import com.jwflix.mobile.data.Library
import com.jwflix.mobile.data.Settings
import com.jwflix.mobile.data.xtream.Account
import com.jwflix.mobile.data.xtream.HttpError
import com.jwflix.mobile.data.xtream.LoginRejected
import com.jwflix.mobile.data.xtream.NotXtream
import com.jwflix.mobile.data.xtream.XtreamClient
import com.jwflix.mobile.data.xtream.XtreamUrls
import com.jwflix.mobile.player.PlayQueue
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.OkHttpClient

class JWFlixApp : Application(), ImageLoaderFactory {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { graph.http }
        .crossfade(250)
        // Muitos servidores mandam "no-cache" nas capas; sem isto, elas baixariam de novo a cada rolagem.
        .respectCacheHeaders(false)
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("capas")).maxSizeBytes(200L * 1024 * 1024).build() }
        .build()
}

/** A conta aberta e tudo que depende dela. */
class Session(
    val account: Account,
    val catalog: CatalogRepository,
    val library: Library,
    private val scope: CoroutineScope,
) {
    private val mutableInfo = MutableStateFlow<AccountInfo?>(null)
    val info: StateFlow<AccountInfo?> = mutableInfo.asStateFlow()

    fun setInfo(value: AccountInfo) {
        mutableInfo.value = value
    }

    fun close() = scope.cancel()
}

/** As peças do app, montadas à mão uma vez só. */
class AppGraph(private val app: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val accounts = AccountStore(app)
    val settings = Settings(app)
    val queue = PlayQueue()

    // Sem interceptador de log, de propósito: as URLs do Xtream levam usuário e senha.
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(Interceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
        })
        .build()
    private val client = XtreamClient(http)

    private val mutableSession = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = mutableSession.asStateFlow()

    init {
        accounts.load()?.let { account ->
            val opened = open(account)
            // Abre direto com o que está guardado e confere a conta por trás.
            scope.launch {
                try {
                    opened.setInfo(client.login(account))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Sem rede ou conta vencida: as telas mostram o erro quando pedirem algo ao servidor.
                }
            }
        }
    }

    /** Tenta cada endereço possível e abre a conta no primeiro que aceitar. */
    suspend fun login(server: String, user: String, pass: String) {
        val candidates = XtreamUrls.serverCandidates(server)
        if (candidates.isEmpty()) throw BadAddress()
        val failures = mutableListOf<Exception>()
        for (base in candidates) {
            val account = Account(base, user, pass)
            try {
                val info = client.login(account)
                accounts.save(account)
                open(account).setInfo(info)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += e
            }
        }
        // Mostra a resposta de quem chegou mais longe, e não a da última tentativa.
        throw failures.minBy { error ->
            when (error) {
                is LoginRejected -> 0
                is HttpError -> 1
                is NotXtream -> 2
                is UnknownHostException -> 4
                else -> 3
            }
        }
    }

    suspend fun refreshInfo() {
        val current = mutableSession.value ?: return
        runCatching { client.login(current.account) }.onSuccess(current::setInfo)
    }

    fun logout() {
        accounts.clear()
        mutableSession.value?.close()
        mutableSession.value = null
        queue.clear()
    }

    private fun open(account: Account): Session {
        mutableSession.value?.close()
        val id = MessageDigest.getInstance("SHA-256")
            .digest("${account.base}|${account.user}".toByteArray())
            .take(12).joinToString("") { "%02x".format(it) }
        val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val session = Session(
            account = account,
            catalog = CatalogRepository(client, account, File(app.cacheDir, "catalogo-$id"), sessionScope, settings.showAdult),
            library = Library(File(app.filesDir, "biblioteca-$id.json"), sessionScope),
            scope = sessionScope,
        )
        session.catalog.refresh()
        mutableSession.value = session
        return session
    }

    private companion object {
        // No mesmo formato do JWFlix de PC: há painéis que só respondem a agentes que começam com "Mozilla/5.0".
        val USER_AGENT = "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE}) JWFlix/${BuildConfig.VERSION_NAME}"
    }
}

/** O endereço digitado não forma um servidor válido. */
class BadAddress : Exception("endereço inválido")

/** Mensagem para a pessoa. Nunca usa o texto da exceção, que pode trazer o endereço com a senha. */
fun friendlyError(error: Throwable): String = when (error) {
    is LoginRejected -> when (error.status?.lowercase()) {
        "expired" -> "Essa conta venceu. Fale com quem forneceu o acesso."
        "banned", "disabled" -> "Essa conta está bloqueada pelo servidor."
        else -> "Usuário ou senha não conferem."
    }
    is BadAddress -> "Esse endereço não parece um servidor. Exemplo: http://servidor.com:8080"
    is NotXtream -> "O servidor respondeu, mas não no formato Xtream Codes. Confira o endereço e a porta."
    is HttpError -> when (error.code) {
        401, 403 -> "O servidor recusou o acesso. Confira os dados ou o limite de telas da conta."
        404 -> "O servidor respondeu que isso não existe (erro 404)."
        in 500..599 -> "O servidor está com problema agora. Tente de novo em instantes."
        else -> "O servidor respondeu com erro ${error.code}."
    }
    is SocketTimeoutException -> "O servidor demorou demais para responder."
    is UnknownHostException -> "A internet deste celular não conhece esse endereço. Confira se ele está igual ao do PC e teste no mesmo Wi-Fi."
    is ConnectException -> "O endereço existe, mas a porta não respondeu. Confira o número depois dos dois-pontos."
    is SSLException -> "O servidor não aceitou https. Tente o mesmo endereço começando com http://"
    is IOException -> "Não consegui falar com o servidor. Confira o endereço, a porta e a sua internet."
    else -> "Algo deu errado. Tente de novo."
}
